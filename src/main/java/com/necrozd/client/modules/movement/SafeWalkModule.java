package com.necrozd.client.modules.movement;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

/** Vanilla-compatible edge protection that only presses the normal sneak key. */
public final class SafeWalkModule extends Module {
    private final BooleanSetting includeBackwards = add(new BooleanSetting(
            "include_backwards", "Include Backwards", "Учитывать движение назад",
            "Protect edges while moving backwards too.", "Защищать от падения и при движении назад.", true));
    private final BlockPos.Mutable probe = new BlockPos.Mutable();
    private boolean applied;
    private boolean previousSneakState;

    public SafeWalkModule() {
        super("safe_walk", "SafeWalk", "Безопасный шаг",
                "Automatically holds vanilla sneak when the next step has no supporting block.",
                "Автоматически удерживает обычный присед, если следующий шаг ведёт за край блока.",
                ModuleCategory.MOVEMENT, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null || client.options == null) {
            release(client);
            return;
        }
        var player = client.player;
        double forward = (client.options.forwardKey.isPressed() ? 1.0D : 0.0D)
                - (includeBackwards.get() && client.options.backKey.isPressed() ? 1.0D : 0.0D);
        double strafe = (client.options.leftKey.isPressed() ? 1.0D : 0.0D)
                - (client.options.rightKey.isPressed() ? 1.0D : 0.0D);
        boolean moving = forward != 0.0D || strafe != 0.0D;
        boolean edge = false;
        if (moving && player.isOnGround() && !player.isTouchingWater()) {
            double yaw = Math.toRadians(player.getYaw());
            double dx = (-Math.sin(yaw) * forward + Math.cos(yaw) * strafe) * 0.8D;
            double dz = (Math.cos(yaw) * forward + Math.sin(yaw) * strafe) * 0.8D;
            probe.set((int) Math.floor(player.getX() + dx), (int) Math.floor(player.getY() - 0.1D),
                    (int) Math.floor(player.getZ() + dz));
            edge = client.world.getBlockState(probe).getCollisionShape(client.world, probe).isEmpty();
        }
        if (edge && !applied) {
            previousSneakState = client.options.sneakKey.isPressed();
            client.options.sneakKey.setPressed(true);
            applied = true;
        } else if (!edge && applied) {
            client.options.sneakKey.setPressed(previousSneakState);
            applied = false;
        }
    }

    private void release(MinecraftClient client) {
        if (applied && client != null && client.options != null) {
            client.options.sneakKey.setPressed(previousSneakState);
        }
        applied = false;
    }

    @Override
    public void onDisable() {
        release(MinecraftClient.getInstance());
    }

    @Override
    public void onWorldChange() {
        release(MinecraftClient.getInstance());
    }
}
