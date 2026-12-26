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
import com.necrozd.client.util.SafeFiles;
import com.necrozd.client.util.RotationManager;
import com.necrozd.client.util.TargetTracker;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

public final class PanicModule extends Module {
    private static volatile boolean panicking;
    private static boolean recoveryKeyWasPressed;
    private static boolean safeFilesMemoryOnlyBeforePanic;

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
        safeFilesMemoryOnlyBeforePanic = SafeFiles.isMemoryOnly();
        SafeFiles.setMemoryOnly(true);

        runPanicStep("disable modules", () -> {
            java.util.List<Module> modules = NecrozDLCClient.MODULES.all();
            for (int i = modules.size() - 1; i >= 0; i--) {
                Module module = modules.get(i);
                if (module != this && module.isEnabled()) module.setEnabled(false);
            }
        });

        if (folderMode.is("Hide")) runPanicStep("hide client folder", ClientStorage::hideRoot);
        else if (folderMode.is("WipeCache")) runPanicStep("wipe temporary cache", ClientStorage::wipeCache);

        runPanicStep("clear storage memory", ClientStorage::clearSensitive);
        runPanicStep("clear search list", com.necrozd.client.modules.render.SearchBlockList::clearMemory);
        runPanicStep("clear storage ESP cache", com.necrozd.client.modules.render.StorageEspModule::clearCache);
        runPanicStep("clear trajectory cache", com.necrozd.client.modules.render.TrajectoriesModule::clearCache);
        runPanicStep("clear visual renderer state", () -> {
            com.necrozd.client.modules.render.WallhackModule.setEspRequested(false);
            com.necrozd.client.modules.render.WallhackRenderer.invalidateCache();
            com.necrozd.client.modules.render.WallhackRenderer.release();
        });
        runPanicStep("clear cosmetics", com.necrozd.client.modules.render.CosmeticsModule::clear);
        runPanicStep("clear world visual buffers", () -> {
            com.necrozd.client.modules.render.JumpCirclesModule.clear();
            com.necrozd.client.modules.render.TrailsModule.clear();
        });
        runPanicStep("cancel reconnect", AutoReconnectModule::cancel);
        runPanicStep("stop Neuro Trainer", () -> com.necrozd.client.neural.NeuroTrainingManager.panicReset());
        runPanicStep("reset neural engine", NeuralCombatEngine::reset);
        runPanicStep("clear social memory", SocialManager::clearInMemory);
        runPanicStep("clear macro memory", MacroManager::clearInMemory);
        runPanicStep("clear GPS memory", GpsManager::clearInMemory);
        runPanicStep("stop spectating", SpectateManager::stop);
        runPanicStep("clear staff tracker", StaffTracker::clear);
        runPanicStep("reset ClickGUI render state", ClickGuiScreen::panicCleanup);
        runPanicStep("release UI GPU resources", () -> { com.necrozd.client.gui.KawaseBlur.shutdown(); com.necrozd.client.gui.RoundedShader.shutdown(); });
        runPanicStep("release atmosphere vignette", com.necrozd.client.gui.AtmosphereVignette::shutdown);

        runPanicStep("clear chat", () -> {
            if (client != null && client.inGameHud != null) {
                client.inGameHud.getChatHud().clear(true);
            }
        });
        runPanicStep("close client screens", () -> {
            if (client != null && (client.currentScreen instanceof ClickGuiScreen
                    || client.currentScreen instanceof HudEditorScreen)) {
                client.setScreen(null);
            }
        });

        runPanicStep("reset render budget", com.necrozd.client.core.RenderBudget::reset);
        runPanicStep("reset rotation", RotationManager::reset);
        runPanicStep("clear target tracker", TargetTracker::clear);
        runPanicStep("reset inventory guard", com.necrozd.client.util.InventoryActionGuard::reset);
        runPanicStep("clear event listeners", NecrozDLCClient.EVENTS::clear);
        runPanicStep("reset input states", NecrozDLCClient::resetInputStates);
        runPanicStep("dismiss notifications", Notifications::dismissAll);
    }

    @Override
    public void onDisable() {
        panicking = false;
        recoveryKeyWasPressed = false;
        SafeFiles.setMemoryOnly(safeFilesMemoryOnlyBeforePanic
                || com.necrozd.client.core.ConfigManager.isMemoryOnly());
        runPanicStep("reload client storage", ClientStorage::reload);
        runPanicStep("reload neural engine", NeuralCombatEngine::load);
        runPanicStep("reload social data", SocialManager::reload);
        runPanicStep("reload macros", MacroManager::load);
        runPanicStep("reload GPS data", GpsManager::load);
        runPanicStep("reset rotation after recovery", RotationManager::reset);
        runPanicStep("clear targets after recovery", TargetTracker::clear);
        runPanicStep("reset input after recovery", NecrozDLCClient::resetInputStates);
    }

    @Override
    public void onShutdown() {
        // Preserve the panic latch through process shutdown. Calling onDisable here
        // would reload cleared sensitive state and could cause shutdown persistence.
        if (panicking) {
            SafeFiles.setMemoryOnly(true);
            recoveryKeyWasPressed = false;
        }
    }

    private void deactivate() {
        panicking = false;
        setEnabled(false);
        Notifications.dismissAll();
    }

    private static void runPanicStep(String step, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException exception) {
            NecrozDLCClient.LOGGER.error("[necrozd] Panic cleanup step '{}' failed; remaining cleanup will continue",
                    step, exception);
        }
    }
}
