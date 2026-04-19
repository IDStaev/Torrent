package bg.sofia.uni.fmi.torrent.client;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

class MiniServer implements Runnable {

    private final int port;
    private final ClientLogger logger;

    MiniServer(int port, ClientLogger logger) {
        this.port = port;
        this.logger = logger;
    }

    @Override
    public void run() {
        try (ServerSocket serverSocket = new ServerSocket(port)) {
            logger.logInfo("Mini-server listening on port " + port);
            while (!Thread.currentThread().isInterrupted()) {
                Socket peer = serverSocket.accept();
                Thread handler = new Thread(
                    new MiniServerHandler(peer, logger),
                    "mini-server-handler-" + peer.getInetAddress().getHostAddress()
                );
                handler.setDaemon(true);
                handler.start();
            }
        } catch (IOException e) {
            if (!Thread.currentThread().isInterrupted()) {
                logger.logSevere("Mini-server error on port " + port, e);
                System.err.println("Mini-server encountered an error. See logs at "
                    + logger.logFilePath() + " for details.");
            }
        }
    }
}
