package bg.sofia.uni.fmi.torrent.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

class ClientHandler implements Runnable {

    private final Socket socket;
    private final UserRegistry registry;
    private final ServerLogger logger;
    private final String clientIp;
    private volatile String currentUsername;

    ClientHandler(Socket socket, UserRegistry registry, ServerLogger logger) {
        this.socket = socket;
        this.registry = registry;
        this.logger = logger;
        this.clientIp = socket.getInetAddress().getHostAddress();
    }

    @Override
    public void run() {
        CommandProcessor processor = new CommandProcessor(registry, logger, clientIp);

        try (
            BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            PrintWriter out = new PrintWriter(
                new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true)
        ) {
            String line;
            while ((line = in.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                ProcessResult result = processor.process(line, currentUsername);
                if (result.recognizedUsername() != null) {
                    currentUsername = result.recognizedUsername();
                }
                for (String responseLine : result.responseLines()) {
                    out.println(responseLine);
                }
            }
        } catch (IOException e) {
            logger.logSevere("I/O error on connection from " + clientIp, e, currentUsername);
        } finally {
            if (currentUsername != null) {
                registry.removeUser(currentUsername);
                logger.logInfo("Removed user '" + currentUsername + "' on disconnect from " + clientIp);
            }
            tryClose();
        }
    }

    private void tryClose() {
        try {
            socket.close();
        } catch (IOException e) {
            logger.logWarning("Failed to close socket for " + clientIp + ": " + e.getMessage());
        }
    }
}
