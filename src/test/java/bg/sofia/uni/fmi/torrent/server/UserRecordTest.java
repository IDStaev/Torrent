package bg.sofia.uni.fmi.torrent.server;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class UserRecordTest {

    private UserRecord record;

    @BeforeEach
    void setUp() {
        record = new UserRecord("127.0.0.1", 9000);
    }

    @Test
    void gettersReturnConstructorValues() {
        assertEquals("127.0.0.1", record.getIp());
        assertEquals(9000, record.getMiniServerPort());
    }

    @Test
    void addFilesStoresPaths() {
        record.addFiles(List.of("/tmp/a.txt", "/tmp/b.txt"));
        assertTrue(record.getFilePaths().contains("/tmp/a.txt"));
        assertTrue(record.getFilePaths().contains("/tmp/b.txt"));
    }

    @Test
    void removeFilesDropsSpecificPaths() {
        record.addFiles(List.of("/tmp/a.txt", "/tmp/b.txt"));
        record.removeFiles(List.of("/tmp/a.txt"));
        assertFalse(record.getFilePaths().contains("/tmp/a.txt"));
        assertTrue(record.getFilePaths().contains("/tmp/b.txt"));
    }

    @Test
    void getFilePathsIsUnmodifiable() {
        record.addFiles(List.of("/tmp/a.txt"));
        assertThrows(UnsupportedOperationException.class,
            () -> record.getFilePaths().add("/tmp/injected.txt"));
    }

    @Test
    void initialFileSetIsEmpty() {
        assertTrue(record.getFilePaths().isEmpty());
    }
}
