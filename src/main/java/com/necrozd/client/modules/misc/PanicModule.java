package com.necrozd.client.modules.misc;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.gui.ClickGuiScreen;
import com.necrozd.client.gui.HudEditorScreen;
import com.necrozd.client.storage.ClientStorage;
import com.necrozd.client.neural.NeuralCombatEngine;
import com.necrozd.client.social.SocialManager;
import com.necrozd.client.command.MacroManager;
import com.necrozd.client.util.GpsManager;
import com.necrozd.client.util.SpectateManager;
import com.necrozd.client.util.StaffTracker;
import com.necrozd.client.util.Notifications;
import com.necrozd.client.util.RotationManager;
import com.necrozd.client.util.TargetTracker;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

public final class PanicModule extends Module {
    private static volatile boolean panicking;
    private static boolean recoveryKeyWasPressed;

    private final KeySetting recoveryKey = add(new KeySetting(
            "unpanic_key", "Unpanic Key", "Клавиша восстановления",
            "Key that exits Panic mode.", "Клавиша выхода из режима Panic.",
            GLFW.GLFW_KEY_F12));
    private final ModeSetting folderMode = add(new ModeSetting(
            "folder_mode", "Folder Mode", "Режим папки",
            "Hide the client folder or wipe temporary cache.", "Скрыть папку клиента или очистить временный кэш.",
            0, "Hide", "WipeCache", "None"));

    public PanicModule() {
        super("panic", "Panic", "Паника",
                "Immediately disables active modules and blocks module keybinds.",
                "Мгновенно отключает модули и блокирует их бинды.",
                ModuleCategory.MISC, false);
    }

    public static boolean isPanicking() {
        return panicking;
    }

    public static void activate() {
        Module module = NecrozDLCClient.MODULES.byId("panic");
        if (module != null && !module.isEnabled()) module.setEnabled(true);
    }

    public static void pollRecoveryKey(MinecraftClient client) {
        if (!panicking || client == null || client.getWindow() == null) return;
        Module module = NecrozDLCClient.MODULES.byId("panic");
        if (!(module instanceof PanicModule panic)) return;

        int key = panic.recoveryKey.getKeyCode();
        boolean pressed = key >= GLFW.GLFW_KEY_SPACE
                && GLFW.glfwGetKey(client.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
        if (pressed && !recoveryKeyWasPressed) panic.deactivate();
        recoveryKeyWasPressed = pressed;
    }

    @Override
    public void onEnable() {
        if (panicking) return;
        panicking = true;
        MinecraftClient client = MinecraftClient.getInstance();
        int recoveryCode = recoveryKey.getKeyCode();
        recoveryKeyWasPressed = client != null && client.getWindow() != null
                && recoveryCode >= GLFW.GLFW_KEY_SPACE
                && GLFW.glfwGetKey(client.getWindow().getHandle(), recoveryCode) == GLFW.GLFW_PRESS;

        boolean keepMemoryOnly = com.necrozd.client.core.ConfigManager.isMemoryOnly();
        Module auraModule = NecrozDLCClient.MODULES.byId("kill_aura");
        if (auraModule instanceof com.necrozd.client.modules.combat.KillAuraModule aura) aura.panicReset();
        java.util.List<Module> modules = NecrozDLCClient.MODULES.all();
        for (int i = modules.size() - 1; i >= 0; i--) {
            Module module = modules.get(i);
            if (module != this && module.isEnabled()) module.setEnabled(false);
        }

        if (keepMemoryOnly) com.necrozd.client.core.ConfigManager.setMemoryOnly(true);

        if (folderMode.is("Hide")) {
            ClientStorage.hideRoot();
        } else if (folderMode.is("WipeCache")) {
            ClientStorage.wipeCache();
        }
        ClientStorage.clearSensitive();
        com.necrozd.client.modules.render.SearchBlockList.clearMemory();
        com.necrozd.client.modules.render.StorageEspModule.clearCache();
        com.necrozd.client.modules.render.TrajectoriesModule.clearCache();
        AutoReconnectModule.cancel();
        NeuralCombatEngine.reset();
        SocialManager.clearInMemory();
        MacroManager.clearInMemory();
        GpsManager.clearInMemory();
        SpectateManager.stop();
        StaffTracker.clear();

        if (client != null && client.inGameHud != null) {
            client.inGameHud.getChatHud().clear(true);
        }

        if (client != null && (client.currentScreen instanceof ClickGuiScreen
                || client.currentScreen instanceof HudEditorScreen)) {
            client.setScreen(null);
        }

        RotationManager.reset();
        TargetTracker.clear();
        com.necrozd.client.util.InventoryActionGuard.reset();
        NecrozDLCClient.EVENTS.clear();
        NecrozDLCClient.resetInputStates();
        Notifications.dismissAll();
    }

    @Override
    public void onDisable() {
        panicking = false;
        recoveryKeyWasPressed = false;
        ClientStorage.reload();
        NeuralCombatEngine.load();
        SocialManager.reload();
        MacroManager.load();
        GpsManager.load();
        RotationManager.reset();
        TargetTracker.clear();
        NecrozDLCClient.resetInputStates();
    }

    @Override
    public void onShutdown() {
        // Preserve the panic latch through process shutdown. Calling onDisable here
        // would reload cleared sensitive state and could cause shutdown persistence.
        if (panicking) recoveryKeyWasPressed = false;
    }

    private void deactivate() {
        panicking = false;
        setEnabled(false);
        Notifications.dismissAll();
    }
}
