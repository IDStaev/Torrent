package bg.sofia.uni.fmi.torrent.client;

import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

class MiniServerHandler implements Runnable {

    private static final String CMD_DOWNLOAD = "download";

    private final Socket socket;
    private final ClientLogger logger;

    MiniServerHandler(Socket socket, ClientLogger logger) {
        this.socket = socket;
        this.logger = logger;
    }

    @Override
    public void run() {
        try (
            BufferedReader reader = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
            BufferedOutputStream out = new BufferedOutputStream(socket.getOutputStream())
        ) {
            String line = reader.readLine();
            if (line == null || line.isBlank()) return;

            String[] tokens = line.trim().split("\\s+", 2);
            if (!CMD_DOWNLOAD.equalsIgnoreCase(tokens[0]) || tokens.length < 2) {
                sendError(out, "Unknown command. Expected: download <path>");
                return;
            }

            Path filePath = Path.of(tokens[1]);
            if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
                sendError(out, "File not found: " + tokens[1]);
                return;
            }

            long size = Files.size(filePath);
            // Send header as text, then raw file bytes
            String header = "OK " + size + "\n";
            out.write(header.getBytes(StandardCharsets.UTF_8));
            Files.copy(filePath, out);
            out.flush();

        } catch (IOException e) {
            logger.logSevere("Error handling peer download request from "
                + socket.getInetAddress().getHostAddress(), e);
        } finally {
            try { socket.close(); } catch (IOException ignored) {}
        }
    }

    private void sendError(BufferedOutputStream out, String message) throws IOException {
        String response = "ERROR " + message + "\nEND\n";
        out.write(response.getBytes(StandardCharsets.UTF_8));
        out.flush();
    }
}
