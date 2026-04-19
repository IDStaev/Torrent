package bg.sofia.uni.fmi.torrent.client;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.FileHandler;
import java.util.logging.Formatter;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

class ClientLogger {

    private static final String LOG_FILE = "logs/torrent-client.log";
    private static ClientLogger instance;

    private final Logger julLogger;

    private ClientLogger() {
        julLogger = Logger.getLogger(ClientLogger.class.getName());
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

    static synchronized ClientLogger getInstance() {
        if (instance == null) {
            instance = new ClientLogger();
        }
        return instance;
    }

    void logInfo(String message) {
        julLogger.info(message);
    }

    void logSevere(String message, Throwable cause) {
        julLogger.log(Level.SEVERE, message, cause);
    }

    String logFilePath() {
        return Path.of(LOG_FILE).toAbsolutePath().toString();
    }

    private static final class MinimalFormatter extends Formatter {
        @Override
        public String format(LogRecord record) {
            StringBuilder sb = new StringBuilder();
            sb.append(new java.util.Date(record.getMillis()));
            sb.append(" [").append(record.getLevel()).append("] ");
            sb.append(record.getMessage()).append(System.lineSeparator());
            if (record.getThrown() != null) {
                StringWriter sw = new StringWriter();
                record.getThrown().printStackTrace(new PrintWriter(sw));
                sb.append(sw).append(System.lineSeparator());
            }
            return sb.toString();
        }
    }
}
