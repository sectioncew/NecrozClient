package com.necrozd.client.command;

import com.google.gson.JsonPrimitive;
import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.ClientPreferences;
import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.Setting;
import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import com.necrozd.client.security.IntegrityVerifier;
import com.necrozd.client.social.SocialManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.List;
import java.util.Locale;

public final class Commands {

    private Commands() {}

    public static void registerAll() {

        CommandManager.register(new Command("panic", "panic",
                "Disable active modules and block module keybinds until recovery key is pressed.",
                "Отключить активные модули до нажатия клавиши восстановления.") {
            @Override
            public void execute(String[] args) {
                com.necrozd.client.modules.misc.PanicModule.activate();
            }
        });

        CommandManager.register(new Command("unload", "unload",
                "Alias for Panic mode.", "Псевдоним режима Panic.") {
            @Override
            public void execute(String[] args) {
                com.necrozd.client.modules.misc.PanicModule.activate();
            }
        });

        // ===== .cfg =====
        CommandManager.register(new Command("cfg", "cfg <save|load|delete|list|info|preset|dir|reset> [name]",
                "Manage complete client profiles", "Управление полными профилями клиента", "config") {
            @Override
            public void execute(String[] args) {
                if (args == null || args.length == 0) {
                    CommandManager.warn("Usage: .cfg <save|load|delete|list|info|preset|dir|reset> [name]");
                    return;
                }
                String action = args[0].toLowerCase(Locale.ROOT);
                switch (action) {
                    case "save" -> {
                        if (args.length < 2) {
                            CommandManager.warn("Usage: .cfg save <name>");
                            return;
                        }
                        String name = com.necrozd.client.core.ConfigProfilesManager.normalize(args[1]);
                        if (!com.necrozd.client.core.ConfigProfilesManager.isValidName(name)) {
                            CommandManager.warn("Invalid profile name (a-z, 0-9, _ or -, max 32).");
                            return;
                        }
                        if (com.necrozd.client.core.ConfigProfilesManager.save(name, NecrozDLCClient.MODULES)) {
                            CommandManager.ok("Profile saved: " + name);
                        } else {
                            CommandManager.error("Could not save profile: " + name);
                        }
                    }
                    case "load" -> {
                        if (args.length < 2) {
                            CommandManager.warn("Usage: .cfg load <name>");
                            return;
                        }
                        String name = com.necrozd.client.core.ConfigProfilesManager.normalize(args[1]);
                        int applied = com.necrozd.client.core.ConfigProfilesManager.load(name, NecrozDLCClient.MODULES);
                        if (applied >= 0) CommandManager.ok("Profile loaded: " + name + " (" + applied + " settings)");
                        else CommandManager.error("Profile not found, invalid or incompatible: " + name);
                    }
                    case "delete" -> {
                        if (args.length < 2) {
                            CommandManager.warn("Usage: .cfg delete <name>");
                            return;
                        }
                        String name = com.necrozd.client.core.ConfigProfilesManager.normalize(args[1]);
                        if (com.necrozd.client.core.ConfigProfilesManager.delete(name)) {
                            CommandManager.ok("Profile deleted: " + name);
                        } else {
                            CommandManager.error("Profile not found: " + name);
                        }
                    }
                    case "list" -> {
                        List<String> names = com.necrozd.client.core.ConfigProfilesManager.list();
                        if (names.isEmpty()) {
                            CommandManager.info("No saved profiles.");
                        } else {
                            String active = com.necrozd.client.core.ConfigProfilesManager.activeName();
                            CommandManager.info("Profiles: " + String.join(", ", names.stream()
                                    .map(name -> name.equals(active) ? "[" + name + "]" : name).toList()));
                        }
                    }
                    case "info" -> {
                        if (args.length < 2) {
                            CommandManager.warn("Usage: .cfg info <name>");
                            return;
                        }
                        String summary = com.necrozd.client.core.ConfigProfilesManager.info(args[1],
                                NecrozDLCClient.MODULES);
                        if (summary == null) CommandManager.error("Profile not found or invalid: " + args[1]);
                        else CommandManager.info(summary);
                    }
                    case "preset" -> {
                        if (args.length < 2) {
                            CommandManager.warn("Usage: .cfg preset <funtime|spookytime|holyworld|legit|pvp|default>");
                            return;
                        }
                        if (com.necrozd.client.core.ConfigPresetManager.apply(args[1])) {
                            CommandManager.ok("Preset applied: " + args[1].toLowerCase(Locale.ROOT));
                        } else {
                            CommandManager.warn("Unknown preset. Use funtime, spookytime, holyworld, legit, pvp or default.");
                        }
                    }
                    case "dir" -> openConfigDirectory();
                    case "reset" -> {
                        for (Module module : NecrozDLCClient.MODULES.all()) module.resetToDefaultState();
                        ClientPreferences.get().resetDefaults();
                        com.necrozd.client.core.ConfigManager.markDirty();
                        CommandManager.ok("Modules, settings, HUD layout and theme reset to defaults.");
                    }
                    default -> CommandManager.warn("Usage: .cfg <save|load|delete|list|dir|reset> [name]");
                }
            }
        });

        // ===== .search =====
        CommandManager.register(new SearchCommand());

        // ===== .help =====
        CommandManager.register(new Command("help", "help [command]",
                "Show available commands", "Показать доступные команды", "h", "?") {
            @Override
            public void execute(String[] args) {
                if (args != null && args.length > 0) {
                    Command command = CommandManager.find(args[0]);
                    if (command == null) {
                        CommandManager.warn("Unknown command: " + args[0]);
                        return;
                    }
                    CommandManager.info("." + command.usage());
                    CommandManager.info(command.description());
                    switch (command.name()) {
                        case "search" -> {
                            CommandManager.info(".search add <namespace:block> — добавить блок в поиск.");
                            CommandManager.info(".search remove <namespace:block> | list | clear | reset");
                        }
                        case "cfg" -> {
                            CommandManager.info(".cfg save <name> — save modules, settings, binds, HUD and theme.");
                            CommandManager.info(".cfg load <name> — validate and apply a profile.");
                            CommandManager.info(".cfg delete <name> | info <name> | preset <funtime|spookytime|holyworld|legit|pvp|default> | list | dir | reset");
                            CommandManager.info("Example: .cfg save pvp");
                        }
                        case "friend", "staff" -> {
                            CommandManager.info("." + command.name() + " add <nick> | remove <nick> | list | clear");
                            CommandManager.info("Example: ." + command.name() + " add PlayerName");
                        }
                        case "macros" -> {
                            CommandManager.info(".macros add <name> <key> <text or /command>");
                            CommandManager.info(".macros remove <name> | list | clear");
                            CommandManager.info("Example: .macros add lobby F6 /lobby");
                        }
                        case "itembind" -> {
                            CommandManager.info(".itembind mode <normal|smart|maximum>");
                            CommandManager.info(".itembind auto <trapka|plast|disorient|dust|fireball|aura|freeze> <on|off>");
                            CommandManager.info(".itembind <item> <key|none> — ручной бинд; мышь: LMB/RMB/MMB/MOUSE4-MOUSE8.");
                        }
                        case "gps" -> {
                            CommandManager.info(".gps add <name> [x y z] | remove <name> | set <name>");
                            CommandManager.info(".gps off | list");
                            CommandManager.info("Example: .gps add base");
                        }
                        case "spec" -> CommandManager.info(".spec <online player> | .spec off");
                        case "bind" -> {
                            CommandManager.info(".bind <module> <key|none> | .bind list | .bind clear");
                            CommandManager.info("Keys: A-Z, 0-9, F1-F12, LMB/RMB/MMB, MOUSE4-MOUSE8.");
                        }
                        default -> {
                        }
                    }
                    return;
                }

                CommandManager.info("NECROZDLC commands:");
                for (Command command : CommandManager.all()) {
                    CommandManager.info(" ." + command.usage() + " - " + command.description());
                }
                CommandManager.info("Prefix: " + CommandManager.PREFIX);
            }
        });

        // ===== .toggle =====
        CommandManager.register(new Command("toggle", "toggle <module>",
                "Toggle a module on/off", "Включить/выключить модуль", "t") {
            @Override
            public void execute(String[] args) {
                if (args == null || args.length == 0) {
                    CommandManager.warn("Usage: .toggle <module>");
                    return;
                }
                Module module = findModule(join(args));
                if (module == null) {
                    CommandManager.warn("Module not found: " + join(args));
                    return;
                }
                module.toggle();
                CommandManager.info(module.getName() + (module.isEnabled() ? " enabled" : " disabled"));
            }
        });

        // ===== .friend =====
        CommandManager.register(new Command("friend", "friend <add|remove|list|clear> [name]",
                "Manage friend list", "Управление списком друзей", "f") {
            @Override
            public void execute(String[] args) {
                if (args == null || args.length == 0) {
                    CommandManager.warn("Usage: .friend <add|remove|list|clear> [name]");
                    return;
                }
                String action = args[0].toLowerCase(Locale.ROOT);
                switch (action) {
                    case "add" -> {
                        String name = args.length >= 2 ? args[1] : getTargetedPlayerName();
                        if (name == null || name.isBlank()) {
                            CommandManager.warn("Usage: .friend add <name> (or look at a player)");
                            return;
                        }
                        if (SocialManager.addFriend(name)) {
                            CommandManager.info("Friend added: " + name);
                        } else {
                            CommandManager.warn("Already in friends: " + name);
                        }
                    }
                    case "remove", "del" -> {
                        if (args.length < 2) {
                            CommandManager.warn("Usage: .friend remove <name>");
                            return;
                        }
                        if (SocialManager.removeFriend(args[1])) {
                            CommandManager.info("Friend removed: " + args[1]);
                        } else {
                            CommandManager.warn("Not in friends: " + args[1]);
                        }
                    }
                    case "list" -> {
                        List<String> friends = SocialManager.friends();
                        if (friends.isEmpty()) {
                            CommandManager.info("Friends list is empty.");
                        } else {
                            CommandManager.info("Friends (" + friends.size() + "): " + String.join(", ", friends));
                        }
                    }
                    case "clear" -> {
                        SocialManager.clearFriends();
                        CommandManager.info("Friends list cleared.");
                    }
                    default -> CommandManager.warn("Unknown action: " + action);
                }
            }
        });

        // ===== .staff =====
        CommandManager.register(new Command("staff", "staff <add|remove|list|clear> [name]",
                "Manage staff list", "Управление списком стаффа", "s") {
            @Override
            public void execute(String[] args) {
                if (args == null || args.length == 0) {
                    CommandManager.warn("Usage: .staff <add|remove|list|clear> [name]");
                    return;
                }
                String action = args[0].toLowerCase(Locale.ROOT);
                switch (action) {
                    case "add" -> {
                        String name = args.length >= 2 ? args[1] : getTargetedPlayerName();
                        if (name == null || name.isBlank()) {
                            CommandManager.warn("Usage: .staff add <name> (or look at a player)");
                            return;
                        }
                        if (SocialManager.addStaff(name)) {
                            CommandManager.info("Staff added: " + name);
                        } else {
                            CommandManager.warn("Already in staff: " + name);
                        }
                    }
                    case "remove", "del" -> {
                        if (args.length < 2) {
                            CommandManager.warn("Usage: .staff remove <name>");
                            return;
                        }
                        if (SocialManager.removeStaff(args[1])) {
                            CommandManager.info("Staff removed: " + args[1]);
                        } else {
                            CommandManager.warn("Not in staff: " + args[1]);
                        }
                    }
                    case "list" -> {
                        List<String> staff = SocialManager.staff();
                        if (staff.isEmpty()) {
                            CommandManager.info("Staff list is empty.");
                        } else {
                            CommandManager.info("Staff (" + staff.size() + "): " + String.join(", ", staff));
                        }
                    }
                    case "clear" -> {
                        SocialManager.clearStaff();
                        CommandManager.info("Staff list cleared.");
                    }
                    default -> CommandManager.warn("Unknown action: " + action);
                }
            }
        });

        // ===== .verify =====
        CommandManager.register(new Command("verify", "verify",
                "Show build authenticity status", "Показать статус подлинности сборки") {
            @Override
            public void execute(String[] args) {
                String fingerprint = IntegrityVerifier.shortFingerprint();
                CommandManager.info("Authenticity: " + IntegrityVerifier.status()
                        + " | fingerprint: " + (fingerprint.isEmpty() ? "n/a" : fingerprint)
                        + " | " + IntegrityVerifier.detail());
            }
        });

        // ===== .lang =====
        CommandManager.register(new Command("lang", "lang <ru|en|next>",
                "Switch interface language", "Сменить язык интерфейса") {
            @Override
            public void execute(String[] args) {
                if (args == null || args.length == 0) {
                    CommandManager.info("Language: " + ClientPreferences.get().language());
                    return;
                }
                String value = args[0].toLowerCase(Locale.ROOT);
                if ("next".equals(value)) {
                    ClientPreferences.get().nextLanguage();
                } else if ("ru".equals(value) || "ru_ru".equals(value) || "rus".equals(value)) {
                    ClientPreferences.get().setLanguage("ru_ru");
                } else if ("en".equals(value) || "en_us".equals(value) || "eng".equals(value)) {
                    ClientPreferences.get().setLanguage("en_us");
                } else {
                    CommandManager.warn("Usage: .lang <ru|en|next>");
                    return;
                }
                CommandManager.info("Language: " + ClientPreferences.get().language());
            }
        });

        // ===== .theme =====
        CommandManager.register(new Command("theme", "theme <id|next|list>",
                "Change interface theme", "Сменить тему интерфейса") {
            @Override
            public void execute(String[] args) {
                if (args == null || args.length == 0) {
                    CommandManager.info("Theme: " + ThemeManager.current().name
                            + " (" + ThemeManager.current().id + ")");
                    return;
                }
                String value = args[0].toLowerCase(Locale.ROOT);
                if ("list".equals(value)) {
                    StringBuilder ids = new StringBuilder();
                    for (Theme theme : Theme.values()) {
                        if (ids.length() > 0) ids.append(", ");
                        ids.append(theme.id);
                    }
                    CommandManager.info("Themes: " + ids);
                    return;
                }
                Theme theme = "next".equals(value) ? ThemeManager.next() : Theme.byId(value);
                if (theme == null || (!"next".equals(value) && !theme.id.equalsIgnoreCase(value))) {
                    CommandManager.warn("Unknown theme '" + value + "'. Use .theme list");
                    return;
                }
                ClientPreferences.get().setTheme(theme);
                CommandManager.info("Theme: " + theme.name + " (" + theme.id + ")");
            }
        });

        // ===== .hudscale =====
        CommandManager.register(new Command("hudscale", "hudscale <module> <scale>",
                "Set a HUD widget scale (0.6-1.8)", "Задать масштаб HUD-виджета (0.6-1.8)") {
            @Override
            public void execute(String[] args) {
                if (args == null || args.length < 2) {
                    CommandManager.warn("Usage: .hudscale <module> <0.6-1.8>");
                    return;
                }
                Module module = findModule(args[0]);
                if (module == null || !module.isHud()) {
                    CommandManager.warn("HUD module not found: " + args[0]);
                    return;
                }
                try {
                    double scale = Double.parseDouble(args[1]);
                    if (!Double.isFinite(scale) || scale < 0.6 || scale > 1.8) {
                        CommandManager.warn("Scale must be between 0.6 and 1.8");
                        return;
                    }
                    ClientPreferences.get().setHudScale(module.getId(), scale);
                    CommandManager.info(module.getName() + " scale: "
                            + ClientPreferences.get().hudScale(module.getId()));
                } catch (NumberFormatException e) {
                    CommandManager.warn("Invalid scale: " + args[1]);
                }
            }
        });

        // ===== .spec =====
        CommandManager.register(new Command("spec", "spec <player> | spec off",
                "Spectate a streamed online player without movement packets.",
                "Наблюдать за загруженным игроком без пакетов перемещения.") {
            @Override
            public void execute(String[] args) {
                if (args == null || args.length == 0) {
                    CommandManager.warn("Usage: .spec <player> | .spec off");
                    return;
                }
                if ("off".equalsIgnoreCase(args[0])) {
                    com.necrozd.client.util.SpectateManager.stop();
                    CommandManager.ok("Spectate disabled.");
                    return;
                }
                if (com.necrozd.client.util.SpectateManager.start(args[0])) {
                    CommandManager.ok("Spectating " + args[0] + ". Use .spec off to return.");
                } else {
                    CommandManager.warn("Player is not currently streamed in your world or absent from Tab.");
                }
            }
        });

        // ===== .gps =====
        CommandManager.register(new Command("gps", "gps <add|remove|set|off|list> ...",
                "Manage server-bound waypoints and direction HUD.",
                "Управление GPS-точками сервера и указателем HUD.") {
            @Override
            public void execute(String[] args) {
                if (args == null || args.length == 0) {
                    CommandManager.warn("Usage: .gps <add|remove|set|off|list> ...");
                    return;
                }
                switch (args[0].toLowerCase(Locale.ROOT)) {
                    case "add" -> {
                        if (args.length != 2 && args.length != 5) {
                            CommandManager.warn("Usage: .gps add <name> [x y z]");
                            return;
                        }
                        boolean added;
                        if (args.length == 2) {
                            added = com.necrozd.client.util.GpsManager.addCurrent(
                                    args[1], MinecraftClient.getInstance());
                        } else {
                            try {
                                double x = Double.parseDouble(args[2]);
                                double y = Double.parseDouble(args[3]);
                                double z = Double.parseDouble(args[4]);
                                added = com.necrozd.client.util.GpsManager.add(
                                        args[1], x, y, z, MinecraftClient.getInstance());
                            } catch (NumberFormatException exception) {
                                CommandManager.warn("Coordinates must be valid numbers.");
                                return;
                            }
                        }
                        if (added) CommandManager.ok("Waypoint saved: " + args[1]);
                        else CommandManager.error("Could not save waypoint. Check name and world state.");
                    }
                    case "remove" -> {
                        if (args.length < 2) {
                            CommandManager.warn("Usage: .gps remove <name>");
                            return;
                        }
                        if (com.necrozd.client.util.GpsManager.remove(args[1])) {
                            CommandManager.ok("Waypoint removed: " + args[1]);
                        } else {
                            CommandManager.warn("Waypoint not found: " + args[1]);
                        }
                    }
                    case "set" -> {
                        if (args.length < 2) {
                            CommandManager.warn("Usage: .gps set <name>");
                            return;
                        }
                        if (com.necrozd.client.util.GpsManager.setActive(args[1])) {
                            CommandManager.ok("Active waypoint: " + args[1]);
                        } else {
                            CommandManager.warn("Waypoint not found: " + args[1]);
                        }
                    }
                    case "off" -> {
                        com.necrozd.client.util.GpsManager.clearActive();
                        CommandManager.ok("GPS indicator disabled.");
                    }
                    case "list" -> {
                        List<String> points = com.necrozd.client.util.GpsManager.list();
                        if (points.isEmpty()) CommandManager.info("No saved waypoints.");
                        else for (String point : points) CommandManager.info(point);
                    }
                    default -> CommandManager.warn("Usage: .gps <add|remove|set|off|list> ...");
                }
            }
        });

        // ===== .macros =====
        CommandManager.register(new Command("macros", "macros <add|remove|list|clear> ...",
                "Manage in-game keyboard macros", "Управление игровыми клавиатурными макросами") {
            @Override
            public void execute(String[] args) {
                if (args == null || args.length == 0) {
                    CommandManager.warn("Usage: .macros <add|remove|list|clear> ...");
                    return;
                }
                switch (args[0].toLowerCase(Locale.ROOT)) {
                    case "add" -> {
                        if (args.length < 4) {
                            CommandManager.warn("Usage: .macros add <name> <key> <text or /command>");
                            return;
                        }
                        int key = MacroManager.parseKey(args[2]);
                        if (key < 0 && args[2].matches("[0-9]+")) {
                            try { key = Integer.parseInt(args[2]); } catch (NumberFormatException ignored) { key = -1; }
                        }
                        String text = String.join(" ", java.util.Arrays.copyOfRange(args, 3, args.length));
                        if (MacroManager.add(args[1], key, text)) {
                            CommandManager.ok("Macro added: " + args[1] + " [" + MacroManager.keyName(key) + "]");
                        } else {
                            CommandManager.error("Invalid macro, duplicate name, key or text.");
                        }
                    }
                    case "remove" -> {
                        if (args.length < 2) {
                            CommandManager.warn("Usage: .macros remove <name>");
                            return;
                        }
                        if (MacroManager.remove(args[1])) CommandManager.ok("Macro removed: " + args[1]);
                        else CommandManager.warn("Macro not found: " + args[1]);
                    }
                    case "list" -> {
                        List<String> macros = MacroManager.list();
                        if (macros.isEmpty()) CommandManager.info("No macros configured.");
                        else for (String macro : macros) CommandManager.info(macro);
                    }
                    case "clear" -> {
                        MacroManager.clear();
                        CommandManager.ok("Macros cleared.");
                    }
                    default -> CommandManager.warn("Usage: .macros <add|remove|list|clear> ...");
                }
            }
        });

        // ===== .bind =====
        CommandManager.register(new Command("bind", "bind <module> <key|none> | bind <list|clear>",
                "Manage module keybinds", "Управление клавишами модулей") {
            @Override
            public void execute(String[] args) {
                if (args == null || args.length == 0) {
                    CommandManager.warn("Usage: .bind <module> <key|none> | .bind list | .bind clear");
                    return;
                }
                if ("list".equalsIgnoreCase(args[0])) {
                    for (Module module : NecrozDLCClient.MODULES.all()) {
                        KeySetting setting = module.keybindSetting();
                        if (setting != null && !setting.isNone()) {
                            CommandManager.info(module.getName() + ": " + setting.getKeyName());
                        }
                    }
                    return;
                }
                if ("clear".equalsIgnoreCase(args[0])) {
                    for (Module module : NecrozDLCClient.MODULES.all()) {
                        KeySetting setting = module.keybindSetting();
                        if (setting != null) setting.setKeyCode(-1);
                    }
                    NecrozDLCClient.rebuildModuleKeyBindings();
                    CommandManager.ok("All module keybinds cleared.");
                    return;
                }
                if (args.length < 2) {
                    CommandManager.warn("Usage: .bind <module> <key|none>");
                    return;
                }
                Module module = findModule(args[0]);
                if (module == null) {
                    CommandManager.warn("Module not found: " + args[0]);
                    return;
                }
                KeySetting bind = module.keybindSetting();
                if (bind == null) {
                    CommandManager.error("Module has no keybind: " + module.getId());
                    return;
                }
                int key = "none".equalsIgnoreCase(args[1]) ? -1 : MacroManager.parseKey(args[1]);
                if (key < 0 && !"none".equalsIgnoreCase(args[1])) {
                    try { key = Integer.parseInt(args[1]); } catch (NumberFormatException ignored) { key = -1; }
                }
                if (!KeySetting.isValidKeyCode(key)) {
                    CommandManager.warn("Unsupported key: " + args[1]);
                    return;
                }
                bind.setKeyCode(key);
                NecrozDLCClient.rebuildModuleKeyBindings();
                CommandManager.ok(module.getName() + " bind: " + bind.getKeyName());
            }
        });

        // ===== .itembind =====
        CommandManager.register(new Command("itembind", "itembind <mode|auto|item> ...",
                "Configure ServerItems modes, automation and keyboard/mouse binds.",
                "Настроить режимы ServerItems, автоматику и бинды.") {
            @Override
            public void execute(String[] args) {
                if (args == null || args.length == 0) {
                    CommandManager.warn("Usage: .itembind mode <normal|smart|maximum> | auto <item> <on|off> | <item> <key|none>");
                    return;
                }
                Module module = NecrozDLCClient.MODULES.byId("server_items");
                if (!(module instanceof com.necrozd.client.modules.player.ServerItemsModule items)) {
                    CommandManager.error("Server Items module is unavailable.");
                    return;
                }
                if ("mode".equalsIgnoreCase(args[0])) {
                    if (args.length < 2 || !items.setMode(args[1])) {
                        CommandManager.warn("Usage: .itembind mode <normal|smart|maximum>");
                        return;
                    }
                    CommandManager.ok("ServerItems mode: " + items.getMode());
                    return;
                }
                if ("auto".equalsIgnoreCase(args[0])) {
                    if (args.length < 3 || !("on".equalsIgnoreCase(args[2]) || "off".equalsIgnoreCase(args[2]))
                            || !items.setAuto(args[1], "on".equalsIgnoreCase(args[2]))) {
                        CommandManager.warn("Usage: .itembind auto <trapka|plast|disorient|dust|fireball|aura|freeze> <on|off>");
                        return;
                    }
                    CommandManager.ok("Auto " + args[1] + ": " + args[2].toLowerCase(java.util.Locale.ROOT));
                    return;
                }
                if (args.length < 2) {
                    CommandManager.warn("Usage: .itembind <item> <key|none>");
                    return;
                }
                Setting setting = module.getSetting(args[0]);
                if (!(setting instanceof KeySetting bind)) {
                    CommandManager.warn("Unknown item action: " + args[0]);
                    return;
                }
                int key = "none".equalsIgnoreCase(args[1]) ? -1 : MacroManager.parseKey(args[1]);
                if (!KeySetting.isValidKeyCode(key)) {
                    CommandManager.warn("Unsupported key: " + args[1]);
                    return;
                }
                bind.setKeyCode(key);
                CommandManager.ok(args[0] + " bind: " + bind.getKeyName());
            }
        });

        // ===== .set =====
        CommandManager.register(new Command("set", "set <module> <setting> <value>",
                "Set a module setting", "Изменить настройку модуля") {
            @Override
            public void execute(String[] args) {
                if (args == null || args.length < 3) {
                    CommandManager.warn("Usage: .set <module> <setting> <value>");
                    return;
                }
                Module module = findModule(args[0]);
                if (module == null) {
                    CommandManager.warn("Module not found: " + args[0]);
                    return;
                }
                Setting setting = module.getSetting(args[1]);
                if (setting == null) {
                    CommandManager.warn("Setting not found: " + args[1] + " (module " + module.getId() + ")");
                    return;
                }
                boolean applied;
                try {
                    switch (setting.type()) {
                        case "boolean" -> {
                            String v = args[2].toLowerCase(Locale.ROOT);
                            applied = ("true".equals(v) || "1".equals(v) || "on".equals(v))
                                    ? setting.read(new JsonPrimitive(true))
                                    : ("false".equals(v) || "0".equals(v) || "off".equals(v))
                                        && setting.read(new JsonPrimitive(false));
                        }
                        case "int", "double" -> applied = setting.read(
                                new JsonPrimitive(Double.parseDouble(args[2])));
                        case "key" -> applied = setting.read(new JsonPrimitive(Integer.parseInt(args[2])));
                        default -> applied = setting.read(new JsonPrimitive(args[2]));
                    }
                } catch (NumberFormatException e) {
                    applied = false;
                }
                if (applied) CommandManager.info(module.getName() + "." + setting.getId()
                        + " = " + setting.write().getAsString());
                else CommandManager.warn("Invalid value for " + setting.getId()
                        + " (" + setting.type() + "): " + args[2]);
            }
        });

        // ===== .neuro =====
        CommandManager.register(new Command("neuro", "neuro <create|train|list|info|delete|active> [name]",
                "Train and select RAM-only neural rotation profiles with a local practice actor.",
                "Обучение и выбор RAM-профилей нейроротации на локальном тренировочном боте.", "neural") {
            @Override
            public void execute(String[] args) {
                if (args == null || args.length == 0) {
                    CommandManager.info("Active: " + com.necrozd.client.neural.NeuroTrainingManager.activeProfile()
                            + " | Profiles: " + com.necrozd.client.neural.NeuroTrainingManager.list());
                    return;
                }
                var manager = com.necrozd.client.neural.NeuroTrainingManager.class;
                String action = args[0].toLowerCase(Locale.ROOT);
                switch (action) {
                    case "create" -> {
                        if (args.length < 2 || !com.necrozd.client.neural.NeuroTrainingManager.create(args[1])) {
                            CommandManager.warn("Usage: .neuro create <name> (a-z, 0-9, _ or -, max 24; unique)");
                        } else CommandManager.ok("Neuro profile created in RAM: " + args[1]);
                    }
                    case "train" -> {
                        if (com.necrozd.client.neural.NeuroTrainingManager.isTraining()) {
                            String name = com.necrozd.client.neural.NeuroTrainingManager.trainingName();
                            com.necrozd.client.neural.NeuroTrainingManager.stop(MinecraftClient.getInstance());
                            CommandManager.ok("Training completed and profile activated: " + name);
                        } else if (args.length < 2 || !com.necrozd.client.neural.NeuroTrainingManager.start(
                                args[1], MinecraftClient.getInstance())) {
                            CommandManager.warn("Usage: .neuro train <existing-name> (join a world first)");
                        } else CommandManager.ok("Training started. Track the local NEURO TRAINER and attack it; repeat .neuro train to finish.");
                    }
                    case "list" -> CommandManager.info("Neuro profiles: "
                            + com.necrozd.client.neural.NeuroTrainingManager.list());
                    case "info" -> {
                        if (args.length < 2) { CommandManager.warn("Usage: .neuro info <name>"); return; }
                        String info = com.necrozd.client.neural.NeuroTrainingManager.info(args[1]);
                        if (info == null) CommandManager.error("Neuro profile not found: " + args[1]);
                        else CommandManager.info(info);
                    }
                    case "delete" -> {
                        if (args.length < 2 || !com.necrozd.client.neural.NeuroTrainingManager.delete(args[1])) {
                            CommandManager.warn("Usage: .neuro delete <name> (default cannot be deleted)");
                        } else CommandManager.ok("Neuro profile deleted: " + args[1]);
                    }
                    case "active", "select", "use" -> {
                        if (args.length < 2 || !com.necrozd.client.neural.NeuroTrainingManager.select(args[1])) {
                            CommandManager.warn("Usage: .neuro active <existing-name>");
                        } else CommandManager.ok("Active Neuro profile: " + args[1]);
                    }
                    default -> CommandManager.warn("Usage: .neuro <create|train|list|info|delete|active> [name]");
                }
            }
        });
    }

    private static void openConfigDirectory() {
        java.nio.file.Path directory = com.necrozd.client.storage.ClientStorage.configsDirectory();
        try {
            if (java.awt.Desktop.isDesktopSupported()) {
                java.awt.Desktop.getDesktop().open(directory.toFile());
            } else {
                throw new UnsupportedOperationException("Desktop API unavailable");
            }
        } catch (Exception first) {
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            String command = os.contains("win") ? "explorer"
                    : os.contains("mac") ? "open" : "xdg-open";
            try {
                new ProcessBuilder(command, directory.toString()).start();
            } catch (Exception second) {
                CommandManager.warn("Could not open folder. Path: " + directory);
            }
        }
        CommandManager.info("Configs directory: " + directory);
    }

    private static String[] joinArgs(String head, String[] args, int fromIndex) {
        if (args == null || fromIndex >= args.length) return new String[]{head};
        String[] out = new String[1 + (args.length - fromIndex)];
        out[0] = head;
        System.arraycopy(args, fromIndex, out, 1, args.length - fromIndex);
        return out;
    }

    private static String join(String[] args) {
        return String.join(" ", args).trim();
    }

    private static Module findModule(String query) {
        if (query == null || query.isBlank()) return null;
        String q = query.trim().toLowerCase(Locale.ROOT);
        Module byId = NecrozDLCClient.MODULES.byId(q.replace(' ', '_'));
        if (byId != null) return byId;
        for (Module module : NecrozDLCClient.MODULES.all()) {
            if (module.getId().equalsIgnoreCase(q) || module.getEnglishName().equalsIgnoreCase(query.trim())) {
                return module;
            }
        }
        for (Module module : NecrozDLCClient.MODULES.all()) {
            if (module.getEnglishName().toLowerCase(Locale.ROOT).startsWith(q) || module.getId().startsWith(q.replace(' ', '_'))) {
                return module;
            }
        }
        return null;
    }

    private static String getTargetedPlayerName() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.targetedEntity == null) return null;
        Entity target = client.targetedEntity;
        if (target instanceof PlayerEntity player) {
            return player.getGameProfile().getName();
        }
        return null;
    }
}
