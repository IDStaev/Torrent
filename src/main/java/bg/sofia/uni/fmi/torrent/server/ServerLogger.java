package bg.sofia.uni.fmi.torrent.server;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

class ServerLogger {

    private static final String LOG_FILE = "logs/torrent-server.log";
    private static ServerLogger instance;

    private final Logger julLogger;

    private ServerLogger() {
        julLogger = Logger.getLogger(ServerLogger.class.getName());
        julLogger.setUseParentHandlers(false);

        try {
            Files.createDirectories(Path.of("logs"));
            FileHandler fileHandler = new FileHandler(LOG_FILE, true);
            fileHandler.setFormatter(new MinimalFormatter());
            julLogger.addHandler(fileHandler);
        } catch (IOException e) {
            System.err.println("Failed to initialise log file at " + LOG_FILE + ": " + e.getMessage());
        }
    }

    static synchronized ServerLogger getInstance() {
        if (instance == null) {
            instance = new ServerLogger();
        }
        return instance;
    }

    void logInfo(String message) {
        julLogger.info(message);
    }

    void logWarning(String message) {
        julLogger.warning(message);
    }

    void logSevere(String message, Throwable cause, String username) {
        String prefixed = username != null ? "[user=" + username + "] " + message : message;
        julLogger.log(Level.SEVERE, prefixed, cause);
    }

    private static final class MinimalFormatter extends Formatter {
        @Override
        public String format(LogRecord record) {
            StringBuilder sb = new StringBuilder();
            sb.append(new java.util.Date(record.getMillis()));
            sb.append(" [").append(record.getLevel()).append("] ");
            sb.append(record.getMessage()).append(System.lineSeparator());
            if (record.getThrown() != null) {
                sb.append(stackTraceOf(record.getThrown()));
            }
            return sb.toString();
        }

        private String stackTraceOf(Throwable t) {
            java.io.StringWriter sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            return sw + System.lineSeparator();
        }
    }
}
