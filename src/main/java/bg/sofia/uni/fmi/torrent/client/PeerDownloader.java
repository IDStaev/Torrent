package bg.sofia.uni.fmi.torrent.client;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

class PeerDownloader {

    private final ClientLogger logger;

    PeerDownloader(ClientLogger logger) {
        this.logger = logger;
    }

    // Downloads remotePath from ip:port and saves to localPath. Returns file size on success.
    long download(String ip, int port, String remotePath, Path localPath) throws IOException {
        try (Socket socket = new Socket(ip, port)) {
            PrintWriter writer = new PrintWriter(
                new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);

            // Send command — use raw stream so we can switch to binary after the header line
            writer.println("download " + remotePath);

            BufferedInputStream rawIn = new BufferedInputStream(socket.getInputStream());

            // Read the header line manually (avoid BufferedReader consuming file bytes)
            String header = readLine(rawIn);
            if (header == null) {
                throw new IOException("Peer closed connection without response.");
            }

            if (header.startsWith("ERROR")) {
                String detail = header.substring(5).trim();
                throw new IOException("Peer reported error: " + detail);
            }

            if (!header.startsWith("OK ")) {
                throw new IOException("Unexpected response from peer: " + header);
            }

            long fileSize;
            try {
                fileSize = Long.parseLong(header.substring(3).trim());
            } catch (NumberFormatException e) {
                throw new IOException("Peer sent invalid file size in response: " + header);
            }

            // Ensure parent directory exists
            if (localPath.getParent() != null) {
                Files.createDirectories(localPath.getParent());
            }

            // Read exactly fileSize bytes
            try (var out = Files.newOutputStream(localPath)) {
                byte[] buffer = new byte[8192];
                long remaining = fileSize;
                while (remaining > 0) {
                    int toRead = (int) Math.min(buffer.length, remaining);
                    int read = rawIn.read(buffer, 0, toRead);
                    if (read == -1) {
                        throw new IOException("Peer closed connection before sending full file.");
                    }
                    out.write(buffer, 0, read);
                    remaining -= read;
                }
            }

            return fileSize;
        }
    }

    private String readLine(BufferedInputStream in) throws IOException {
        StringBuilder sb = new StringBuilder();
        int b;
        while ((b = in.read()) != -1) {
            if (b == '\n') break;
            if (b != '\r') sb.append((char) b);
        }
        return b == -1 && sb.isEmpty() ? null : sb.toString();
    }
}
