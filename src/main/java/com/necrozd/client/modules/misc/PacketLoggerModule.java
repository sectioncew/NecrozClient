package com.necrozd.client.modules.misc;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerInteractEntityC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Пишет исходящие C2S-пакеты в config/necrozd/packets.log.
 * Нужен для отладки обходов: сравнить, что уходит на сервер при Velocity/Speed/NeuroAura.
 */
public final class PacketLoggerModule extends Module {

    private static volatile boolean active;
    private static volatile String filter = "All";
    private static BufferedWriter writer;
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");

    private final ModeSetting mode = add(new ModeSetting(
            "filter", "Filter", "Фильтр",
            "Which packets to log.", "Какие пакеты писать.",
            0, "All", "Move", "Combat", "Use"));

    public PacketLoggerModule() {
        super("packet_logger", "Packet Logger", "Логгер пакетов",
                "Logs outgoing C2S packets to config/necrozd/packets.log.",
                "Пишет исходящие C2S-пакеты в config/necrozd/packets.log.",
                ModuleCategory.MISC, false);
    }

    @Override
    public void onEnable() {
        filter = mode.get();
        openWriter();
        active = true;
    }

    @Override
    public void onDisable() {
        active = false;
        closeWriter();
    }

    @Override
    public void onShutdown() {
        active = false;
        closeWriter();
    }

    private static void openWriter() {
        try {
            Path dir = FabricLoader.getInstance().getConfigDir().resolve("necrozd");
            Files.createDirectories(dir);
            Path file = dir.resolve("packets.log");
            writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            writer.write("=== session start " + LocalDateTime.now() + " ===\n");
            writer.flush();
        } catch (IOException e) {
            NecrozDLCClient.LOGGER.error("[necrozd] packet logger open failed", e);
            writer = null;
        }
    }

    private static void closeWriter() {
        if (writer != null) {
            try {
                writer.write("=== session end " + LocalDateTime.now() + " ===\n");
                writer.flush();
                writer.close();
            } catch (IOException ignored) {
            }
            writer = null;
        }
    }

    public static void log(Packet<?> packet) {
        if (!active || writer == null || packet == null) return;

        String kind = classify(packet);
        if (kind == null) return;
        if (!"All".equals(filter) && !filter.equalsIgnoreCase(kind)) return;

        try {
            writer.write(LocalDateTime.now().format(TS));
            writer.write(" [");
            writer.write(kind);
            writer.write("] ");
            writer.write(packet.getClass().getSimpleName());
            writer.write(" ");
            writer.write(safeToString(packet));
            writer.newLine();
            writer.flush();
        } catch (IOException ignored) {
        }
    }

    private static String classify(Packet<?> packet) {
        if (packet instanceof PlayerMoveC2SPacket) return "Move";
        if (packet instanceof PlayerInteractEntityC2SPacket
                || packet instanceof PlayerActionC2SPacket) return "Combat";
        if (packet instanceof ClientCommandC2SPacket) return "Use";
        return null;
    }

    private static String safeToString(Packet<?> packet) {
        try {
            String s = packet.toString();
            return s.length() > 240 ? s.substring(0, 240) + "..." : s;
        } catch (Exception e) {
            return "<?>";
        }
    }
}