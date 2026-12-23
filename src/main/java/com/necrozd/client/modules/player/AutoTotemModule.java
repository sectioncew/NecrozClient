package com.necrozd.client.modules.player;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.util.InventoryActionGuard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.vehicle.TntMinecartEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.screen.PlayerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.BlockPos;

/** Automatically swaps a hotbar totem into the offhand when danger is near. */
public final class AutoTotemModule extends Module {

    private static final int OFFHAND_CONTAINER_SLOT = 45;

    private final NumberSetting threshold = add(NumberSetting.ofDouble(
            "health_threshold", "HP Threshold", "Порог здоровья",
            "Swap to a totem when health reaches this value.",
            "Перекладывать тотем при достижении этого уровня здоровья.",
            8.0, 1.0, 20.0, 0.5, " HP"));
    private final NumberSetting fallDistance = add(NumberSetting.ofDouble(
            "fall_distance", "Fall Distance", "Высота падения",
            "Equip a totem while falling at least this far.",
            "Экипировать тотем при падении с такой высоты.", 4.0, 2.0, 20.0, 0.5, "m"));
    private final NumberSetting explosionRange = add(NumberSetting.ofDouble(
            "explosion_range", "Explosion Range", "Радиус взрыва",
            "Watch for crystals and charged respawn anchors within this range.",
            "Проверять кристаллы и заряженные якоря в этом радиусе.", 6.0, 2.0, 12.0, 0.5, "m"));
    private final BooleanSetting keepOffhand = add(new BooleanSetting(
            "keep_offhand", "Keep Offhand", "Не заменять offhand",
            "Do not replace an occupied offhand slot.", "Не заменять занятый слот второй руки.", false));
    private final BooleanSetting returnPrevious = add(new BooleanSetting(
            "return_previous", "Return Previous Item", "Вернуть предмет",
            "Restore the displaced offhand item when danger has passed.",
            "Вернуть вытесненный предмет второй руки после опасности.", true));
    private final NumberSetting minDelay = add(NumberSetting.ofInt(
            "min_delay", "Minimum Delay", "Минимальная задержка",
            "Minimum ticks between offhand swaps.", "Минимум тиков между сменами второй руки.", 2, 1, 10, " ticks"));
    private final NumberSetting maxDelay = add(NumberSetting.ofInt(
            "max_delay", "Maximum Delay", "Максимальная задержка",
            "Maximum ticks between offhand swaps.", "Максимум тиков между сменами второй руки.", 4, 1, 20, " ticks"));
    private final BooleanSetting pauseMoving = add(new BooleanSetting(
            "pause_moving", "Pause While Moving", "Пауза при движении",
            "Wait until the player stops moving before swapping.", "Ждать остановки игрока перед сменой предмета.", false));

    private int actionDelay;
    private int explosionScanCooldown;
    private boolean explosionNearbyCached;
    private long randomState = 0x9E3779B97F4A7C15L;
    private int sourceHotbarSlot = -1;
    private ItemStack previousOffhand = ItemStack.EMPTY;

    public AutoTotemModule() {
        super("auto_totem", "Auto Totem", "Авто-тотем",
                "Moves a totem to the offhand at low health, during a fall or near explosions.",
                "Перекладывает тотем в offhand при низком здоровье, падении или рядом со взрывом.",
                ModuleCategory.PLAYER, false);
    }

    @Override
    public void onDisable() {
        resetState();
    }

    @Override
    public void onWorldChange() {
        resetState();
    }

    private void resetState() {
        actionDelay = 0;
        explosionScanCooldown = 0;
        explosionNearbyCached = false;
        sourceHotbarSlot = -1;
        previousOffhand = ItemStack.EMPTY;
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client.player == null || client.interactionManager == null || client.world == null) return;
        if (client.currentScreen != null || !(client.player.currentScreenHandler instanceof PlayerScreenHandler handler)) return;
        PlayerEntity player = client.player;

        if (!isDangerNearby(client, player)) {
            restorePrevious(client, player, handler);
            return;
        }
        if (actionDelay > 0) {
            actionDelay--;
            return;
        }
        if (pauseMoving.get() && player.isUsingItem() == false
                && player.getVelocity().horizontalLengthSquared() > 0.0025D) return;

        ItemStack offhand = player.getOffHandStack();
        if (offhand.isOf(Items.TOTEM_OF_UNDYING)) return;
        if (keepOffhand.get() && !offhand.isEmpty()) return;

        int hotbarSlot = findHotbarTotem(player);
        if (hotbarSlot < 0) return;
        if (!InventoryActionGuard.tryAcquire(client, !pauseMoving.get())) return;
        sourceHotbarSlot = hotbarSlot;
        previousOffhand = offhand.copy();
        client.interactionManager.clickSlot(handler.syncId, OFFHAND_CONTAINER_SLOT,
                hotbarSlot, SlotActionType.SWAP, player);
        actionDelay = nextDelay();
    }

    private boolean isDangerNearby(MinecraftClient client, PlayerEntity player) {
        if (player.getHealth() <= threshold.get() || player.fallDistance >= fallDistance.get()) return true;
        if (explosionScanCooldown > 0) {
            explosionScanCooldown--;
            return explosionNearbyCached;
        }
        explosionNearbyCached = isExplosionNearby(client, player);
        explosionScanCooldown = 3;
        return explosionNearbyCached;
    }

    private boolean isExplosionNearby(MinecraftClient client, PlayerEntity player) {
        double radius = explosionRange.get();
        var dangerBox = player.getBoundingBox().expand(radius);
        if (!client.world.getEntitiesByClass(EndCrystalEntity.class, dangerBox, entity -> true).isEmpty()) return true;
        if (!client.world.getEntitiesByClass(TntMinecartEntity.class, dangerBox, entity -> entity.isAlive()).isEmpty()) return true;

        BlockPos origin = player.getBlockPos();
        int blocks = (int) Math.ceil(radius);
        double radiusSquared = radius * radius;
        for (int x = -blocks; x <= blocks; x++) {
            for (int y = -blocks; y <= blocks; y++) {
                for (int z = -blocks; z <= blocks; z++) {
                    if (x * x + y * y + z * z > radiusSquared) continue;
                    BlockPos pos = origin.add(x, y, z);
                    var state = client.world.getBlockState(pos);
                    if (state.isOf(Blocks.RESPAWN_ANCHOR)
                            && state.get(RespawnAnchorBlock.CHARGES) > 0) return true;
                }
            }
        }
        return false;
    }

    private int findHotbarTotem(PlayerEntity player) {
        for (int i = 0; i < 9; i++) {
            if (player.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) return i;
        }
        return -1;
    }

    private int nextDelay() {
        int min = minDelay.getInt();
        int max = Math.max(min, maxDelay.getInt());
        randomState ^= randomState << 13;
        randomState ^= randomState >>> 7;
        randomState ^= randomState << 17;
        return min + (int) Long.remainderUnsigned(randomState, max - min + 1);
    }

    private void restorePrevious(MinecraftClient client, PlayerEntity player, PlayerScreenHandler handler) {
        if (sourceHotbarSlot < 0) return;
        if (returnPrevious.get()) {
            ItemStack offhand = player.getOffHandStack();
            ItemStack source = player.getInventory().getStack(sourceHotbarSlot);
            boolean offhandAvailable = offhand.isEmpty() || offhand.isOf(Items.TOTEM_OF_UNDYING);
            boolean sourceMatches = previousOffhand.isEmpty()
                    ? source.isEmpty() : source.getItem() == previousOffhand.getItem();
            if (offhandAvailable && sourceMatches && !offhand.equals(source)) {
                if (!InventoryActionGuard.tryAcquire(client)) return;
                client.interactionManager.clickSlot(handler.syncId, OFFHAND_CONTAINER_SLOT,
                        sourceHotbarSlot, SlotActionType.SWAP, player);
                actionDelay = nextDelay();
            }
        }
        sourceHotbarSlot = -1;
        previousOffhand = ItemStack.EMPTY;
    }
}
