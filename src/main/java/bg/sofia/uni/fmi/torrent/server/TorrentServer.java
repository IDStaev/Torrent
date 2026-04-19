package bg.sofia.uni.fmi.torrent.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class TorrentServer {

    private static final int DEFAULT_PORT = 7778;
    private static final int SOCKET_BACKLOG = 50;

    private final int port;
    private final UserRegistry registry;
    private final ServerLogger logger;
    private volatile boolean running;

    public TorrentServer(int port) {
        this.port = port;
        this.registry = new UserRegistry();
        this.logger = ServerLogger.getInstance();
    }

    public static void main(String[] args) {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("Invalid port argument '" + args[0] + "'. Using default: " + DEFAULT_PORT);
            }
        }
        new TorrentServer(port).start();
    }

    public void start() {
        try (ServerSocket serverSocket = new ServerSocket(port, SOCKET_BACKLOG)) {
            running = true;
            System.out.println("TorrentServer listening on port " + port);
            logger.logInfo("Server started on port " + port);
            acceptLoop(serverSocket);
        } catch (IOException e) {
            handleFatalStartup(e);
        }
    }

    private void acceptLoop(ServerSocket serverSocket) {
        while (running) {
            try {
                Socket client = serverSocket.accept();
                ClientHandler handler = new ClientHandler(client, registry, logger);
                Thread handlerThread = new Thread(handler,
                    "client-handler-" + client.getInetAddress().getHostAddress());
                handlerThread.setDaemon(true);
                handlerThread.start();
            } catch (IOException e) {
                if (running) {
                    logger.logSevere("Error accepting client connection", e, null);
                    System.err.println("Error accepting a client connection. See logs for details.");
                }
            }
        }
    }

    private void handleFatalStartup(Exception e) {
        logger.logSevere("Failed to start server on port " + port, e, null);
        System.err.println("Server failed to start. Check if port " + port
            + " is available. See logs at logs/torrent-server.log for details.");
    }
}
