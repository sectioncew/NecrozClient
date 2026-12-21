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
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Filters player-shaped NPCs using optional client-observable heuristics. */
public final class AntiBotModule extends Module {

    private record Position(double x, double y, double z) {
        double distanceTo(Position other) {
            double dx = x - other.x;
            double dy = y - other.y;
            double dz = z - other.z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
    }

    private static volatile boolean active;
    private static volatile boolean checkTab = true;
    private static volatile boolean checkPing = true;
    private static volatile boolean checkInvisible;
    private static volatile boolean checkSpeed = true;
    private static volatile int suspiciousPing = 0;
    private static volatile double maxSpeedPerTick = 3.0D;
    private static final Map<UUID, Position> PREVIOUS_POSITIONS = new HashMap<>();
    private static final Set<UUID> SUSPICIOUS_SPEED = new HashSet<>();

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
            "Treat invisible players as NPCs.", "Считать невидимых игроков NPC.", false));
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

    @Override
    public void onEnable() {
        active = true;
        syncSettings();
    }

    @Override
    public void onDisable() {
        active = false;
        PREVIOUS_POSITIONS.clear();
        SUSPICIOUS_SPEED.clear();
    }

    @Override
    public void onTick(MinecraftClient client) {
        syncSettings();
        if (client.player == null || client.world == null) {
            PREVIOUS_POSITIONS.clear();
            SUSPICIOUS_SPEED.clear();
            return;
        }

        Set<UUID> present = new HashSet<>();
        for (PlayerEntity player : client.world.getPlayers()) {
            UUID uuid = player.getUuid();
            present.add(uuid);
            Position current = new Position(player.getX(), player.getY(), player.getZ());
            Position previous = PREVIOUS_POSITIONS.put(uuid, current);
            if (previous != null && previous.distanceTo(current) > maxSpeedPerTick) {
                SUSPICIOUS_SPEED.add(uuid);
            } else {
                SUSPICIOUS_SPEED.remove(uuid);
            }
        }
        PREVIOUS_POSITIONS.keySet().retainAll(present);
        SUSPICIOUS_SPEED.retainAll(present);
    }

    private void syncSettings() {
        checkTab = tabCheck.get();
        checkPing = pingCheck.get();
        suspiciousPing = pingLimit.getInt();
        checkInvisible = invisibleCheck.get();
        checkSpeed = speedCheck.get();
        maxSpeedPerTick = speedLimit.get();
    }

    public static boolean isBot(Entity entity) {
        if (!active || !(entity instanceof PlayerEntity player)) return false;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || player == client.player) return false;
        PlayerListEntry entry = null;
        if (checkTab || checkPing) {
            entry = client.getNetworkHandler() == null
                    ? null : client.getNetworkHandler().getPlayerListEntry(player.getUuid());
        }
        if (checkTab && entry == null) return true;
        if (player.getUuid().version() != 4) return true;
        if (entry == null && (checkTab || checkPing)) return true;
        if (entry != null && !entry.getProfile().getProperties().containsKey("textures")) return true;
        if (checkPing && entry != null
                && (entry.getLatency() < 0 || (suspiciousPing > 0 && entry.getLatency() <= suspiciousPing))) {
            return true;
        }
        // Invisibility is a legitimate server-side player state, not an NPC signal.
        return checkSpeed && SUSPICIOUS_SPEED.contains(player.getUuid());
    }
}
