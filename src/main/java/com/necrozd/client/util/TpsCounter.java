package com.necrozd.client.util;

import net.minecraft.network.packet.s2c.play.WorldTimeUpdateS2CPacket;
import java.util.ArrayDeque;
import java.util.Deque;

public final class TpsCounter {
    public static final TpsCounter INSTANCE = new TpsCounter();
    private static final int MAX_SAMPLES = 320;
    private static final long MAX_GAP_NANOS = 5_000_000_000L;
    private static final double EMA_ALPHA = 0.3D;

    private final Deque<Long> times = new ArrayDeque<>(MAX_SAMPLES);
    private long lastNanos = 0L;
    private volatile double instantTps = 20.0D;
    private volatile double avg1m = 20.0D;
    private volatile double avg5m = 20.0D;

    private TpsCounter() {}

    public void reset() {
        synchronized (times) {
            times.clear();
            lastNanos = 0L;
            instantTps = 20.0D;
            avg1m = 20.0D;
            avg5m = 20.0D;
        }
    }

    // ВОЗВРАЩЕН ПАРАМЕТР ДЛЯ СОВМЕСТИМОСТИ
    public void onTimeUpdate(WorldTimeUpdateS2CPacket packet) {
        long now = System.nanoTime();
        synchronized (times) {
            if (lastNanos != 0L && now - lastNanos > MAX_GAP_NANOS) times.clear();
            lastNanos = now;
            times.addLast(now);
            while (times.size() > MAX_SAMPLES) times.removeFirst();
            if (times.size() < 2) return;

            long latest = times.getLast();
            long limit1m = latest - 60_000_000_000L;
            int count1m = 0; long first1m = latest;
            for (Long t : times) {
                if (t >= limit1m) { if (count1m == 0) first1m = t; count1m++; }
            }
            if (count1m >= 2) {
                long span = latest - first1m;
                if (span > 0L) avg1m = Math.min(20.0D, Math.max(0.0D, (count1m - 1) * 20_000_000_000.0D / span));
            }

            long prev = 0L;
            var it = times.descendingIterator();
            it.next();
            if (it.hasNext()) prev = it.next();
            if (prev > 0L) {
                long gap = latest - prev;
                if (gap > 0L && gap < MAX_GAP_NANOS) {
                    double rawTps = Math.min(20.0D, 20_000_000_000.0D / gap);
                    instantTps = instantTps * (1.0D - EMA_ALPHA) + rawTps * EMA_ALPHA;
                }
            }
        }
    }

    public double tps() { return instantTps; }
    public double avg1m() { return avg1m; }
    public double avg5m() { return avg5m; }
    public boolean hasData() { synchronized (times) { return times.size() >= 2; } }

    public int getTpsColor() {
        double t = tps();
        if (t >= 18.0) return 0xFF4ADE80;
        if (t >= 14.0) return 0xFFFACC15;
        return 0xFFF87171;
    }
}