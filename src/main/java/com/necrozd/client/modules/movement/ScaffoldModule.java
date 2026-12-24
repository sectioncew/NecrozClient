package com.necrozd.client.modules.movement;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/** Multiplayer-safe scaffold: places ordinary held blocks through vanilla interaction packets. */
public final class ScaffoldModule extends Module {
    private final BooleanSetting tower = add(new BooleanSetting(
            "tower", "Tower", "Башня", "Jump upward while continuously placing blocks.",
            "Подниматься вверх при непрерывной укладке блоков.", false));
    private final BooleanSetting autoSelect = add(new BooleanSetting(
            "auto_select", "Auto Select", "Автовыбор блоков", "Temporarily select the best available hotbar block.",
            "Автоматически выбирать доступный блок на панели.", true));
    private final NumberSetting delay = add(NumberSetting.ofInt(
            "delay", "Place Delay", "Задержка", "Ticks between placement attempts.",
            "Тиков между попытками установки.", 1, 0, 5, " ticks"));
    private int cooldown;
    private int previousSlot = -1;

    public ScaffoldModule() {
        super("scaffold", "Scaffold", "Скаффолд",
                "Places blocks beneath the player using normal server interactions.",
                "Устанавливает блоки под игроком через обычное взаимодействие с сервером.",
                ModuleCategory.MOVEMENT, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || client.interactionManager == null || client.currentScreen != null
                || client.player.isSpectator() || client.player.isSneaking()
                || client.player.isTouchingWater() || client.player.isInLava()) return;
        if (cooldown > 0) { cooldown--; return; }
        int slot = findBlock(client);
        if (slot < 0) return;
        int original = client.player.getInventory().selectedSlot;
        if (autoSelect.get() && slot != original) {
            client.player.getInventory().selectedSlot = slot;
            client.getNetworkHandler().sendPacket(new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(slot));
        }
        BlockPos target = BlockPos.ofFloored(client.player.getX(),
                client.player.getY() - 0.15D, client.player.getZ());
        BlockHitResult hit = findSupport(client, target);
        if (hit != null) {
            client.interactionManager.interactBlock(client.player, Hand.MAIN_HAND, hit);
            client.player.swingHand(Hand.MAIN_HAND);
            cooldown = delay.getInt();
            if (tower.get() && client.player.isOnGround()
                    && client.options.jumpKey.isPressed()) {
                client.player.setVelocity(client.player.getVelocity().x, 0.42D,
                        client.player.getVelocity().z);
            }
        }
        if (autoSelect.get() && slot != original) {
            client.player.getInventory().selectedSlot = original;
            client.getNetworkHandler().sendPacket(new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(original));
        }
    }

    private static int findBlock(MinecraftClient client) {
        int selected = client.player.getInventory().selectedSlot;
        if (isPlaceable(client.player.getInventory().getStack(selected))) return selected;
        for (int i = 0; i < 9; i++) if (isPlaceable(client.player.getInventory().getStack(i))) return i;
        return -1;
    }

    private static boolean isPlaceable(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem
                && stack.getItem() != net.minecraft.item.Items.BEDROCK;
    }

    private static BlockHitResult findSupport(MinecraftClient client, BlockPos target) {
        for (Direction side : Direction.values()) {
            BlockPos neighbor = target.offset(side);
            if (client.world.getBlockState(neighbor).isReplaceable()
                    || client.world.getBlockState(neighbor).getCollisionShape(client.world, neighbor).isEmpty()) continue;
            Vec3d hit = Vec3d.ofCenter(neighbor).add(
                    side.getOffsetX() * 0.5D, side.getOffsetY() * 0.5D, side.getOffsetZ() * 0.5D);
            return new BlockHitResult(hit, side.getOpposite(), neighbor, false);
        }
        return null;
    }

    @Override public void onDisable() { cooldown = 0; previousSlot = -1; }
    @Override public void onWorldChange() { onDisable(); }
}
