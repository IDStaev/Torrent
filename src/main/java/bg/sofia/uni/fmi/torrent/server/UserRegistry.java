package bg.sofia.uni.fmi.torrent.server;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

class UserRegistry {

    private final ConcurrentHashMap<String, UserRecord> users = new ConcurrentHashMap<>();

    void registerFiles(String username, String ip, int miniServerPort, List<String> filePaths) {
        UserRecord record = users.computeIfAbsent(username, k -> new UserRecord(ip, miniServerPort));
        record.addFiles(filePaths);
    }

    void unregisterFiles(String username, List<String> filePaths) {
        UserRecord record = users.get(username);
        if (record != null) {
            record.removeFiles(filePaths);
        }
    }

    void removeUser(String username) {
        users.remove(username);
    }

    List<String> listAllFiles() {
        List<String> result = new ArrayList<>();
        for (var entry : users.entrySet()) {
            String username = entry.getKey();
            for (String path : entry.getValue().getFilePaths()) {
                result.add(username + " : " + path);
            }
        }
        return result;
    }

    List<String> listUsers() {
        List<String> result = new ArrayList<>();
        for (var entry : users.entrySet()) {
            UserRecord r = entry.getValue();
            result.add(entry.getKey() + " " + r.getIp() + " " + r.getMiniServerPort());
        }
        return result;
    }
}
