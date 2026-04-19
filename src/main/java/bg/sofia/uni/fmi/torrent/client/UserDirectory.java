package bg.sofia.uni.fmi.torrent.client;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

class UserDirectory {

    private final ConcurrentHashMap<String, UserEntry> entries = new ConcurrentHashMap<>();
    private final Path filePath;
    private final ClientLogger logger;

    UserDirectory(Path filePath, ClientLogger logger) {
        this.filePath = filePath;
        this.logger = logger;
    }

    void update(Map<String, UserEntry> newEntries) {
        entries.clear();
        entries.putAll(newEntries);
        persist();
    }

    Optional<UserEntry> lookup(String username) {
        return Optional.ofNullable(entries.get(username));
    }

    private void persist() {
        List<String> lines = new ArrayList<>();
        for (var e : entries.entrySet()) {
            lines.add(e.getKey() + " - " + e.getValue().ip() + ":" + e.getValue().port());
        }
        try {
            Files.createDirectories(filePath.getParent() == null ? Path.of(".") : filePath.getParent());
            Files.write(filePath, lines);
        } catch (IOException e) {
            logger.logSevere("Failed to persist user directory to " + filePath, e);
        }
    }
}
