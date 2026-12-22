package com.necrozd.client.util;

import com.necrozd.client.NecrozDLCClient;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;

/** Bounded reads, atomic replacement, quarantine of corrupt files. No network, no external code. */
public final class SafeFiles {

    private static volatile boolean memoryOnly;
    public static void setMemoryOnly(boolean value) { memoryOnly = value; }
    public static boolean isMemoryOnly() { return memoryOnly; }

    private SafeFiles() {
    }

    public static String readLimited(Path path, long maxBytes) throws IOException {
        if (memoryOnly) throw new IOException("disk reads disabled in MemoryOnly mode");
        long size = Files.size(path);
        if (size > maxBytes) {
            throw new IOException("config file too large: " + size + " bytes (limit " + maxBytes + ")");
        }
        return Files.readString(path, StandardCharsets.UTF_8);
    }

    public static void atomicWrite(Path target, String content) throws IOException {
        if (memoryOnly) throw new IOException("disk writes disabled in MemoryOnly mode");
        Path parent = target.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        // Unpredictable temp name in the same directory: no clobbering via a known path.
        Path temp = Files.createTempFile(parent, target.getFileName().toString(), ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(temp,
                    StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
                ByteBuffer buffer = ByteBuffer.wrap(content.getBytes(StandardCharsets.UTF_8));
                while (buffer.hasRemaining()) {
                    channel.write(buffer);
                }
                channel.force(true);
            }
            try {
                Files.move(temp, target,
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException | UnsupportedOperationException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /** Never silently overwrite a file we could not understand. */
    public static void quarantine(Path path) {
        if (memoryOnly) return;
        try {
            Path destination = path.resolveSibling(
                    path.getFileName() + ".corrupt-" + System.currentTimeMillis());
            Files.move(path, destination, StandardCopyOption.REPLACE_EXISTING);
            NecrozDLCClient.LOGGER.warn("[necrozd] unreadable config moved to {}", destination);
        } catch (IOException e) {
            NecrozDLCClient.LOGGER.error("[necrozd] could not quarantine {}", path, e);
        }
    }
}