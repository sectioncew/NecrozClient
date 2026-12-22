package com.necrozd.client.modules.movement;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.gui.ClickGuiScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import org.lwjgl.glfw.GLFW;

/** Allows ordinary movement input and optional arrow-key look while a GUI is open. */
public final class GuiMoveModule extends Module {

    private static volatile boolean active;
    private static volatile boolean allowServerContainers;
    private static volatile boolean cameraWithArrows;

    private final BooleanSetting serverContainers = add(new BooleanSetting(
            "server_containers", "Allow Server Containers", "Разрешить серверные контейнеры",
            "Allow movement in server-side inventories and containers.",
            "Разрешить движение в серверных инвентарях и контейнерах.", false));

    private final BooleanSetting arrowCamera = add(new BooleanSetting(
            "arrow_camera", "Arrow Camera", "Камера на стрелках",
            "Use the arrow keys to turn the camera while a supported GUI is open.",
            "Поворачивать камеру стрелками при открытом поддерживаемом меню.", true));

    public GuiMoveModule() {
        super("gui_move", "Gui Move", "Движение в меню",
                "Move and jump in inventories, containers and ClickGUI.",
                "Позволяет ходить и прыгать в инвентаре, контейнерах и ClickGUI.",
                ModuleCategory.MOVEMENT, false);
    }

    @Override
    public void onEnable() {
        sync();
    }

    @Override
    public void onDisable() {
        active = false;
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return;
        sync();
        if (!cameraWithArrows || !isSupportedScreen(client) || client.player == null
                || client.getWindow() == null) return;

        long window = client.getWindow().getHandle();
        double yaw = 0.0D;
        double pitch = 0.0D;
        if (GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT) == GLFW.GLFW_PRESS) yaw += 3.0D;
        if (GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT) == GLFW.GLFW_PRESS) yaw -= 3.0D;
        if (GLFW.glfwGetKey(window, GLFW.GLFW_KEY_UP) == GLFW.GLFW_PRESS) pitch += 3.0D;
        if (GLFW.glfwGetKey(window, GLFW.GLFW_KEY_DOWN) == GLFW.GLFW_PRESS) pitch -= 3.0D;
        if (yaw != 0.0D || pitch != 0.0D) {
            client.player.changeLookDirection(yaw, pitch);
        }
    }

    private void sync() {
        allowServerContainers = serverContainers.get();
        cameraWithArrows = arrowCamera.get();
        active = isEnabled();
    }

    /** Used by KeyboardInputMixin to decide whether to temporarily expose keys. */
    public static boolean shouldApply(MinecraftClient client) {
        if (client == null || client.player == null) return false;
        if (client.currentScreen instanceof ClickGuiScreen) return true;
        if (!active || !isSupportedScreen(client)) return false;
        if (client.currentScreen instanceof HandledScreen<?>
                && !client.isInSingleplayer() && !allowServerContainers) return false;
        return true;
    }

    private static boolean isSupportedScreen(MinecraftClient client) {
        return client != null && (client.currentScreen instanceof HandledScreen<?>
                || client.currentScreen instanceof ClickGuiScreen);
    }
}