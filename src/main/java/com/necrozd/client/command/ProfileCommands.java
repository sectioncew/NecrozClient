package com.necrozd.client.command;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.ConfigProfilesManager;
import com.necrozd.client.core.Lang;

import java.util.List;
import java.util.Locale;

/**
 * Registers the ".profile" command for named configuration presets.
 *
 * Usage:
 *   .profile list                    - list all saved profiles
 *   .profile save <name>             - save current module state
 *   .profile load <name>             - load a profile
 *   .profile delete <name>           - delete a profile
 *   .profile rename <old> <new>      - rename a profile
 */
public final class ProfileCommands {

    private ProfileCommands() {
    }

    public static void register() {
        CommandManager.register(new Command(
                "profile",
                "profile <save|load|list|delete|rename> [name] [newName]",
                "Named module presets. Save/load/share configurations.",
                "Именованные пресеты модулей. Сохраняй/загружай/делись конфигурациями.",
                "prof", "preset") {

            @Override
            public void execute(String[] args) {
                if (args == null || args.length < 1) {
                    CommandManager.warn("Usage: .profile <save|load|list|delete|rename> [name] [newName]");
                    return;
                }
                String action = args[0].toLowerCase(Locale.ROOT);

                switch (action) {
                    case "list", "ls" -> handleList();
                    case "save" -> {
                        if (args.length < 2) {
                            CommandManager.warn("Usage: .profile save <name>");
                            return;
                        }
                        handleSave(args[1]);
                    }
                    case "load" -> {
                        if (args.length < 2) {
                            CommandManager.warn("Usage: .profile load <name>");
                            return;
                        }
                        handleLoad(args[1]);
                    }
                    case "delete", "del", "rm" -> {
                        if (args.length < 2) {
                            CommandManager.warn("Usage: .profile delete <name>");
                            return;
                        }
                        handleDelete(args[1]);
                    }
                    case "rename", "mv" -> {
                        if (args.length < 3) {
                            CommandManager.warn("Usage: .profile rename <old> <new>");
                            return;
                        }
                        handleRename(args[1], args[2]);
                    }
                    default -> CommandManager.warn("Unknown action: " + action
                            + ". Use save/load/list/delete/rename.");
                }
            }
        });
    }

    private static void handleList() {
        List<String> names = ConfigProfilesManager.list();
        if (names.isEmpty()) {
            CommandManager.info(Lang.get("No profiles yet.", "Профилей пока нет."));
            return;
        }
        CommandManager.info(Lang.get("Profiles:", "Профили:") + " " + String.join(", ", names));
    }

    private static void handleSave(String rawName) {
        String name = ConfigProfilesManager.normalize(rawName);
        if (!ConfigProfilesManager.isValidName(name)) {
            CommandManager.error("Invalid name. Use a-z, 0-9, _ , - (max 32 chars).");
            return;
        }
        if (ConfigProfilesManager.save(name, NecrozDLCClient.MODULES)) {
            CommandManager.ok(Lang.get("Profile saved: ", "Профиль сохранён: ") + name);
        } else {
            CommandManager.error("Profile save failed.");
        }
    }

    private static void handleLoad(String rawName) {
        String name = ConfigProfilesManager.normalize(rawName);
        if (!ConfigProfilesManager.isValidName(name)) {
            CommandManager.error("Invalid profile name.");
            return;
        }
        int applied = ConfigProfilesManager.load(name, NecrozDLCClient.MODULES);
        if (applied < 0) {
            CommandManager.error("Profile not found or unreadable: " + name);
        } else {
            CommandManager.ok(Lang.get("Profile loaded: ", "Профиль загружен: ") + name
                    + " (" + applied + " settings)");
        }
    }

    private static void handleDelete(String rawName) {
        String name = ConfigProfilesManager.normalize(rawName);
        if (!ConfigProfilesManager.isValidName(name)) {
            CommandManager.error("Invalid profile name.");
            return;
        }
        if (ConfigProfilesManager.delete(name)) {
            CommandManager.ok(Lang.get("Profile deleted: ", "Профиль удалён: ") + name);
        } else {
            CommandManager.error("No such profile: " + name);
        }
    }

    private static void handleRename(String rawFrom, String rawTo) {
        String from = ConfigProfilesManager.normalize(rawFrom);
        String to = ConfigProfilesManager.normalize(rawTo);
        if (!ConfigProfilesManager.isValidName(from) || !ConfigProfilesManager.isValidName(to)) {
            CommandManager.error("Invalid profile name(s).");
            return;
        }
        if (ConfigProfilesManager.rename(from, to)) {
            CommandManager.ok(from + " → " + to);
        } else {
            CommandManager.error("Rename failed (source missing or target exists).");
        }
    }
}