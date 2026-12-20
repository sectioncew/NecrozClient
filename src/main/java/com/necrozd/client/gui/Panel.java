package com.necrozd.client.gui;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.core.Setting;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

public class Panel {
    public static final int WIDTH = 120;
    public static final int HEADER = 24;
    public static final int ROW = 20;
    public static final int SETTING_ROW = 18;
    public static final int MAX_VISIBLE = 12;

    private final ModuleCategory category;
    private final List<Module> modules = new ArrayList<>();
    private final List<Module> filtered = new ArrayList<>();

    private float x, y;
    private float targetX, targetY;
    private float scroll = 0, targetScroll = 0;
    private float openProgress = 1f;
    private boolean collapsed = false;
    private Module expandedModule = null;

    private boolean dragging = false;
    private float dragOffsetX, dragOffsetY;

    public Panel(ModuleCategory category, float x, float y) {
        this.category = category;
        this.x = this.targetX = x;
        this.y = this.targetY = y;
        for (Module m : NecrozDLCClient.MODULES.byCategory(category)) {
            modules.add(m);
            filtered.add(m);
        }
    }

    public int contentHeight() {
        int h = 0;
        for (Module m : filtered) {
            h += ROW;
            if (expandedModule == m && !m.getSettings().isEmpty()) {
                h += m.getSettings().size() * SETTING_ROW + 6;
            }
        }
        return h;
    }

    public int visibleContent() {
        return Math.min(contentHeight(), MAX_VISIBLE * ROW);
    }

    public void render(DrawContext ctx, int mx, int my, float delta) {
        x = RenderUtil.approach(x, targetX, delta, 16f);
        y = RenderUtil.approach(y, targetY, delta, 16f);
        scroll = RenderUtil.approach(scroll, targetScroll, delta, 14f);
        openProgress = RenderUtil.approach(openProgress, collapsed ? 0f : 1f, delta, 12f);

        int ix = Math.round(x);
        int iy = Math.round(y);
        int panelH = HEADER + (collapsed ? 0 : visibleContent()) + 4;

        // Тень
        ctx.fill(ix + 3, iy + 3, ix + WIDTH + 3, iy + panelH + 3, RenderUtil.withAlpha(0x000000, 80));
        // Панель
        RenderUtil.glass(ctx, ix, iy, WIDTH, panelH, 6);

        // Заголовок с tint категории
        int tint = category.tint();
        int headerTop = RenderUtil.lerpColor(tint, 0xFF1A1A22, 0.4f);
        int headerBot = RenderUtil.lerpColor(tint, 0xFF101014, 0.6f);
        RenderUtil.roundGradient(ctx, ix + 1, iy + 1, WIDTH - 2, HEADER - 2, 5,
                RenderUtil.withAlpha(headerTop, 220),
                RenderUtil.withAlpha(headerBot, 80));

        boolean headerHover = RenderUtil.inside(mx, my, ix, iy, WIDTH, HEADER);
        if (headerHover) {
            ctx.fill(ix + 1, iy + 1, ix + WIDTH - 1, iy + HEADER - 1,
                    RenderUtil.withAlpha(tint, 40));
        }

        RenderUtil.text(ctx, category.label(), ix + 8, iy + 8, Palette.TEXT);
        String count = Integer.toString(filtered.size());
        int cw = RenderUtil.width(count);
        RenderUtil.roundRect(ctx, ix + WIDTH - cw - 14, iy + 6, cw + 8, 12, 3,
                RenderUtil.withAlpha(0x000000, 100));
        RenderUtil.text(ctx, count, ix + WIDTH - cw - 10, iy + 8, Palette.TEXT_DIM);

        if (collapsed || openProgress < 0.05f) return;

        int contentY = iy + HEADER;
        int contentH = visibleContent();
        RenderUtil.scissor(ctx, ix + 1, contentY, WIDTH - 2, contentH);

        int moduleY = contentY - Math.round(scroll);
        for (Module m : filtered) {
            if (moduleY >= contentY - ROW && moduleY < contentY + contentH) {
                renderModule(ctx, m, ix + 4, moduleY, WIDTH - 8, mx, my);
            }
            moduleY += ROW;
            if (expandedModule == m && !m.getSettings().isEmpty()) {
                moduleY += m.getSettings().size() * SETTING_ROW + 6;
            }
        }
        RenderUtil.endScissor(ctx);

        // Scrollbar
        int total = contentHeight();
        if (total > contentH) {
            float ratio = scroll / (total - contentH);
            int barH = Math.max(16, Math.round((float) contentH / total * contentH));
            int barY = contentY + Math.round(ratio * (contentH - barH));
            RenderUtil.roundRect(ctx, ix + WIDTH - 3, barY, 2, barH, 1,
                    RenderUtil.withAlpha(Palette.ACCENT_FROM, 180));
        }
    }

    private void renderModule(DrawContext ctx, Module m, int x, int y, int w, int mx, int my) {
        boolean hover = RenderUtil.inside(mx, my, x, y, w, ROW);
        float hoverT = RenderUtil.animate("mod.h." + m.getId(), hover ? 1f : 0f, 12f);
        float enableT = RenderUtil.animate("mod.e." + m.getId(), m.isEnabled() ? 1f : 0f, 10f);

        if (hoverT > 0.01f) {
            RenderUtil.roundRect(ctx, x, y + 1, w, ROW - 2, 4,
                    RenderUtil.withAlpha(Palette.ACCENT_FROM, (int) (45 * hoverT)));
        }

        // Индикатор включения — цветом темы
        if (enableT > 0.01f) {
            int barColor = RenderUtil.withAlpha(Palette.ACCENT_FROM, (int) (255 * enableT));
            RenderUtil.roundRect(ctx, x, y + 4, 2, ROW - 8, 1, barColor);
        }

        int textCol = RenderUtil.lerpColor(Palette.TEXT_DIM, Palette.TEXT, enableT);
        RenderUtil.text(ctx, m.getName(), x + 8, y + 6, textCol);

        if (!m.getSettings().isEmpty()) {
            String ind = (expandedModule == m) ? "−" : "+";
            RenderUtil.text(ctx, ind, x + w - 12, y + 6, Palette.TEXT_FAINT);
        }

        // Settings (выдвижная полочка)
        if (expandedModule == m && !m.getSettings().isEmpty()) {
            float expT = RenderUtil.animate("mod.exp." + m.getId(), 1f, 10f);
            int sx = x + 6, sy = y + ROW + 3, sw = w - 12;
            int sh = m.getSettings().size() * SETTING_ROW + 4;
            RenderUtil.roundRect(ctx, sx, sy, sw, Math.round(sh * expT), 5,
                    RenderUtil.withAlpha(0x000000, (int) (80 * expT)));

            if (expT > 0.1f) {
                int setY = sy + 2;
                int i = 0;
                for (Setting s : m.getSettings()) {
                    float stagger = i * 0.03f;
                    float p = Math.max(0, Math.min(1, (expT - stagger) / (1 - stagger)));
                    if (p > 0.01f) {
                        int alpha = (int) (255 * p);
                        renderSetting(ctx, s, sx + 2, setY + (int) ((1 - p) * 6), sw - 4, mx, my, alpha);
                    }
                    setY += SETTING_ROW;
                    i++;
                }
            }
        } else {
            RenderUtil.animate("mod.exp." + m.getId(), 0f, 14f);
        }
    }

    private void renderSetting(DrawContext ctx, Setting s, int x, int y, int w,
                               int mx, int my, int alpha) {
        boolean hover = RenderUtil.inside(mx, my, x, y, w, SETTING_ROW);

        if (s instanceof BooleanSetting bs) {
            String label = RenderUtil.truncate(bs.getName(), w - 32);
            RenderUtil.text(ctx, label, x + 4, y + 5, RenderUtil.withAlpha(Palette.TEXT_DIM, alpha));

            float t = RenderUtil.animate("bs." + s.getId(), bs.get() ? 1f : 0f, 14f);
            int pillX = x + w - 26, pillY = y + 4;
            int pillBg = RenderUtil.lerpColor(Palette.GRAPHITE, Palette.ACCENT_FROM, t);
            RenderUtil.roundRect(ctx, pillX, pillY, 22, 10, 5, RenderUtil.withAlpha(pillBg, alpha));
            int knobX = pillX + 1 + Math.round(12 * t);
            RenderUtil.roundRect(ctx, knobX, pillY + 1, 8, 8, 4,
                    RenderUtil.withAlpha(0xFFFFFF, alpha));

        } else if (s instanceof NumberSetting ns) {
            String label = RenderUtil.truncate(ns.getName(), w - 50);
            RenderUtil.text(ctx, label, x + 4, y + 2, RenderUtil.withAlpha(Palette.TEXT_DIM, alpha));
            String val = ns.format();
            int vw = RenderUtil.width(val);
            RenderUtil.text(ctx, val, x + w - vw - 4, y + 2, RenderUtil.withAlpha(Palette.TEXT, alpha));

            int sliderY = y + 12, sliderW = w - 8;
            RenderUtil.roundRect(ctx, x + 4, sliderY, sliderW, 3, 1,
                    RenderUtil.withAlpha(Palette.BORDER, alpha));
            int filled = Math.round((float) ns.getFraction() * sliderW);
            if (filled > 0) {
                ctx.fillGradient(x + 4, sliderY, x + 4 + filled, sliderY + 3,
                        RenderUtil.withAlpha(Palette.ACCENT_FROM, alpha),
                        RenderUtil.withAlpha(Palette.ACCENT_TO, alpha));
            }
            int handleX = x + 4 + Math.round((float) ns.getFraction() * (sliderW - 6));
            RenderUtil.roundRect(ctx, handleX, sliderY - 2, 6, 7, 3,
                    RenderUtil.withAlpha(0xFFFFFF, alpha));

        } else if (s instanceof ModeSetting ms) {
            String label = RenderUtil.truncate(ms.getName(), w - 20);
            RenderUtil.text(ctx, label, x + 4, y + 2, RenderUtil.withAlpha(Palette.TEXT_DIM, alpha));
            String mode = "< " + ms.get() + " >";
            int mw = RenderUtil.width(mode);
            RenderUtil.text(ctx, mode, x + (w - mw) / 2, y + 11,
                    RenderUtil.withAlpha(Palette.ACCENT_FROM, alpha));
        }
    }

    public boolean mouseClicked(double mx, double my, int button) {
        int ix = Math.round(x), iy = Math.round(y);
        int panelH = HEADER + (collapsed ? 0 : visibleContent()) + 4;

        if (RenderUtil.inside(mx, my, ix, iy, WIDTH, HEADER)) {
            if (button == 0) {
                dragging = true;
                dragOffsetX = (float) (mx - x);
                dragOffsetY = (float) (my - y);
                RenderUtil.spawnRipple((int) mx, (int) my, category.tint(), 60);
                return true;
            } else if (button == 1) {
                collapsed = !collapsed;
                if (collapsed) expandedModule = null;
                RenderUtil.spawnRipple(ix + WIDTH / 2, iy + HEADER / 2, category.tint(), 40);
                return true;
            }
        }

        if (!collapsed && mx >= ix && mx < ix + WIDTH && my >= iy + HEADER && my < iy + panelH) {
            int moduleY = iy + HEADER - Math.round(scroll);
            for (Module m : filtered) {
                if (my >= moduleY && my < moduleY + ROW) {
                    if (button == 0) {
                        m.toggle();
                        RenderUtil.spawnRipple((int) mx, (int) my,
                                m.isEnabled() ? Palette.ACCENT_FROM : Palette.TEXT_DIM, 30);
                        return true;
                    } else if (button == 1 && !m.getSettings().isEmpty()) {
                        expandedModule = (expandedModule == m) ? null : m;
                        return true;
                    }
                }
                moduleY += ROW;
                if (expandedModule == m && !m.getSettings().isEmpty()) {
                    moduleY += m.getSettings().size() * SETTING_ROW + 6;
                }
            }

            // Setting clicks
            if (expandedModule != null) {
                int moduleY2 = iy + HEADER - Math.round(scroll);
                for (Module m : filtered) {
                    moduleY2 += ROW;
                    if (m == expandedModule) {
                        int sy = moduleY2 + 5;
                        for (Setting s : expandedModule.getSettings()) {
                            if (my >= sy && my < sy + SETTING_ROW) {
                                handleSettingClick(s, ix + 10, sy, WIDTH - 20, mx, my, button);
                                return true;
                            }
                            sy += SETTING_ROW;
                        }
                        break;
                    }
                }
            }
        }
        return false;
    }

    private void handleSettingClick(Setting s, int x, int y, int w,
                                    double mx, double my, int button) {
        if (s instanceof BooleanSetting bs) {
            if (mx >= x + w - 26) bs.toggle();
        } else if (s instanceof NumberSetting ns) {
            if (my >= y + 11 && my < y + 16) {
                float frac = (float) ((mx - (x + 4)) / (w - 8.0f));
                frac = Math.max(0, Math.min(1, frac));
                ns.setFraction(frac);
            }
        } else if (s instanceof ModeSetting ms) {
            ms.cycle(button == 0 ? 1 : -1);
        }
    }

    public void mouseReleased(double mx, double my, int button) {
        dragging = false;
    }

    public boolean mouseDragged(double mx, double my, double dx, double dy) {
        if (dragging) {
            targetX = (float) (mx - dragOffsetX);
            targetY = (float) (my - dragOffsetY);
            return true;
        }
        return false;
    }

    public boolean mouseScrolled(double mx, double my, double amount) {
        int ix = Math.round(x), iy = Math.round(y);
        int panelH = HEADER + (collapsed ? 0 : visibleContent()) + 4;
        if (!RenderUtil.inside(mx, my, ix, iy, WIDTH, panelH)) return false;
        int total = contentHeight();
        int visible = visibleContent();
        if (total <= visible) return false;
        float max = total - visible;
        targetScroll = Math.max(0, Math.min(max, targetScroll - (float) amount * 20f));
        return true;
    }

    public void applyFilter(String query) {
        filtered.clear();
        if (query == null || query.isEmpty()) {
            filtered.addAll(modules);
        } else {
            String q = query.toLowerCase();
            for (Module m : modules) {
                if (m.getName().toLowerCase().contains(q) || m.getId().toLowerCase().contains(q)) {
                    filtered.add(m);
                }
            }
        }
    }
}