package bg.sofia.uni.fmi.torrent.server;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.concurrent.CountDownLatch;

import static org.junit.jupiter.api.Assertions.*;

class UserRegistryTest {

    private UserRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new UserRegistry();
    }

    @Test
    void registerFilesCreatesEntryAndAddsFiles() {
        registry.registerFiles("alice", "127.0.0.1", 9000, List.of("/tmp/a.txt"));
        assertTrue(registry.listAllFiles().contains("alice : /tmp/a.txt"));
    }

    @Test
    void registerFilesWithSameUserAccumulatesFiles() {
        registry.registerFiles("alice", "127.0.0.1", 9000, List.of("/tmp/a.txt"));
        registry.registerFiles("alice", "127.0.0.1", 9000, List.of("/tmp/b.txt"));
        List<String> files = registry.listAllFiles();
        assertTrue(files.contains("alice : /tmp/a.txt"));
        assertTrue(files.contains("alice : /tmp/b.txt"));
    }

    @Test
    void registerFilesDoesNotOverwriteIpPortOnSubsequentCall() {
        registry.registerFiles("alice", "127.0.0.1", 9000, List.of("/tmp/a.txt"));
        registry.registerFiles("alice", "10.0.0.1", 9999, List.of("/tmp/b.txt"));
        List<String> users = registry.listUsers();
        assertEquals(1, users.size());
        assertTrue(users.getFirst().contains("127.0.0.1"));
        assertTrue(users.getFirst().contains("9000"));
    }

    @Test
    void unregisterFilesRemovesOnlySpecifiedFiles() {
        registry.registerFiles("alice", "127.0.0.1", 9000, List.of("/tmp/a.txt", "/tmp/b.txt"));
        registry.unregisterFiles("alice", List.of("/tmp/a.txt"));
        List<String> files = registry.listAllFiles();
        assertFalse(files.contains("alice : /tmp/a.txt"));
        assertTrue(files.contains("alice : /tmp/b.txt"));
    }

    @Test
    void unregisterFilesForUnknownUserDoesNotThrow() {
        assertDoesNotThrow(() -> registry.unregisterFiles("nobody", List.of("/tmp/x.txt")));
    }

    @Test
    void removeUserClearsAllEntries() {
        registry.registerFiles("alice", "127.0.0.1", 9000, List.of("/tmp/a.txt", "/tmp/b.txt"));
        registry.removeUser("alice");
        assertTrue(registry.listAllFiles().isEmpty());
    }

    @Test
    void listAllFilesAggregatesMultipleUsers() {
        registry.registerFiles("alice", "127.0.0.1", 9000, List.of("/tmp/a.txt"));
        registry.registerFiles("bob",   "127.0.0.1", 9001, List.of("/tmp/b.txt"));
        List<String> files = registry.listAllFiles();
        assertEquals(2, files.size());
        assertTrue(files.contains("alice : /tmp/a.txt"));
        assertTrue(files.contains("bob : /tmp/b.txt"));
    }

    @Test
    void listUsersReturnsUsernameIpPort() {
        registry.registerFiles("alice", "127.0.0.1", 9000, List.of("/tmp/a.txt"));
        List<String> users = registry.listUsers();
        assertEquals(1, users.size());
        assertEquals("alice 127.0.0.1 9000", users.getFirst());
    }

    @Test
    void concurrentRegistrationsSafeAndComplete() throws InterruptedException {
        int count = 30;
        CountDownLatch ready = new CountDownLatch(count);
        CountDownLatch start = new CountDownLatch(1);
        Thread[] threads = new Thread[count];

        for (int i = 0; i < count; i++) {
            final int idx = i;
            threads[i] = new Thread(() -> {
                ready.countDown();
                try { start.await(); } catch (InterruptedException ignored) {}
                registry.registerFiles("user" + idx, "127.0.0.1", 9000 + idx,
                    List.of("/tmp/file" + idx + ".txt"));
            });
            threads[i].start();
        }

        ready.await();
        start.countDown();
        for (Thread t : threads) t.join();

        assertEquals(count, registry.listAllFiles().size());
    }
}
