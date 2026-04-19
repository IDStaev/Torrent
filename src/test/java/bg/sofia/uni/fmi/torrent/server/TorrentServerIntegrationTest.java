package bg.sofia.uni.fmi.torrent.server;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TorrentServerIntegrationTest {

    private int port;
    private Thread serverThread;

    @BeforeEach
    void startServer() throws Exception {
        // Pick a free port
        try (ServerSocket tmp = new ServerSocket(0)) {
            port = tmp.getLocalPort();
        }

        TorrentServer server = new TorrentServer(port);
        serverThread = new Thread(server::start, "test-server");
        serverThread.setDaemon(true);
        serverThread.start();

        // Wait until port is accepting
        for (int i = 0; i < 20; i++) {
            try (Socket probe = new Socket("localhost", port)) {
                break;
            } catch (Exception e) {
                Thread.sleep(50);
            }
        }
    }

    @AfterEach
    void stopServer() {
        serverThread.interrupt();
    }

    // Helper: opens a connection, sends commands, collects responses, closes connection
    private List<String> sendAll(String... commands) throws Exception {
        try (Socket socket = new Socket("localhost", port);
             PrintWriter out = new PrintWriter(
                 new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
             BufferedReader in = new BufferedReader(
                 new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {

            List<String> all = new ArrayList<>();
            for (String cmd : commands) {
                out.println(cmd);
                String line;
                while ((line = in.readLine()) != null) {
                    all.add(line);
                    if ("END".equals(line)) break;
                }
            }
            return all;
        }
    }

    @Test
    void registerAndListFiles() throws Exception {
        List<String> resp = sendAll(
            "register alice 9000 /tmp/a.txt",
            "list-files"
        );
        assertTrue(resp.contains("OK"));
        assertTrue(resp.contains("alice : /tmp/a.txt"));
    }

    @Test
    void unregisterRemovesFile() throws Exception {
        // Use one persistent connection so alice stays registered between commands
        try (Socket socket = new Socket("localhost", port);
             PrintWriter out = new PrintWriter(
                 new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
             BufferedReader in = new BufferedReader(
                 new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {

            out.println("register alice 9000 /tmp/a.txt /tmp/b.txt");
            drainUntilEnd(in);

            out.println("unregister alice /tmp/a.txt");
            drainUntilEnd(in);

            out.println("list-files");
            List<String> lines = drainUntilEnd(in);
            assertFalse(lines.contains("alice : /tmp/a.txt"));
            assertTrue(lines.contains("alice : /tmp/b.txt"));
        }
    }

    @Test
    void disconnectRemovesUserFromRegistry() throws Exception {
        // Alice connects and registers
        Socket aliceSocket = new Socket("localhost", port);
        PrintWriter aliceOut = new PrintWriter(
            new OutputStreamWriter(aliceSocket.getOutputStream(), StandardCharsets.UTF_8), true);
        BufferedReader aliceIn = new BufferedReader(
            new InputStreamReader(aliceSocket.getInputStream(), StandardCharsets.UTF_8));

        aliceOut.println("register alice 9000 /tmp/a.txt");
        drainUntilEnd(aliceIn);

        // Alice disconnects
        aliceSocket.close();
        Thread.sleep(200); // give server time to clean up

        // Verify alice is gone
        List<String> files = sendAll("list-files");
        assertFalse(files.contains("alice : /tmp/a.txt"));
    }

    @Test
    void listUsersReturnsIpAndPort() throws Exception {
        try (Socket socket = new Socket("localhost", port);
             PrintWriter out = new PrintWriter(
                 new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
             BufferedReader in = new BufferedReader(
                 new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8))) {

            out.println("register alice 9000 /tmp/a.txt");
            drainUntilEnd(in);

            out.println("list-users");
            List<String> lines = drainUntilEnd(in);
            assertTrue(lines.stream().anyMatch(l -> l.contains("alice") && l.contains("9000")));
        }
    }

    @Test
    void unknownCommandReturnsError() throws Exception {
        List<String> resp = sendAll("gibberish");
        assertTrue(resp.stream().anyMatch(l -> l.startsWith("ERROR")));
    }

    @Test
    void multipleClientsHandledConcurrently() throws Exception {
        int clients = 10;
        Thread[] threads = new Thread[clients];
        boolean[] success = new boolean[clients];

        for (int i = 0; i < clients; i++) {
            final int idx = i;
            threads[i] = new Thread(() -> {
                try {
                    sendAll("register user" + idx + " " + (9000 + idx) + " /tmp/file" + idx + ".txt");
                    success[idx] = true;
                } catch (Exception ignored) {}
            });
            threads[i].start();
        }
        for (Thread t : threads) t.join();

        for (boolean s : success) assertTrue(s);
    }

    private List<String> drainUntilEnd(BufferedReader in) throws Exception {
        List<String> lines = new ArrayList<>();
        String line;
        while ((line = in.readLine()) != null) {
            lines.add(line);
            if ("END".equals(line)) break;
        }
        return lines;
    }
}
