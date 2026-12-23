package com.necrozd.client.modules.combat;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.modules.misc.PanicModule;
import com.necrozd.client.util.InventoryActionGuard;
import com.necrozd.client.util.RotationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

/** Tick-driven Wind Charge -> Mace fall combo. */
public final class WindMaceComboModule extends Module {
    private final KeySetting moduleBind = add(new KeySetting(
            "bind", "Module Bind", "Бинд модуля",
            "Toggle WindMaceCombo.", "Включить или выключить комбо.", -1));
    private final ModeSetting triggerMode = add(new ModeSetting(
            "trigger_mode", "Trigger Mode", "Режим запуска",
            "Start from a keybind or automatically in combat.", "Запуск клавишей или автоматически в бою.",
            0, "Keybind", "AutoInCombat"));
    private final KeySetting triggerKey = add(new KeySetting(
            "trigger_key", "Combo Key", "Клавиша комбо",
            "Keyboard or mouse button that starts the combo.", "Клавиша или кнопка мыши для запуска комбо.", -1));
    private final NumberSetting minFall = add(NumberSetting.ofDouble(
            "min_fall_distance", "Min Fall Distance", "Мин. высота падения",
            "Minimum fall distance before the mace hit.", "Минимальная дистанция падения для удара булавой.",
            2.0, 0.5, 8.0, 0.25, "m"));
    private final NumberSetting silentPitch = add(NumberSetting.ofDouble(
            "silent_pitch", "Silent Pitch Down", "Тихий наклон вниз",
            "Server-facing pitch used for the wind charge.", "Серверный наклон для заряда ветра.",
            89.0, 88.0, 90.0, 0.5, "°"));
    private final BooleanSetting autoAttack = add(new BooleanSetting(
            "auto_attack_on_fall", "Auto Attack on Fall", "Авто-удар при падении",
            "Attack the nearby target when the fall threshold is reached.",
            "Атаковать ближайшую цель при достижении высоты падения.", true));
    private final BooleanSetting returnWeapon = add(new BooleanSetting(
            "return_main_weapon", "Return Main Weapon", "Вернуть основное оружие",
            "Restore the previously selected hotbar slot.", "Вернуть исходный слот хотбара.", true));

    private int stage;
    private int windSlot = -1;
    private int maceSlot = -1;
    private int restoreSlot = -1;
    private int stageAge;
    private boolean keyWasDown;
    private PlayerEntity target;
    private ClientPlayerEntity slotOwner;

    public WindMaceComboModule() {
        super("wind_mace_combo", "WindMaceCombo", "Комбо Заряд ветра + Булава",
                "Chains a wind charge launch into a mace fall attack.",
                "Связывает подброс зарядом ветра с ударом булавой.", ModuleCategory.COMBAT, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null || client.interactionManager == null
                || client.currentScreen != null || PanicModule.isPanicking() || !client.player.isAlive()) {
            reset(client);
            return;
        }
        if (stage == 0) {
            boolean down = isPressed(client, triggerKey.getKeyCode());
            boolean requested = triggerMode.is("Keybind") ? down && !keyWasDown
                    : findTarget(client) != null && client.player.isOnGround();
            keyWasDown = down;
            if (!isEnabled() || !requested) return;
            target = findTarget(client);
            if (target == null || target.distanceTo(client.player) > 6.0F) return;
            windSlot = findSlot(client, Items.WIND_CHARGE);
            maceSlot = findSlot(client, Items.MACE);
            if (windSlot < 0 || maceSlot < 0 || !InventoryActionGuard.tryAcquire(client, true)) return;
            restoreSlot = client.player.getInventory().selectedSlot;
            slotOwner = client.player;
            select(client, windSlot);
            RotationManager.request(client.player.getYaw(), (float) silentPitch.get(),
                    180.0F, true, "Snap");
            stage = 1;
            stageAge = client.player.age;
            return;
        }
        if (stage == 1 && client.player.age > stageAge) {
            if (!InventoryActionGuard.tryAcquire(client, true)) return;
            client.player.jump();
            if (client.player.getInventory().selectedSlot == windSlot) {
                float cameraPitch = client.player.getPitch();
                client.player.setPitch((float) silentPitch.get());
                client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
                client.player.setPitch(cameraPitch);
                client.player.swingHand(Hand.MAIN_HAND);
            }
            select(client, maceSlot);
            stage = 2;
            stageAge = client.player.age;
            return;
        }
        if (stage == 2) {
            if (client.player.isOnGround() && client.player.age - stageAge > 2) {
                reset(client);
                return;
            }
            if (client.player.fallDistance >= minFall.get() && client.player.getVelocity().y < 0.0D) {
                if (autoAttack.get() && target != null && target.isAlive()
                        && target.squaredDistanceTo(client.player) <= 25.0D
                        && InventoryActionGuard.tryAcquire(client)) {
                    if (client.player.getInventory().selectedSlot != maceSlot) select(client, maceSlot);
                    client.interactionManager.attackEntity(client.player, target);
                    client.player.swingHand(Hand.MAIN_HAND);
                }
                finish(client);
            }
        }
    }

    private PlayerEntity findTarget(MinecraftClient client) {
        PlayerEntity best = null;
        double bestDistance = 36.0D;
        for (PlayerEntity candidate : client.world.getPlayers()) {
            if (candidate == client.player || !candidate.isAlive() || candidate.isSpectator()
                    || candidate.isCreative() || NoFriendDamageModule.isProtected(candidate)) continue;
            double distance = candidate.squaredDistanceTo(client.player);
            if (distance < bestDistance) { bestDistance = distance; best = candidate; }
        }
        return best;
    }

    private static int findSlot(MinecraftClient client, net.minecraft.item.Item item) {
        for (int i = 0; i < 9; i++) if (client.player.getInventory().getStack(i).isOf(item)) return i;
        return -1;
    }

    private static void select(MinecraftClient client, int slot) {
        if (slot < 0 || slot > 8 || client.player.getInventory().selectedSlot == slot) return;
        client.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(slot));
        client.player.getInventory().selectedSlot = slot;
    }

    private static boolean isPressed(MinecraftClient client, int key) {
        if (client.getWindow() == null || key == -1) return false;
        int button = KeySetting.mouseButtonForKey(key);
        return button >= 0
                ? GLFW.glfwGetMouseButton(client.getWindow().getHandle(), button) == GLFW.GLFW_PRESS
                : GLFW.glfwGetKey(client.getWindow().getHandle(), key) == GLFW.GLFW_PRESS;
    }

    private void finish(MinecraftClient client) {
        restoreOwnedSlot(client);
        RotationManager.clearTarget();
        stage = 0;
        windSlot = maceSlot = restoreSlot = -1;
        target = null;
        slotOwner = null;
    }

    private void reset(MinecraftClient client) {
        if (!PanicModule.isPanicking()) restoreOwnedSlot(client);
        RotationManager.clearTarget();
        stage = 0;
        windSlot = maceSlot = restoreSlot = -1;
        stageAge = 0;
        target = null;
        slotOwner = null;
        keyWasDown = false;
    }

    private void restoreOwnedSlot(MinecraftClient client) {
        ClientPlayerEntity owner = slotOwner;
        if (!returnWeapon.get() || restoreSlot < 0 || owner == null) return;
        if (client != null && client.player == owner && client.getNetworkHandler() != null) {
            select(client, restoreSlot);
        } else {
            owner.getInventory().selectedSlot = restoreSlot;
        }
    }

    @Override public void onDisable() { reset(MinecraftClient.getInstance()); }
    @Override public void onWorldChange() { reset(MinecraftClient.getInstance()); }
    @Override public void onShutdown() { reset(MinecraftClient.getInstance()); }
}
