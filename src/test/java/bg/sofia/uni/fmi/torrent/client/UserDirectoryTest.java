package bg.sofia.uni.fmi.torrent.client;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class UserDirectoryTest {

    @TempDir
    Path tempDir;

    private UserDirectory directory(String filename) {
        return new UserDirectory(tempDir.resolve(filename), ClientLogger.getInstance());
    }

    @Test
    void lookupReturnsEmptyForUnknownUser() {
        UserDirectory dir = directory("users.txt");
        assertEquals(Optional.empty(), dir.lookup("nobody"));
    }

    @Test
    void updateAndLookupReturnEntry() {
        UserDirectory dir = directory("users.txt");
        dir.update(Map.of("alice", new UserEntry("127.0.0.1", 9000)));
        Optional<UserEntry> entry = dir.lookup("alice");
        assertTrue(entry.isPresent());
        assertEquals("127.0.0.1", entry.get().ip());
        assertEquals(9000, entry.get().port());
    }

    @Test
    void updateReplacesOldEntries() {
        UserDirectory dir = directory("users.txt");
        dir.update(Map.of("alice", new UserEntry("127.0.0.1", 9000)));
        dir.update(Map.of("bob", new UserEntry("127.0.0.1", 9001)));
        assertTrue(dir.lookup("alice").isEmpty());
        assertTrue(dir.lookup("bob").isPresent());
    }

    @Test
    void updatePersistsToFile() throws Exception {
        Path file = tempDir.resolve("users.txt");
        UserDirectory dir = new UserDirectory(file, ClientLogger.getInstance());
        dir.update(Map.of(
            "alice", new UserEntry("127.0.0.1", 9000),
            "bob",   new UserEntry("127.0.0.1", 9001)
        ));

        assertTrue(Files.exists(file));
        String content = Files.readString(file);
        assertTrue(content.contains("alice"));
        assertTrue(content.contains("bob"));
        assertTrue(content.contains("127.0.0.1"));
    }

    @Test
    void updateWithEmptyMapClearsDirectory() {
        UserDirectory dir = directory("users.txt");
        dir.update(Map.of("alice", new UserEntry("127.0.0.1", 9000)));
        dir.update(Map.of());
        assertTrue(dir.lookup("alice").isEmpty());
    }
}
