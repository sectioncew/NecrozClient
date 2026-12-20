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
        if (message == null || !message.startsWith(PREFIX) || message.length() < 2) {
            return false;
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
        if (com.necrozd.client.modules.misc.PanicModule.isPanicking()
                && !"help".equalsIgnoreCase(parts[0])
                && !"panic".equalsIgnoreCase(parts[0])
                && !"unload".equalsIgnoreCase(parts[0])) {
            Notifications.warn("Panic mode active. Press the recovery key to restore the client.");
            return true;
        }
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