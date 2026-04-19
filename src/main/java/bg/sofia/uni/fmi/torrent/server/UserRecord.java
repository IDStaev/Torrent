package bg.sofia.uni.fmi.torrent.server;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArraySet;

class UserRecord {

    private final String ip;
    private final int miniServerPort;
    private final Set<String> filePaths;

    UserRecord(String ip, int miniServerPort) {
        this.ip = ip;
        this.miniServerPort = miniServerPort;
        this.filePaths = new CopyOnWriteArraySet<>();
    }

    void addFiles(Collection<String> paths) {
        filePaths.addAll(paths);
    }

    void removeFiles(Collection<String> paths) {
        filePaths.removeAll(paths);
    }

    Set<String> getFilePaths() {
        return Collections.unmodifiableSet(filePaths);
    }

    String getIp() {
        return ip;
    }

    int getMiniServerPort() {
        return miniServerPort;
    }
}
