package com.necrozd.client.util;

import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;

import java.util.ArrayDeque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * In-client toast overlay. Nothing is written to the server chat.
 *
 * <p>Each {@link #show(String, String, Kind)} call returns a {@link Notification}
 * handle that can be used to update text/progress or dismiss the toast early.
 * Toasts with the same title are grouped: showing a new toast with an existing
 * title updates the existing entry instead of spamming a new one.
 */
public final class Notifications {

    public enum Kind { INFO, OK, WARN, ERROR }

    /** Position of the toast stack on screen. */
    public enum Position { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

    private static final int MAX_ENTRIES = 8;
    private static final long SLIDE_MS = 170L;
    private static final long HOLD_MS = 3000L;
    private static final long FADE_MS = 260L;

    private static final ArrayDeque<NotificationEntry> ENTRIES = new ArrayDeque<>();
    private static final Map<String, NotificationEntry> BY_TITLE = new LinkedHashMap<>();

    private static volatile Position position = Position.BOTTOM_RIGHT;

    private Notifications() {}

    /**
     * Show (or update) a toast. If a toast with the same title already exists,
     * its message/kind/progress are refreshed and its lifetime is reset.
     *
     * @param handle if non-null, its previous notification is dismissed first
     */
    public static Notification show(Notification handle, String title, String message, Kind kind) {
        title = title == null || title.isBlank() ? "NECROZDLC" : title;
        if (handle != null) {
            dismiss(handle);
        }
        if (com.necrozd.client.modules.misc.PanicModule.isPanicking()) {
            if (handle != null) dismiss(handle);
            return null;
        }
        synchronized (ENTRIES) {
            if (com.necrozd.client.modules.misc.PanicModule.isPanicking()) {
                if (handle != null) dismiss(handle);
                return null;
            }
            NotificationEntry existing = BY_TITLE.get(title);
            long now = Util.getMeasuringTimeMs();
            if (existing != null) {
                existing.update(message == null ? "" : message, kind == null ? Kind.INFO : kind, now);
                return existing.handle;
            }
            while (ENTRIES.size() >= MAX_ENTRIES) {
                NotificationEntry oldest = ENTRIES.removeFirst();
                BY_TITLE.remove(oldest.title);
                oldest.dismissed = true;
            }
            NotificationEntry entry = new NotificationEntry(title, message == null ? "" : message,
                    kind == null ? Kind.INFO : kind, now);
            ENTRIES.addLast(entry);
            BY_TITLE.put(title, entry);
            return entry.handle;
        }
    }

    public static Notification show(String title, String message, Kind kind) {
        return show(null, title, message, kind);
    }

    public static Notification ok(String message) {
        return show("NECROZDLC", message, Kind.OK);
    }

    public static Notification info(String message) {
        return show("NECROZDLC", message, Kind.INFO);
    }

    public static Notification warn(String message) {
        return show("NECROZDLC", message, Kind.WARN);
    }

    public static Notification error(String message) {
        return show("NECROZDLC", message, Kind.ERROR);
    }

    /** Dismiss a specific notification by its handle. */
    public static void dismiss(Notification handle) {
        if (handle == null) return;
        synchronized (ENTRIES) {
            NotificationEntry entry = handle.entry;
            if (entry != null && ENTRIES.remove(entry)) {
                BY_TITLE.remove(entry.title);
                entry.dismissed = true;
            }
        }
    }

    /** Dismiss all notifications. */
    public static void dismissAll() {
        synchronized (ENTRIES) {
            for (NotificationEntry entry : ENTRIES) entry.dismissed = true;
            ENTRIES.clear();
            BY_TITLE.clear();
        }
    }

    /** Set the screen corner where toasts appear. */
    public static void setPosition(Position position) {
        Notifications.position = position == null ? Position.BOTTOM_RIGHT : position;
    }

    public static Position getPosition() {
        return position;
    }

    /**
     * Call every frame from {@link Screen#render(DrawContext, int, int, float)}.
     * Removes expired entries and renders the stack.
     */
    public static void render(DrawContext context, int screenWidth, int screenHeight) {
        long now = Util.getMeasuringTimeMs();
        Theme theme = ThemeManager.current();

        synchronized (ENTRIES) {
            Iterator<NotificationEntry> iterator = ENTRIES.iterator();
            while (iterator.hasNext()) {
                NotificationEntry entry = iterator.next();
                if (entry.dismissed || now - entry.born > HOLD_MS + FADE_MS) {
                    iterator.remove();
                    BY_TITLE.remove(entry.title);
                    entry.dismissed = true;
                }
            }

            int y = position == Position.TOP_LEFT || position == Position.TOP_RIGHT ? 8 : screenHeight - 8;
            int stepY = (position == Position.TOP_LEFT || position == Position.TOP_RIGHT) ? 1 : -1;

            for (NotificationEntry entry : ENTRIES) {
                if (entry.width == 0) {
                    int content = Math.max(HudDraw.textWidth(entry.title), HudDraw.textWidth(entry.message));
                    entry.width = Math.max(96, Math.min(260, content + 14));
                }
                int height = entry.message.isEmpty() ? 14 : 23;

                // Progress bar takes extra space when progress is set.
                if (entry.progress >= 0.0f) height += 6;

                y += stepY * (height + 3);

                long age = now - entry.born;
                float alpha = 1.0F;
                if (age > HOLD_MS) alpha = Math.max(0.0F, 1.0F - (age - HOLD_MS) / (float) FADE_MS);

                float slide = age < SLIDE_MS ? 1.0F - age / (float) SLIDE_MS : 0.0F;
                int slideOffset = Math.round(slide * (entry.width + 8));

                int x;
                switch (position) {
                    case TOP_LEFT -> x = 6 - slideOffset;
                    case BOTTOM_LEFT -> x = 6 - slideOffset;
                    case TOP_RIGHT -> x = screenWidth - entry.width - 6 + slideOffset;
                    case BOTTOM_RIGHT -> x = screenWidth - entry.width - 6 + slideOffset;
                    default -> x = screenWidth - entry.width - 6 + slideOffset;
                }

                int opacity = Math.max(0, Math.min(100, Math.round(alpha * 96)));
                if (opacity <= 2) continue;

                HudDraw.panel(context, x, y, entry.width, height, opacity);
                int color = accent(entry.kind, theme);
                context.fill(x + 1, y + 2, x + 3, y + height - 2, HudDraw.alpha(color, Math.round(alpha * 255)));

                HudDraw.text(context, entry.title, x + 7, y + 3, HudDraw.alpha(color, Math.round(alpha * 255)), false);
                int textY = y + 13;
                if (!entry.message.isEmpty()) {
                    HudDraw.text(context, entry.message, x + 7, textY, HudDraw.alpha(theme.text, Math.round(alpha * 255)), false);
                    textY += 10;
                }

                // Progress bar.
                if (entry.progress >= 0.0f) {
                    int barX = x + 6;
                    int barW = entry.width - 12;
                    int barH = 4;
                    RenderUtil.roundedRect(context, barX, textY, barW, barH, 1, RenderUtil.withAlpha(0x000000, Math.round(alpha * 120)));
                    int filled = Math.round(barW * entry.progress);
                    if (filled > 0) {
                        RenderUtil.roundedRect(context, barX, textY, filled, barH, 1, HudDraw.alpha(color, Math.round(alpha * 255)));
                    }
                }
            }
        }
    }

    /** Called when the user clicks on the screen; returns true if a toast was clicked and dismissed. */
    public static boolean mouseClicked(double mouseX, double mouseY, int screenWidth, int screenHeight) {
        synchronized (ENTRIES) {
            // Iterate in reverse so topmost (last added) wins.
            Object[] entries = ENTRIES.toArray();
            for (int i = entries.length - 1; i >= 0; i--) {
                NotificationEntry entry = (NotificationEntry) entries[i];
                int height = entry.message.isEmpty() ? 14 : 23;
                if (entry.progress >= 0.0f) height += 6;
                // Recompute Y the same way as render: walk from the edge.
                // To keep it simple, just check bounds using cached last-known render rect if we stored it.
                // For now, approximate by re-walking: find this entry's index.
                int index = 0;
                int y = position == Position.TOP_LEFT || position == Position.TOP_RIGHT ? 8 : screenHeight - 8;
                int stepY = (position == Position.TOP_LEFT || position == Position.TOP_RIGHT) ? 1 : -1;
                boolean found = false;
                for (int j = 0; j < ENTRIES.size(); j++) {
                    NotificationEntry e = (NotificationEntry) entries[j];
                    int eh = e.message.isEmpty() ? 14 : 23;
                    if (e.progress >= 0.0f) eh += 6;
                    if (e == entry) {
                        found = true;
                        break;
                    }
                    y += stepY * (eh + 3);
                    index++;
                }
                if (!found) continue;

                int content = Math.max(HudDraw.textWidth(entry.title), HudDraw.textWidth(entry.message));
                int w = Math.max(96, Math.min(260, content + 14));
                int x;
                switch (position) {
                    case TOP_LEFT, BOTTOM_LEFT -> x = 6;
                    case TOP_RIGHT, BOTTOM_RIGHT -> x = screenWidth - w - 6;
                    default -> x = screenWidth - w - 6;
                }

                double mx = mouseX;
                double my = mouseY;
                if (mx >= x && mx < x + w && my >= y && my < y + height) {
                    dismiss(entry.handle);
                    return true;
                }
            }
        }
        return false;
    }

    private static int accent(Kind kind, Theme theme) {
        return switch (kind) {
            case OK -> 0xFF4ADE80;
            case WARN -> 0xFFFACC15;
            case ERROR -> 0xFFF87171;
            case INFO -> theme.accentFrom;
        };
    }

    /* ------------------------------------------------------------------ */
    /*  Internal entry                                                    */
    /* ------------------------------------------------------------------ */

    private static final class NotificationEntry {
        final String title;
        String message;
        Kind kind;
        long born;
        boolean dismissed;
        int width;
        float progress = -1.0f; // -1 = no progress bar
        final Notification handle;

        NotificationEntry(String title, String message, Kind kind, long born) {
            this.title = title;
            this.message = message;
            this.kind = kind;
            this.born = born;
            this.handle = new Notification(this);
        }

        void update(String message, Kind kind, long born) {
            this.message = message;
            this.kind = kind;
            this.born = born;
            this.width = 0; // force recalc
            this.progress = -1.0f;
        }

        void setProgress(float progress) {
            this.progress = Math.max(0.0f, Math.min(1.0f, progress));
        }
    }

    /* ------------------------------------------------------------------ */
    /*  Public handle                                                     */
    /* ------------------------------------------------------------------ */

    /**
     * Opaque handle to a displayed notification. Use {@link #setMessage(String)},
     * {@link #setProgress(float)} and {@link #dismiss()} to manage it.
     * Instances are only valid while the underlying toast is on screen.
     */
    public static final class Notification {
        private final NotificationEntry entry;

        private Notification(NotificationEntry entry) {
            this.entry = entry;
        }

        public void setMessage(String message) {
            synchronized (ENTRIES) {
                if (entry == null || entry.dismissed || !ENTRIES.contains(entry)) return;
                entry.message = message == null ? "" : message;
                entry.width = 0;
            }
        }

        public void setKind(Kind kind) {
            synchronized (ENTRIES) {
                if (entry == null || entry.dismissed || !ENTRIES.contains(entry)) return;
                entry.kind = kind == null ? Kind.INFO : kind;
            }
        }

        /**
         * Set progress (0.0–1.0). Pass a negative value to hide the progress bar.
         */
        public void setProgress(float progress) {
            synchronized (ENTRIES) {
                if (entry == null || entry.dismissed || !ENTRIES.contains(entry)) return;
                if (progress < 0.0f) entry.progress = -1.0f;
                else entry.setProgress(progress);
            }
        }

        public void dismiss() {
            Notifications.dismiss(this);
        }

        public boolean isDismissed() {
            synchronized (ENTRIES) {
                return entry == null || entry.dismissed || !ENTRIES.contains(entry);
            }
        }
    }
}
