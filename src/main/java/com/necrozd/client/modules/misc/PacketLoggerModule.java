package com.necrozd.client.modules.misc;

import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.util.SafeFiles;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Bounded RAM packet trace. Persistence happens only during normal client shutdown. */
public final class PacketLoggerModule extends Module {
    private static final int CAPACITY = 2048;
    private static final String[] LINES = new String[CAPACITY];
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static volatile boolean active;
    private static volatile String filter = "All";
    private static int next;
    private static int size;

    private final ModeSetting mode = add(new ModeSetting(
            "filter", "Filter", "Фильтр",
            "Which packets to log.", "Какие пакеты писать.",
            0, "All", "Move", "Combat", "Use"));

    public PacketLoggerModule() {
        super("packet_logger", "Packet Logger", "Логгер пакетов",
                "Keeps a bounded outgoing packet trace in RAM and writes it on client shutdown.",
                "Хранит ограниченный журнал исходящих пакетов в RAM и сохраняет его при закрытии клиента.",
                ModuleCategory.MISC, false);
    }

    @Override
    public void onEnable() {
        filter = mode.get();
        active = true;
    }

    @Override
    public void onDisable() {
        active = false;
    }

    @Override
    public void onShutdown() {
        active = false;
        flushOnShutdown();
    }

    public static synchronized void log(Packet<?> packet) {
        if (!active || packet == null) return;
        String kind = classify(packet);
        if (kind == null || (!"All".equals(filter) && !filter.equalsIgnoreCase(kind))) return;

        String line = LocalDateTime.now().format(TS) + " [" + kind + "] "
                + packet.getClass().getSimpleName() + " " + safeToString(packet);
        LINES[next] = line;
        next = (next + 1) % CAPACITY;
        if (size < CAPACITY) size++;
    }

    private static synchronized void flushOnShutdown() {
        if (size == 0 || SafeFiles.isMemoryOnly()) return;
        StringBuilder output = new StringBuilder(size * 96);
        output.append("=== NECROZD PACKET TRACE ===\n");
        int start = size == CAPACITY ? next : 0;
        for (int i = 0; i < size; i++) {
            String line = LINES[(start + i) % CAPACITY];
            if (line != null) output.append(line).append('\n');
        }
        Path file = FabricLoader.getInstance().getGameDir().resolve("necrozd").resolve("packets.log");
        try {
            SafeFiles.atomicWrite(file, output.toString());
        } catch (IOException ignored) {
            // Diagnostics must never interrupt client shutdown.
        }
    }

    private static String classify(Packet<?> packet) {
        if (packet instanceof PlayerMoveC2SPacket) return "Move";
        if (packet instanceof PlayerInteractEntityC2SPacket || packet instanceof PlayerActionC2SPacket) return "Combat";
        if (packet instanceof ClientCommandC2SPacket) return "Use";
        return null;
    }

    private static String safeToString(Packet<?> packet) {
        try {
            String value = packet.toString();
            return value.length() > 240 ? value.substring(0, 240) + "..." : value;
        } catch (RuntimeException ignored) {
            return "<?>";
        }
    }
}
