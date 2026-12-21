package com.necrozd.client.command;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.util.Notifications;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Local '.' command dispatcher. Nothing is ever sent to the server. */
public final class CommandManager {

    public static final String PREFIX = ".";

    private static final Map<String, Command> COMMANDS = new LinkedHashMap<>();

    private CommandManager() {
    }

    public static void register(Command command) {
        if (command == null) return;
        if (COMMANDS.containsKey(command.name())) {
            NecrozDLCClient.LOGGER.warn("[necrozd] duplicate command name '{}'; keeping the first one", command.name());
            return;
        }
        COMMANDS.put(command.name(), command);
    }

    public static List<Command> all() {
        return new ArrayList<>(COMMANDS.values());
    }

    public static Command find(String token) {
        for (Command command : COMMANDS.values()) {
            if (command.matches(token)) {
                return command;
            }
        }
        return null;
    }

    /** @return true when the message was a client command and must not be sent. */
    public static boolean handle(String message) {
        if (message == null || !message.startsWith(PREFIX)) {
            return false;
        }
        if (com.necrozd.client.modules.misc.PanicModule.isPanicking()) {
            // Panic disables local commands, but never leak a client prefix to server chat.
            return true;
        }
        if (message.length() < 2) {
            chat("Enter a command after the prefix. Try .help", Formatting.YELLOW);
            return true;
        }
        String body = message.substring(PREFIX.length()).trim();
        if (body.isEmpty()) {
            return true;
        }
        String[] parts = tokenize(body);
        // `.""` is a valid quoted empty token sequence: tokenize() returns no
        // tokens for it. Swallow it locally instead of throwing out of the
        // ALLOW_CHAT callback (which would break chat sending).
        if (parts.length == 0) return true;
        Command command = find(parts[0]);
        if (command == null) {
            Notifications.error("Unknown command: " + parts[0]);
            chat("Unknown command '" + parts[0] + "'. Try .help", Formatting.RED);
            return true;
        }
        String[] args = new String[parts.length - 1];
        System.arraycopy(parts, 1, args, 0, args.length);
        try {
            command.execute(args);
        } catch (Exception e) {
            NecrozDLCClient.LOGGER.error("[necrozd] command '{}' failed", command.name(), e);
            Notifications.error("Command failed: " + command.name());
            chat("Usage: " + PREFIX + command.usage(), Formatting.YELLOW);
        }
        return true;
    }

    /** Returns the next Tab completion as a complete chat-field value, or null. */
    public static String complete(String input) {
        if (input == null || !input.startsWith(PREFIX)
                || com.necrozd.client.modules.misc.PanicModule.isPanicking()) return null;
        String body = input.substring(1);
        boolean trailingSpace = !body.isEmpty() && Character.isWhitespace(body.charAt(body.length() - 1));
        String[] tokens = body.trim().isEmpty() ? new String[0] : body.trim().split("\\s+");
        int argumentIndex = trailingSpace ? tokens.length : tokens.length - 1;
        String partial = trailingSpace || tokens.length == 0 ? "" : tokens[tokens.length - 1];
        String commandName = tokens.length == 0 ? "" : tokens[0];
        List<String> candidates = new ArrayList<>();

        if (tokens.length == 0 || (tokens.length == 1 && !trailingSpace)) {
            for (Command command : all()) {
                candidates.add(command.name());
                candidates.addAll(command.aliases());
            }
        } else {
            String normalized = commandName.toLowerCase(java.util.Locale.ROOT);
            if ("cfg".equals(normalized) || "config".equals(normalized)) {
                if (argumentIndex <= 1) candidates.addAll(List.of("save", "load", "delete", "list", "info", "preset", "dir", "reset"));
                else if (argumentIndex == 2 && tokens.length > 1
                        && ("load".equalsIgnoreCase(tokens[1]) || "delete".equalsIgnoreCase(tokens[1])
                        || "info".equalsIgnoreCase(tokens[1]))) {
                    candidates.addAll(com.necrozd.client.core.ConfigProfilesManager.list());
                } else if (argumentIndex == 2 && tokens.length > 1 && "preset".equalsIgnoreCase(tokens[1])) {
                    candidates.addAll(List.of("funtime", "spookytime", "holyworld", "legit", "pvp", "blatant", "default"));
                }
            } else if ("friend".equals(normalized) || "staff".equals(normalized)) {
                if (argumentIndex <= 1) candidates.addAll(List.of("add", "remove", "list", "clear"));
                else if (argumentIndex == 2) candidates.addAll(onlinePlayerNames());
            } else if ("spec".equals(normalized)) {
                if (argumentIndex <= 1) candidates.addAll(onlinePlayerNames());
                candidates.add("off");
            } else if ("macros".equals(normalized)) {
                if (argumentIndex <= 1) candidates.addAll(List.of("add", "remove", "list", "clear"));
                else if (argumentIndex == 3) candidates.addAll(keyNames());
            } else if ("itembind".equals(normalized)) {
                if (argumentIndex <= 1) candidates.addAll(List.of("mode", "auto", "trapka", "plast", "disorient", "dust", "fireball", "aura", "freeze"));
                else if (argumentIndex == 2 && tokens.length > 1 && "mode".equalsIgnoreCase(tokens[1])) {
                    candidates.addAll(List.of("normal", "smart", "maximum"));
                } else if (argumentIndex == 2 && tokens.length > 1 && "auto".equalsIgnoreCase(tokens[1])) {
                    candidates.addAll(List.of("trapka", "plast", "disorient", "dust", "fireball", "aura", "freeze"));
                } else if (argumentIndex == 3 && tokens.length > 1 && "auto".equalsIgnoreCase(tokens[1])) {
                    candidates.addAll(List.of("on", "off"));
                } else if (argumentIndex == 2) candidates.addAll(keyNames());
            } else if ("gps".equals(normalized)) {
                if (argumentIndex <= 1) candidates.addAll(List.of("add", "remove", "set", "off", "list"));
                else if (argumentIndex == 2 && tokens.length > 1
                        && ("remove".equalsIgnoreCase(tokens[1]) || "set".equalsIgnoreCase(tokens[1]))) {
                    candidates.addAll(com.necrozd.client.util.GpsManager.names());
                }
            } else if ("bind".equals(normalized) || "toggle".equals(normalized)) {
                if (argumentIndex <= 1) {
                    for (com.necrozd.client.core.Module module : NecrozDLCClient.MODULES.all()) {
                        candidates.add(module.getId());
                    }
                    if ("bind".equals(normalized)) candidates.addAll(List.of("list", "clear"));
                } else if ("bind".equals(normalized) && argumentIndex == 2) {
                    candidates.addAll(keyNames());
                }
            } else if ("search".equals(normalized)) {
                if (argumentIndex <= 1) candidates.addAll(List.of("add", "remove", "list", "clear", "reset"));
                else if (argumentIndex == 2 && tokens.length > 1 && "remove".equalsIgnoreCase(tokens[1]))
                    candidates.addAll(java.util.Arrays.asList(com.necrozd.client.modules.render.SearchBlockList.snapshot()));
            } else if ("help".equals(normalized) && argumentIndex <= 1) {
                for (Command command : all()) candidates.add(command.name());
            }
        }

        String needle = partial.toLowerCase(java.util.Locale.ROOT);
        String selected = null;
        for (String candidate : candidates) {
            if (candidate.toLowerCase(java.util.Locale.ROOT).startsWith(needle)) {
                selected = candidate;
                break;
            }
        }
        if (selected == null) return null;
        String prefix = input.substring(0, input.length() - partial.length());
        return prefix + selected + " ";
    }

    private static List<String> onlinePlayerNames() {
        List<String> names = new ArrayList<>();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.getNetworkHandler() == null) return names;
        for (net.minecraft.client.network.PlayerListEntry entry : client.getNetworkHandler().getPlayerList()) {
            names.add(entry.getProfile().getName());
        }
        return names;
    }

    private static List<String> keyNames() {
        List<String> keys = new ArrayList<>();
        for (char key = 'A'; key <= 'Z'; key++) keys.add(String.valueOf(key));
        for (char key = '0'; key <= '9'; key++) keys.add(String.valueOf(key));
        for (int key = 1; key <= 12; key++) keys.add("F" + key);
        keys.addAll(List.of("LMB", "RMB", "MMB", "MOUSE1", "MOUSE2", "MOUSE3", "MOUSE4", "MOUSE5", "MOUSE6", "MOUSE7", "MOUSE8", "RSHIFT", "LSHIFT", "RCTRL", "LCTRL", "SPACE"));
        return keys;
    }

    /** Whitespace split with double-quote grouping. */
    private static String[] tokenize(String body) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '"') {
                quoted = !quoted;
            } else if (!quoted && Character.isWhitespace(c)) {
                if (current.length() > 0) {
                    tokens.add(current.toString());
                    current.setLength(0);
                }
            } else {
                current.append(c);
            }
        }
        if (current.length() > 0) {
            tokens.add(current.toString());
        }
        return tokens.toArray(new String[0]);
    }

    /** Client-side only chat line. Never transmitted. */
    public static void chat(String message, Formatting color) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) {
            client.player.sendMessage(Text.literal("[NECROZDLC] ").formatted(Formatting.DARK_PURPLE)
                    .append(Text.literal(message).formatted(color)), false);
        }
    }

    public static void ok(String message) {
        Notifications.ok(message);
    }

    public static void info(String message) {
        chat(message, Formatting.GRAY);
    }

    public static void warn(String message) {
        Notifications.warn(message);
        chat(message, Formatting.YELLOW);
    }

    public static void error(String message) {
        Notifications.error(message);
        chat(message, Formatting.RED);
    }
}