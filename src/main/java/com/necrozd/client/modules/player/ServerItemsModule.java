package com.necrozd.client.modules.player;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.util.Notifications;
import com.necrozd.client.util.InventoryActionGuard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/**
 * Key-driven helper for named server items. It only uses matching hotbar stacks;
 * it never scans or moves inventory slots and never performs disk I/O in a tick.
 */
public final class ServerItemsModule extends Module {
    private static final int TRAPKA = 0, PLAST = 1, DISORIENT = 2, DUST = 3,
            FIRE = 4, AURA = 5, FREEZE = 6;
    private final KeySetting[] binds = new KeySetting[7];
    private final boolean[] wasPressed = new boolean[7];
    private final BooleanSetting smartPitch = add(new BooleanSetting(
            "smart_pitch", "Smart Pitch", "Умный наклон",
            "Adjust view pitch while using Plast.", "Менять наклон взгляда при использовании Пласта.", false));
    private final ModeSetting pitchMode = add(new ModeSetting(
            "pitch_mode", "Pitch Mode", "Режим наклона",
            "Aim down at the ground or straight ahead.", "Направление наклона: вниз или прямо.",
            0, "Ground", "Forward"));
    private final BooleanSetting autoDust = add(new BooleanSetting(
            "auto_dust", "Auto Dust", "Авто-пыль",
            "Use Explicit Dust when an invisible player is nearby.", "Использовать Явную пыль рядом с невидимым игроком.", false));
    private final NumberSetting dustRange = add(NumberSetting.ofDouble(
            "dust_range", "Dust Range", "Радиус пыли",
            "Maximum distance for invisible-player detection.", "Дистанция обнаружения невидимого игрока.",
            8.0, 3.0, 16.0, 1.0, "m"));
    private int lastDustAttemptAge = Integer.MIN_VALUE;
    private float restorePitch;
    private boolean pitchChanged;
    private int pendingSlot = -1;
    private int restoreSlot = -1;
    private int useAtAge = -1;

    public ServerItemsModule() {
        super("server_items", "Server Items", "Серверные предметы",
                "Use named FunTime, SpookyTime and HolyWorld items from the hotbar.",
                "Использование именных серверных предметов из хотбара.",
                ModuleCategory.PLAYER, false);
        add(new KeySetting("bind", "Module Bind", "Бинд модуля",
                "Toggle Server Items module.", "Переключить модуль серверных предметов.", -1));
        binds[TRAPKA] = add(new KeySetting("trapka", "Trapka", "Трапка", "Use Trapka.", "Использовать Трапку.", -3));
        binds[PLAST] = add(new KeySetting("plast", "Plast", "Пласт", "Use Plast.", "Использовать Пласт.", -4));
        binds[DISORIENT] = add(new KeySetting("disorient", "Disorientation", "Дезориентация", "Use Disorientation.", "Использовать Дезориентацию.", -1));
        binds[DUST] = add(new KeySetting("dust", "Explicit Dust", "Явная пыль", "Use Explicit Dust.", "Использовать Явную пыль.", -1));
        binds[FIRE] = add(new KeySetting("fireball", "Fireball", "Огненный шар", "Use Fireball.", "Использовать Огненный шар.", -1));
        binds[AURA] = add(new KeySetting("aura", "God Aura", "Божья аура", "Use God Aura.", "Использовать Божью ауру.", -1));
        binds[FREEZE] = add(new KeySetting("freeze", "Freeze", "Заморозка", "Use Freeze Snowball.", "Использовать снежок Заморозки.", -1));
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || client.interactionManager == null || client.getWindow() == null
                || client.currentScreen != null) {
            if (pendingSlot >= 0) clearPending(client);
            resetEdges();
            return;
        }

        if (pendingSlot >= 0) {
            if (client.player.age >= useAtAge) {
                if (!InventoryActionGuard.tryAcquire(client)) {
                    useAtAge = client.player.age + 1;
                    return;
                }
                if (client.player.getInventory().selectedSlot == pendingSlot) {
                    client.interactionManager.interactItem(client.player, Hand.MAIN_HAND);
                }
                if (pitchChanged) {
                    client.player.setPitch(restorePitch);
                    pitchChanged = false;
                }
                client.player.getInventory().selectedSlot = restoreSlot;
                pendingSlot = -1;
                restoreSlot = -1;
                useAtAge = -1;
            }
            return;
        }

        if (autoDust.get() && (lastDustAttemptAge == Integer.MIN_VALUE
                || client.player.age - lastDustAttemptAge >= 20)
                && hasInvisiblePlayerNearby(client)) {
            lastDustAttemptAge = client.player.age;
            queueUse(client, DUST);
            if (pendingSlot >= 0) return;
        }

        long window = client.getWindow().getHandle();
        for (int i = 0; i < binds.length; i++) {
            boolean pressed = isPressed(window, binds[i].getKeyCode());
            if (pressed && !wasPressed[i]) queueUse(client, i);
            wasPressed[i] = pressed;
            if (pendingSlot >= 0) return;
        }
    }

    private void queueUse(MinecraftClient client, int kind) {
        int slot = findItem(client, kind);
        if (slot < 0) {
            Notifications.show("Server Items", "Matching item not found in hotbar", Notifications.Kind.WARN);
            return;
        }
        if (!InventoryActionGuard.tryAcquire(client)) return;
        restoreSlot = client.player.getInventory().selectedSlot;
        if (kind == PLAST && smartPitch.get()) {
            restorePitch = client.player.getPitch();
            client.player.setPitch(pitchMode.is("Ground") ? 85.0F : 0.0F);
            pitchChanged = true;
        }
        pendingSlot = slot;
        client.player.getInventory().selectedSlot = slot;
        useAtAge = client.player.age + 1;
    }

    private boolean hasInvisiblePlayerNearby(MinecraftClient client) {
        double range = dustRange.get();
        double rangeSquared = range * range;
        var players = client.world.getPlayers();
        for (int i = 0; i < players.size(); i++) {
            PlayerEntity entity = players.get(i);
            if (entity != client.player && entity.isInvisible()
                    && client.player.squaredDistanceTo(entity) <= rangeSquared) return true;
        }
        return false;
    }

    private static int findItem(MinecraftClient client, int kind) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = client.player.getInventory().getStack(slot);
            if (matches(stack, kind)) return slot;
        }
        return -1;
    }

    private static boolean matches(ItemStack stack, int kind) {
        if (stack == null || stack.isEmpty()) return false;
        boolean base = switch (kind) {
            case TRAPKA -> stack.isOf(Items.NETHERITE_SCRAP);
            case PLAST -> stack.isOf(Items.DRIED_KELP);
            case DISORIENT -> stack.isOf(Items.ENDER_EYE);
            case DUST -> stack.isOf(Items.SUGAR);
            case FIRE -> stack.isOf(Items.FIRE_CHARGE);
            case AURA -> stack.isOf(Items.PHANTOM_MEMBRANE);
            case FREEZE -> stack.isOf(Items.SNOWBALL);
            default -> false;
        };
        if (!base) return false;
        String name = stack.getName().getString().toLowerCase(Locale.ROOT);
        return switch (kind) {
            case TRAPKA -> name.contains("трапка") || name.contains("trapka");
            case PLAST -> name.contains("пласт");
            case DISORIENT -> name.contains("дезориентация") || name.contains("disorientation");
            case DUST -> name.contains("явная пыль") || name.contains("explicit dust");
            case FIRE -> name.contains("смерч") || name.contains("огненный шар")
                    || name.contains("fireball");
            case AURA -> name.contains("божья аура") || name.contains("god aura");
            case FREEZE -> name.contains("заморозка") || name.contains("freeze");
            default -> false;
        };
    }

    private static boolean isPressed(long window, int key) {
        int button = KeySetting.mouseButtonForKey(key);
        return button >= 0 ? GLFW.glfwGetMouseButton(window, button) == GLFW.GLFW_PRESS
                : key >= GLFW.GLFW_KEY_SPACE && GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
    }

    private void resetEdges() {
        for (int i = 0; i < wasPressed.length; i++) wasPressed[i] = false;
    }

    private void clearPending(MinecraftClient client) {
        if (pendingSlot >= 0 && client != null && client.player != null) {
            client.player.getInventory().selectedSlot = restoreSlot;
        }
        if (pitchChanged && client != null && client.player != null) {
            client.player.setPitch(restorePitch);
        }
        pitchChanged = false;
        pendingSlot = -1;
        restoreSlot = -1;
        useAtAge = -1;
        resetEdges();
    }

    @Override public void onDisable() { clearPending(MinecraftClient.getInstance()); }
    @Override public void onWorldChange() { clearPending(MinecraftClient.getInstance()); }
    @Override public void onShutdown() { clearPending(MinecraftClient.getInstance()); }
}