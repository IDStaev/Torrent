package bg.sofia.uni.fmi.torrent.client;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class PeerDownloaderTest {

    @TempDir
    Path tempDir;

    private int miniPort;
    private Thread miniServerThread;
    private Path sourceFile;

    @BeforeEach
    void startMiniServer() throws Exception {
        sourceFile = tempDir.resolve("source.txt");
        Files.writeString(sourceFile, "hello from peer");

        try (ServerSocket tmp = new ServerSocket(0)) {
            miniPort = tmp.getLocalPort();
        }

        MiniServer miniServer = new MiniServer(miniPort, ClientLogger.getInstance());
        miniServerThread = new Thread(miniServer, "test-mini-server");
        miniServerThread.setDaemon(true);
        miniServerThread.start();

        // Wait until port is accepting
        for (int i = 0; i < 20; i++) {
            try (Socket probe = new Socket("localhost", miniPort)) {
                break;
            } catch (Exception e) {
                Thread.sleep(50);
            }
        }
    }

    @AfterEach
    void stopMiniServer() {
        miniServerThread.interrupt();
    }

    @Test
    void downloadExistingFileMatchesContent() throws Exception {
        Path dest = tempDir.resolve("dest.txt");
        PeerDownloader downloader = new PeerDownloader(ClientLogger.getInstance());

        long bytes = downloader.download("localhost", miniPort,
            sourceFile.toAbsolutePath().toString(), dest);

        assertEquals(Files.size(sourceFile), bytes);
        assertEquals(Files.readString(sourceFile), Files.readString(dest));
    }

    @Test
    void downloadNonExistentFileThrowsIOException() {
        PeerDownloader downloader = new PeerDownloader(ClientLogger.getInstance());
        Path dest = tempDir.resolve("dest.txt");

        assertThrows(java.io.IOException.class, () ->
            downloader.download("localhost", miniPort, "/no/such/file.txt", dest));
    }

    @Test
    void downloadLargeFile() throws Exception {
        Path large = tempDir.resolve("large.bin");
        byte[] data = new byte[5 * 1024 * 1024]; // 5 MB
        new java.util.Random().nextBytes(data);
        Files.write(large, data);

        Path dest = tempDir.resolve("large-dest.bin");
        PeerDownloader downloader = new PeerDownloader(ClientLogger.getInstance());

        long bytes = downloader.download("localhost", miniPort,
            large.toAbsolutePath().toString(), dest);

        assertEquals(data.length, bytes);
        assertArrayEquals(data, Files.readAllBytes(dest));
    }
}
