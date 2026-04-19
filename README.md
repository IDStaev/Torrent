# Torrent — Peer-to-Peer File Exchange

A simplified P2P file-sharing system with a central tracker server. Clients share files directly with each other; the tracker only stores metadata.

## Architecture

```
TorrentServer  — central tracker (metadata only, no file storage)
TorrentClient  — user CLI + embedded mini-server for serving files to peers
```

### Package layout

```
bg.sofia.uni.fmi.torrent.server
    TorrentServer       — accept loop, entry point
    ClientHandler       — one thread per tracker connection
    CommandProcessor    — parses and dispatches tracker commands
    UserRegistry        — thread-safe in-memory store (ConcurrentHashMap)
    UserRecord          — per-user IP, mini-server port, file set
    ProcessResult       — return type for CommandProcessor
    ServerLogger        — JUL singleton → logs/torrent-server.log

bg.sofia.uni.fmi.torrent.client
    TorrentClient       — CLI loop, entry point
    ServerCommunicator  — persistent TCP connection to the tracker
    MiniServer          — embedded server that serves files to peers
    MiniServerHandler   — handles one incoming peer download request
    PeerDownloader      — connects to a peer mini-server and downloads a file
    UserDirectory       — local username→IP:port map, written to users.txt
    UserEntry           — record: ip + port
    ClientLogger        — JUL singleton → logs/torrent-client.log
```

## Running

**1. Start the tracker server** (default port 7778):
```bash
mvn exec:java -Dexec.mainClass="bg.sofia.uni.fmi.torrent.server.TorrentServer"
# or with a custom port:
mvn exec:java -Dexec.mainClass="bg.sofia.uni.fmi.torrent.server.TorrentServer" -Dexec.args="7778"
```

**2. Start a client** (args: `<serverHost> <serverPort> <miniServerPort>`):
```bash
# Alice — mini-server on port 9000
mvn exec:java -Dexec.mainClass="bg.sofia.uni.fmi.torrent.client.TorrentClient" -Dexec.args="localhost 7778 9000"

# Bob — mini-server on port 9001
mvn exec:java -Dexec.mainClass="bg.sofia.uni.fmi.torrent.client.TorrentClient" -Dexec.args="localhost 7778 9001"
```

All three arguments are optional; defaults are `localhost 7778 9000`.

## Client Commands

| Command | Description |
|---|---|
| `register <user> <file1> [file2 ...]` | Announce files available for download |
| `unregister <user> <file1> [file2 ...]` | Remove files from your listing |
| `list-files` | Show all files registered across all users |
| `download <user> <remote-path> <local-save-path>` | Download a file from a peer |
| `quit` | Disconnect and exit |

After a successful download the file is automatically registered with the tracker under your username so others can fetch it from you.

## How It Works

```
Alice registers /home/alice/photo.jpg with the tracker.

Bob types:  list-files
            → alice : /home/alice/photo.jpg

Bob types:  download alice /home/alice/photo.jpg C:/Downloads/photo.jpg
            1. Client looks up alice in local users.txt (no tracker contact)
            2. Connects to alice's mini-server
            3. Receives file bytes
            4. Auto-registers C:/Downloads/photo.jpg with the tracker
```

Every 30 seconds each client polls the tracker for the current user list and writes `users.txt` in the working directory:
```
alice - 127.0.0.1:9000
bob - 127.0.0.1:9001
```

## Tracker Protocol (text, UTF-8, newline-delimited)

**Client → Tracker:**
```
register <username> <miniServerPort> <absPath1> [absPath2 ...]
unregister <username> <absPath1> [absPath2 ...]
list-files
list-users
```

**Tracker → Client:**
```
OK
[payload lines]
END
```
or on error:
```
ERROR <message>
END
```

**Peer download (mini-server) protocol:**
```
Client → Peer:  download <absolutePath>
Peer → Client:  OK <filesize in bytes>\n<raw bytes>
            or  ERROR <message>\nEND
```

## Logs

| File | Contents |
|---|---|
| `logs/torrent-server.log` | Tracker errors and connection events |
| `logs/torrent-client.log` | Client errors and download events |

Technical details (stack traces, context) go to log files only. User-facing messages are plain language.

## Build

Requires Java 26 and Maven. No external dependencies.

```bash
mvn compile
mvn test
```
