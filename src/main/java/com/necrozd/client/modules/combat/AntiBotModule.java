package com.necrozd.client.modules.combat;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Filters player-shaped NPCs using conservative, client-observable signals. */
public final class AntiBotModule extends Module {
    private static final UUID ZERO_UUID = new UUID(0L, 0L);
    private static volatile boolean active;
    private static volatile boolean checkTab = true;
    private static volatile boolean checkPing = true;
    private static volatile boolean checkInvisible;
    private static volatile boolean checkEquipment;
    private static volatile boolean checkSpeed = true;
    private static volatile int suspiciousPing;
    private static volatile double maxSpeedPerTick = 3.0D;
    private static final Map<UUID, Position> PREVIOUS_POSITIONS = new HashMap<>(64);
    private static final Set<UUID> SUSPICIOUS_SPEED = new HashSet<>(32);

    /** Mutable sample reused per UUID; avoids per-tick position record allocation. */
    private static final class Position {
        double x, y, z;
        int lastSeenAge;
        Position(double x, double y, double z, int age) { set(x, y, z, age); }
        void set(double x, double y, double z, int age) {
            this.x = x; this.y = y; this.z = z; this.lastSeenAge = age;
        }
        boolean exceeds(double nx, double ny, double nz, double limitSquared) {
            double dx = nx - x, dy = ny - y, dz = nz - z;
            return dx * dx + dy * dy + dz * dz > limitSquared;
        }
    }

    private final BooleanSetting tabCheck = add(new BooleanSetting(
            "tab_check", "Tab List Check", "Проверка таба",
            "Treat players absent from the tab list as NPCs.", "Считать NPC игроков, отсутствующих в таб-листе.", true));
    private final BooleanSetting pingCheck = add(new BooleanSetting(
            "ping_check", "Ping Check", "Проверка пинга",
            "Treat players with suspiciously low ping as NPCs.", "Фильтровать игроков с подозрительно низким пингом.", true));
    private final NumberSetting pingLimit = add(NumberSetting.ofInt(
            "ping_limit", "Suspicious Ping", "Подозрительный пинг",
            "Ping at or below this value is considered suspicious.",
            "Пинг не выше этого значения считается подозрительным.", 0, 0, 100, " ms"));
    private final BooleanSetting invisibleCheck = add(new BooleanSetting(
            "invisible_check", "Invisible Check", "Проверка невидимости",
            "Optionally exclude invisible player-shaped entities.", "При необходимости исключать невидимые сущности игроков.", false));
    private final BooleanSetting equipmentCheck = add(new BooleanSetting(
            "equipment_check", "Equipment Check", "Проверка экипировки",
            "Optionally flag empty-handed, unarmored player-shaped entities.",
            "При необходимости фильтровать сущности без брони и предметов.", false));
    private final BooleanSetting speedCheck = add(new BooleanSetting(
            "speed_check", "Speed Check", "Проверка скорости",
            "Treat implausibly fast player movement as NPC behavior.", "Считать неправдоподобно быстрое движение признаком NPC.", true));
    private final NumberSetting speedLimit = add(NumberSetting.ofDouble(
            "speed_limit", "Maximum Speed", "Максимальная скорость",
            "Maximum displacement per tick before a player is flagged.",
            "Максимальное перемещение за тик до фильтрации игрока.", 3.0, 0.5, 20.0, 0.5, " b/t"));

    public AntiBotModule() {
        super("anti_bot", "AntiBot", "Антибот",
                "Filters fake player NPCs using tab, ping, visibility and movement checks.",
                "Фильтрует фейковых NPC по табу, пингу, видимости и скорости.",
                ModuleCategory.COMBAT, false);
    }

    @Override public void onEnable() { active = true; syncSettings(); }
    @Override public void onDisable() { active = false; clearSamples(); }
    @Override public void onWorldChange() { clearSamples(); }

    @Override
    public void onTick(MinecraftClient client) {
        syncSettings();
        if (client == null || client.player == null || client.world == null) {
            clearSamples();
            return;
        }

        int age = client.player.age;
        double limitSquared = maxSpeedPerTick * maxSpeedPerTick;
        for (PlayerEntity player : client.world.getPlayers()) {
            UUID uuid = player.getUuid();
            double x = player.getX(), y = player.getY(), z = player.getZ();
            Position previous = PREVIOUS_POSITIONS.get(uuid);
            if (previous == null) {
                PREVIOUS_POSITIONS.put(uuid, new Position(x, y, z, age));
                SUSPICIOUS_SPEED.remove(uuid);
                continue;
            }
            boolean suspicious = previous.exceeds(x, y, z, limitSquared);
            previous.set(x, y, z, age);
            if (suspicious) SUSPICIOUS_SPEED.add(uuid);
            else SUSPICIOUS_SPEED.remove(uuid);
        }

        // Expire departed entities so reconnects and dimension changes cannot retain stale UUID samples.
        Iterator<Map.Entry<UUID, Position>> samples = PREVIOUS_POSITIONS.entrySet().iterator();
        while (samples.hasNext()) {
            Map.Entry<UUID, Position> sample = samples.next();
            if (age - sample.getValue().lastSeenAge > 40) {
                SUSPICIOUS_SPEED.remove(sample.getKey());
                samples.remove();
            }
        }
        // Keep memory bounded even on servers with unusually large player lists.
        if (PREVIOUS_POSITIONS.size() > 2048) clearSamples();
    }

    private static void clearSamples() {
        PREVIOUS_POSITIONS.clear();
        SUSPICIOUS_SPEED.clear();
    }

    private void syncSettings() {
        checkTab = tabCheck.get();
        checkPing = pingCheck.get();
        suspiciousPing = pingLimit.getInt();
        checkInvisible = invisibleCheck.get();
        checkEquipment = equipmentCheck.get();
        checkSpeed = speedCheck.get();
        maxSpeedPerTick = speedLimit.get();
    }

    public static boolean isBot(Entity entity) {
        if (!active || !(entity instanceof PlayerEntity player)) return false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null || player == client.player) return false;

        UUID uuid = player.getUuid();
        if (uuid == null || ZERO_UUID.equals(uuid)) return true;

        PlayerListEntry entry = null;
        if (checkTab || checkPing) {
            var handler = client.getNetworkHandler();
            entry = handler == null ? null : handler.getPlayerListEntry(uuid);
        }
        // Offline-mode UUIDs are name-based (version 3); their tab entries may be
        // absent or delayed even for legitimate players. Do not classify them by tab absence alone.
        if (checkTab && entry == null && uuid.version() != 3) return true;
        if (entry != null && entry.getProfile().getId() != null
                && !uuid.equals(entry.getProfile().getId())) return true;
        if (checkPing && entry != null
                && (entry.getLatency() < 0 || (suspiciousPing > 0 && entry.getLatency() <= suspiciousPing))) return true;
        if (checkInvisible && player.isInvisible()) return true;
        if (checkEquipment && player.getArmor() == 0
                && player.getMainHandStack().isEmpty() && player.getOffHandStack().isEmpty()) return true;
        return checkSpeed && SUSPICIOUS_SPEED.contains(uuid);
    }
}
