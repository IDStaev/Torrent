package bg.sofia.uni.fmi.torrent.client;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

class ServerCommunicator implements Closeable {

    private final Socket socket;
    private final BufferedReader reader;
    private final PrintWriter writer;

    ServerCommunicator(String host, int port) throws IOException {
        socket = new Socket(host, port);
        reader = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
    }

    // Returns all response lines between OK/ERROR and END (inclusive of status, exclusive of END).
    synchronized List<String> sendCommand(String command) throws IOException {
        writer.println(command);
        List<String> lines = new ArrayList<>();
        String line;
        while ((line = reader.readLine()) != null) {
            if ("END".equals(line)) break;
            lines.add(line);
        }
        return lines;
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
