package bg.sofia.uni.fmi.torrent.server;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

class CommandProcessor {

    private static final String CMD_REGISTER = "register";
    private static final String CMD_UNREGISTER = "unregister";
    private static final String CMD_LIST_FILES = "list-files";
    private static final String CMD_LIST_USERS = "list-users";

    private final UserRegistry registry;
    private final ServerLogger logger;
    private final String clientIp;

    CommandProcessor(UserRegistry registry, ServerLogger logger, String clientIp) {
        this.registry = registry;
        this.logger = logger;
        this.clientIp = clientIp;
    }

    ProcessResult process(String rawLine, String currentUser) {
        String[] tokens = rawLine.trim().split("\\s+");
        String command = tokens[0].toLowerCase();

        try {
            return switch (command) {
                case CMD_REGISTER   -> handleRegister(tokens);
                case CMD_UNREGISTER -> handleUnregister(tokens, currentUser);
                case CMD_LIST_FILES -> handleListFiles();
                case CMD_LIST_USERS -> handleListUsers();
                default -> result(error("Unknown command: " + command), null);
            };
        } catch (IllegalArgumentException e) {
            return result(error(e.getMessage()), null);
        } catch (Exception e) {
            logger.logSevere("Unexpected error processing command: " + rawLine, e, currentUser);
            return result(error("An internal server error occurred. Contact the administrator."), null);
        }
    }

    private ProcessResult handleRegister(String[] tokens) {
        requireTokens(tokens, 4, CMD_REGISTER);

        String username = tokens[1];
        int port = parsePort(tokens[2]);
        List<String> paths = Arrays.asList(tokens).subList(3, tokens.length);

        registry.registerFiles(username, clientIp, port, paths);
        return result(ok(), username);
    }

    private ProcessResult handleUnregister(String[] tokens, String currentUser) {
        requireTokens(tokens, 3, CMD_UNREGISTER);

        String username = tokens[1];
        List<String> paths = Arrays.asList(tokens).subList(2, tokens.length);

        registry.unregisterFiles(username, paths);
        return result(ok(), null);
    }

    private ProcessResult handleListFiles() {
        List<String> lines = new ArrayList<>();
        lines.add("OK");
        lines.addAll(registry.listAllFiles());
        lines.add("END");
        return new ProcessResult(lines, null);
    }

    private ProcessResult handleListUsers() {
        List<String> lines = new ArrayList<>();
        lines.add("OK");
        lines.addAll(registry.listUsers());
        lines.add("END");
        return new ProcessResult(lines, null);
    }

    private void requireTokens(String[] tokens, int minArgs, String commandName) {
        if (tokens.length < minArgs) {
            throw new IllegalArgumentException(
                "Usage: " + commandName + " requires at least " + (minArgs - 1) + " argument(s).");
        }
    }

    private int parsePort(String token) {
        try {
            int port = Integer.parseInt(token);
            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException("Port must be between 1 and 65535.");
            }
            return port;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid port number: " + token);
        }
    }

    private static List<String> ok() {
        return List.of("OK", "END");
    }

    private static List<String> error(String message) {
        return List.of("ERROR " + message, "END");
    }

    private static ProcessResult result(List<String> lines, String username) {
        return new ProcessResult(lines, username);
    }
}
