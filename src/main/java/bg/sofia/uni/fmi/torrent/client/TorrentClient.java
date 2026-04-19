package bg.sofia.uni.fmi.torrent.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class TorrentClient {

    private static final int POLL_INTERVAL_SECONDS = 30;
    private static final String DEFAULT_HOST = "localhost";
    private static final int DEFAULT_SERVER_PORT = 7778;
    private static final int DEFAULT_MINI_PORT = 9000;

    private final String serverHost;
    private final int serverPort;
    private final int miniServerPort;
    private final ClientLogger logger;
    private final UserDirectory userDirectory;
    private final PeerDownloader downloader;

    private ServerCommunicator communicator;
    private String currentUsername;

    TorrentClient(String serverHost, int serverPort, int miniServerPort) {
        this.serverHost = serverHost;
        this.serverPort = serverPort;
        this.miniServerPort = miniServerPort;
        this.logger = ClientLogger.getInstance();
        this.userDirectory = new UserDirectory(Path.of("users.txt"), logger);
        this.downloader = new PeerDownloader(logger);
    }

    public static void main(String[] args) {
        String host = DEFAULT_HOST;
        int serverPort = DEFAULT_SERVER_PORT;
        int miniPort = DEFAULT_MINI_PORT;

        if (args.length >= 1) host = args[0];
        if (args.length >= 2) serverPort = parsePort(args[1], DEFAULT_SERVER_PORT);
        if (args.length >= 3) miniPort = parsePort(args[2], DEFAULT_MINI_PORT);

        new TorrentClient(host, serverPort, miniPort).run();
    }

    void run() {
        // Start mini-server
        Thread miniServerThread = new Thread(new MiniServer(miniServerPort, logger), "mini-server");
        miniServerThread.setDaemon(true);
        miniServerThread.start();

        // Connect to tracker
        try {
            communicator = new ServerCommunicator(serverHost, serverPort);
            System.out.println("Connected to tracker at " + serverHost + ":" + serverPort);
        } catch (IOException e) {
            logger.logSevere("Could not connect to tracker server", e);
            System.err.println("Unable to connect to the server. Try again later or contact "
                + "administrator by providing the logs in " + logger.logFilePath());
            return;
        }

        // Start background polling
        ScheduledExecutorService poller = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "user-poller");
            t.setDaemon(true);
            return t;
        });
        poller.scheduleAtFixedRate(this::pollUsers, 0, POLL_INTERVAL_SECONDS, TimeUnit.SECONDS);

        // CLI loop
        System.out.println("Commands: register, unregister, list-files, download, quit");
        try (BufferedReader stdin = new BufferedReader(
                new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = stdin.readLine()) != null) {
                line = line.trim();
                if (line.isBlank()) continue;
                if (line.equalsIgnoreCase("quit") || line.equalsIgnoreCase("exit")) break;
                handleCommand(line);
            }
        } catch (IOException e) {
            logger.logSevere("Error reading from stdin", e);
        } finally {
            poller.shutdownNow();
            try { communicator.close(); } catch (IOException ignored) {}
        }

        System.out.println("Disconnected.");
    }

    private void handleCommand(String line) {
        String[] tokens = line.trim().split("\\s+");
        String cmd = tokens[0].toLowerCase();

        try {
            switch (cmd) {
                case "register"   -> doRegister(tokens);
                case "unregister" -> doUnregister(tokens);
                case "list-files" -> doListFiles();
                case "download"   -> doDownload(tokens);
                default           -> System.out.println("Unknown command: " + cmd
                    + ". Use: register, unregister, list-files, download, quit");
            }
        } catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        } catch (IOException e) {
            logger.logSevere("Command failed: " + line, e);
            System.err.println("Unable to communicate with the server. Try again later or "
                + "contact administrator by providing the logs in " + logger.logFilePath());
        }
    }

    private void doRegister(String[] tokens) throws IOException {
        if (tokens.length < 3) {
            throw new IllegalArgumentException("Usage: register <user> <file1> [file2 ...]");
        }
        String username = tokens[1];
        String files = String.join(" ", Arrays.asList(tokens).subList(2, tokens.length));
        String command = "register " + username + " " + miniServerPort + " " + files;

        List<String> response = communicator.sendCommand(command);
        printResponse(response);

        if (!response.isEmpty() && response.getFirst().startsWith("OK")) {
            currentUsername = username;
        }
    }

    private void doUnregister(String[] tokens) throws IOException {
        if (tokens.length < 3) {
            throw new IllegalArgumentException("Usage: unregister <user> <file1> [file2 ...]");
        }
        String command = String.join(" ", tokens);
        printResponse(communicator.sendCommand(command));
    }

    private void doListFiles() throws IOException {
        printResponse(communicator.sendCommand("list-files"));
    }

    private void doDownload(String[] tokens) throws IOException {
        if (tokens.length < 4) {
            throw new IllegalArgumentException("Usage: download <user> <remote-path> <local-save-path>");
        }
        String targetUser = tokens[1];
        String remotePath = tokens[2];
        Path localPath = Path.of(tokens[3]);

        var entry = userDirectory.lookup(targetUser);
        if (entry.isEmpty()) {
            System.out.println("User '" + targetUser + "' not found in local directory. "
                + "Wait for next poll or check the username.");
            return;
        }

        System.out.println("Downloading from " + targetUser + " (" + entry.get().ip()
            + ":" + entry.get().port() + ") ...");

        try {
            long bytes = downloader.download(entry.get().ip(), entry.get().port(), remotePath, localPath);
            System.out.println("Downloaded " + bytes + " bytes -> " + localPath);

            // Auto-register the downloaded file
            if (currentUsername != null) {
                String regCmd = "register " + currentUsername + " " + miniServerPort
                    + " " + localPath.toAbsolutePath();
                List<String> resp = communicator.sendCommand(regCmd);
                if (!resp.isEmpty() && resp.getFirst().startsWith("OK")) {
                    System.out.println("Auto-registered " + localPath + " with tracker.");
                }
            }
        } catch (IOException e) {
            logger.logSevere("Download failed from " + targetUser, e);
            System.err.println("Download failed. Check logs at " + logger.logFilePath()
                + " for details.");
        }
    }

    private void pollUsers() {
        try {
            List<String> response = communicator.sendCommand("list-users");
            if (response.isEmpty() || !response.getFirst().startsWith("OK")) return;

            Map<String, UserEntry> entries = new HashMap<>();
            for (int i = 1; i < response.size(); i++) {
                String[] parts = response.get(i).split("\\s+");
                if (parts.length == 3) {
                    try {
                        entries.put(parts[0], new UserEntry(parts[1], Integer.parseInt(parts[2])));
                    } catch (NumberFormatException ignored) {}
                }
            }
            userDirectory.update(entries);
        } catch (IOException e) {
            logger.logSevere("Failed to poll tracker for user list", e);
        }
    }

    private static void printResponse(List<String> lines) {
        if (lines.isEmpty()) return;
        String status = lines.getFirst();
        if (status.startsWith("ERROR")) {
            System.out.println("Server error: " + status.substring(5).trim());
        } else {
            lines.subList(1, lines.size()).forEach(System.out::println);
            if (lines.size() == 1) System.out.println("OK");
        }
    }

    private static int parsePort(String s, int fallback) {
        try { return Integer.parseInt(s); }
        catch (NumberFormatException e) { return fallback; }
    }
}
