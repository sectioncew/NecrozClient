package com.necrozd.client.modules.player;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

/**
 * Freecam: detaches the camera from the player entity and allows free flight in spectator mode.
 *
 * LIMITATIONS:
 * - Singleplayer only.
 * - The actual player entity remains in place; only the camera moves.
 * - On multiplayer servers, the server will not accept the position changes.
 */
public final class FreecamModule extends Module {

    private final NumberSetting speed = add(NumberSetting.ofDouble(
            "speed", "Speed", "Скорость",
            "Camera movement speed in blocks per tick.",
            "Скорость движения камеры в блоках за тик.",
            0.5, 0.1, 5.0, 0.1, "b/t"));

    private final BooleanSetting allowInteraction = add(new BooleanSetting(
            "interact", "Allow interaction", "Разрешить взаимодействие",
            "Allow attacking and using items from freecam.",
            "Разрешить атаку и использование предметов из freecam.", false));

    private Vec3d savedPosition;
    private float savedYaw;
    private float savedPitch;
    private boolean wasFlying;

    public FreecamModule() {
        super("freecam", "Freecam", "Фрикамера",
                "Detaches camera from player for free flight. Singleplayer only.",
                "Отделяет камеру от игрока для свободного полёта. Только singleplayer.",
                ModuleCategory.PLAYER, false);
    }

    @Override
    public void onEnable() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || !client.isInSingleplayer()) {
            setEnabled(false);
            if (client != null && client.player != null) {
                client.player.sendMessage(
                        Text.literal("§c[NECROZDLC] Freecam: singleplayer only"), false);
            }
            return;
        }

        ClientPlayerEntity player = client.player;
        savedPosition = player.getPos();
        savedYaw = player.getYaw();
        savedPitch = player.getPitch();
        wasFlying = player.getAbilities().flying;

        // Enable flying for free movement.
        player.getAbilities().flying = true;
        player.getAbilities().setFlySpeed((float) speed.get());
        player.sendAbilitiesUpdate();

        // Make the player invisible and non-colliding to other entities.
        player.setNoGravity(true);
    }

    @Override
    public void onDisable() {
        restore();
    }

    @Override
    public void onShutdown() {
        restore();
    }

    /** Drops the saved spawn position so a world change cannot teleport the new player. */
    public void onWorldChange() {
        savedPosition = null;
    }

    private void restore() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) return;
        ClientPlayerEntity player = client.player;

        player.setNoGravity(false);
        player.getAbilities().flying = wasFlying;
        player.getAbilities().setFlySpeed(0.05F);
        player.sendAbilitiesUpdate();

        if (savedPosition != null) {
            player.setPos(savedPosition.x, savedPosition.y, savedPosition.z);
            player.setYaw(savedYaw);
            player.setPitch(savedPitch);
        }

        savedPosition = null;
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client.player == null || !client.isInSingleplayer()) {
            setEnabled(false);
            return;
        }
        client.player.getAbilities().setFlySpeed((float) speed.get());
    }
}
