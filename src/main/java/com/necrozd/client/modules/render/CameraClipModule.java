package com.necrozd.client.modules.render;

import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;

/** Removes only the third-person camera's block-distance clamp. */
public final class CameraClipModule extends Module {
    private static volatile boolean active;

    public CameraClipModule() {
        super("camera_clip", "Camera Clip", "Камера сквозь блоки",
                "Allows the third-person camera to move through blocks.",
                "Позволяет камере отдаляться сквозь блоки в режиме от третьего лица.",
                ModuleCategory.RENDER, false);
    }

    @Override public void onEnable() { active = true; }
    @Override public void onDisable() { active = false; }
    @Override public void onShutdown() { active = false; }
    @Override public void onWorldChange() { active = isEnabled(); }

    public static boolean isActive() {
        return active && !com.necrozd.client.modules.misc.PanicModule.isPanicking();
    }

    @Override public void onTick(MinecraftClient client) {
        if (client == null || client.world == null || client.player == null) return;
        active = isEnabled();
    }
}
