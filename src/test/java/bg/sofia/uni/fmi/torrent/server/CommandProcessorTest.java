package bg.sofia.uni.fmi.torrent.server;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CommandProcessorTest {

    private UserRegistry registry;
    private CommandProcessor processor;

    @BeforeEach
    void setUp() {
        registry = new UserRegistry();
        processor = new CommandProcessor(registry, ServerLogger.getInstance(), "127.0.0.1");
    }

    // --- register ---

    @Test
    void registerValidCommandReturnsOk() {
        ProcessResult result = processor.process("register alice 9000 /tmp/a.txt", null);
        assertEquals("OK", result.responseLines().getFirst());
        assertEquals("alice", result.recognizedUsername());
    }

    @Test
    void registerStoresFilesInRegistry() {
        processor.process("register alice 9000 /tmp/a.txt /tmp/b.txt", null);
        List<String> files = registry.listAllFiles();
        assertTrue(files.contains("alice : /tmp/a.txt"));
        assertTrue(files.contains("alice : /tmp/b.txt"));
    }

    @Test
    void registerMissingArgsReturnsError() {
        ProcessResult result = processor.process("register alice", null);
        assertTrue(result.responseLines().getFirst().startsWith("ERROR"));
        assertNull(result.recognizedUsername());
    }

    @Test
    void registerInvalidPortReturnsError() {
        ProcessResult result = processor.process("register alice notaport /tmp/a.txt", null);
        assertTrue(result.responseLines().getFirst().startsWith("ERROR"));
    }

    @Test
    void registerPortOutOfRangeReturnsError() {
        ProcessResult result = processor.process("register alice 99999 /tmp/a.txt", null);
        assertTrue(result.responseLines().getFirst().startsWith("ERROR"));
    }

    // --- unregister ---

    @Test
    void unregisterValidCommandReturnsOk() {
        processor.process("register alice 9000 /tmp/a.txt", null);
        ProcessResult result = processor.process("unregister alice /tmp/a.txt", "alice");
        assertEquals("OK", result.responseLines().getFirst());
    }

    @Test
    void unregisterRemovesFileFromRegistry() {
        processor.process("register alice 9000 /tmp/a.txt /tmp/b.txt", null);
        processor.process("unregister alice /tmp/a.txt", "alice");
        assertFalse(registry.listAllFiles().contains("alice : /tmp/a.txt"));
        assertTrue(registry.listAllFiles().contains("alice : /tmp/b.txt"));
    }

    @Test
    void unregisterMissingArgsReturnsError() {
        ProcessResult result = processor.process("unregister alice", null);
        assertTrue(result.responseLines().getFirst().startsWith("ERROR"));
    }

    // --- list-files ---

    @Test
    void listFilesEmptyRegistryReturnsOkOnly() {
        ProcessResult result = processor.process("list-files", null);
        assertEquals(List.of("OK", "END"), result.responseLines());
    }

    @Test
    void listFilesReturnsAllRegisteredFiles() {
        processor.process("register alice 9000 /tmp/a.txt", null);
        processor.process("register bob 9001 /tmp/b.txt", null);
        ProcessResult result = processor.process("list-files", null);
        List<String> lines = result.responseLines();
        assertTrue(lines.contains("alice : /tmp/a.txt"));
        assertTrue(lines.contains("bob : /tmp/b.txt"));
        assertEquals("END", lines.getLast());
    }

    // --- list-users ---

    @Test
    void listUsersReturnsUsernameIpPort() {
        processor.process("register alice 9000 /tmp/a.txt", null);
        ProcessResult result = processor.process("list-users", null);
        List<String> lines = result.responseLines();
        assertTrue(lines.contains("alice 127.0.0.1 9000"));
    }

    // --- unknown command ---

    @Test
    void unknownCommandReturnsError() {
        ProcessResult result = processor.process("foobar", null);
        assertTrue(result.responseLines().getFirst().startsWith("ERROR"));
    }

    // --- response format ---

    @Test
    void everyResponseEndsWithEnd() {
        List<String> commands = List.of(
            "register alice 9000 /tmp/a.txt",
            "unregister alice /tmp/a.txt",
            "list-files",
            "list-users",
            "badcmd"
        );
        for (String cmd : commands) {
            ProcessResult result = processor.process(cmd, "alice");
            assertEquals("END", result.responseLines().getLast(),
                "Response for '" + cmd + "' does not end with END");
        }
    }

    @Test
    void commandIsCaseInsensitive() {
        ProcessResult result = processor.process("REGISTER alice 9000 /tmp/a.txt", null);
        assertEquals("OK", result.responseLines().getFirst());
    }

    @Test
    void extraWhitespaceBetweenTokensIsHandled() {
        ProcessResult result = processor.process("register   alice   9000   /tmp/a.txt", null);
        assertEquals("OK", result.responseLines().getFirst());
    }
}
