package com.necrozd.client.gui;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.ClientPreferences;
import com.necrozd.client.core.Lang;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import com.necrozd.client.util.HudDraw;
import com.necrozd.client.util.Notifications;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Category-column module browser with live search, themes, language and scale. */
public final class NecrozScreen extends NecrozBaseScreen {

    private static final int TOP_HEIGHT = 24;
    private static final int SEARCH_HEIGHT = 14;
    private static final int ROW_HEIGHT = 13;
    private static final int HEADER_HEIGHT = 14;
    private static final int FOOTER_HEIGHT = 16;
    private static final int GAP = 5;

    private final TextInput search = new TextInput(48, false);
    private final Map<ModuleCategory, List<Module>> filtered = new EnumMap<>(ModuleCategory.class);
    private final List<Module> flat = new ArrayList<>();
    private final Map<ModuleCategory, Integer> scroll = new EnumMap<>(ModuleCategory.class);
    private final Map<String, Float> toggleAnim = new HashMap<>();
    private final Map<String, Float> hoverAnim = new HashMap<>();

    private final List<ModuleCategory> visibleCategories = new ArrayList<>();
    private final int[] categoryX = new int[ModuleCategory.values().length];

    private boolean searchFocused;
    private String lastQuery = "";
    private String[] queryTokens = new String[0];
    private boolean lastRussian;
    private int lastRegistrySize = -1;
    private boolean filterDirty = true;

    private int selectedIndex = -1;
    private String hoverModuleId;
    private long hoverSince;
    private long lastFrameMs;

    private int columnY;
    private int columnHeight;
    private int columnWidth;
    private int searchX;
    private int searchY;
    private int searchWidth;
    private int langX;
    private int scaleButtonX;
    private int topButtonY;
    private int swatchStartX;
    private int swatchY;

    public NecrozScreen() {
        super("NECROZDLC");
        search.setChangeListener(() -> filterDirty = true);
    }

    @Override
    protected void init() {
        super.init();
        lastFrameMs = Util.getMeasuringTimeMs();
        filterDirty = true;
    }

    private void ensureFilter() {
        String query = search.getText().trim().toLowerCase(Locale.ROOT);
        boolean russian = Lang.isRussian();
        int size = NecrozDLCClient.MODULES.size();
        if (!filterDirty && query.equals(lastQuery) && russian == lastRussian && size == lastRegistrySize) {
            return;
        }
        lastQuery = query;
        lastRussian = russian;
        lastRegistrySize = size;
        filterDirty = false;
        queryTokens = query.isEmpty() ? new String[0] : query.split("\\s+");

        filtered.clear();
        flat.clear();
        for (Module module : NecrozDLCClient.MODULES.all()) {
            if (!matches(module)) continue;
            filtered.computeIfAbsent(module.getCategory(), key -> new ArrayList<>()).add(module);
            flat.add(module);
        }
        visibleCategories.clear();
        for (ModuleCategory category : ModuleCategory.values()) {
            if (filtered.containsKey(category)) visibleCategories.add(category);
        }
        for (ModuleCategory category : ModuleCategory.values()) {
            int rows = filtered.getOrDefault(category, List.of()).size();
            int current = scroll.getOrDefault(category, 0);
            scroll.put(category, Math.max(0, Math.min(current, Math.max(0, rows - 1))));
        }
        if (selectedIndex >= flat.size()) {
            selectedIndex = flat.isEmpty() ? -1 : 0;
        }
    }

    private boolean matches(Module module) {
        if (queryTokens.length == 0) return true;
        String haystack = (module.getEnglishName() + " " + module.getName() + " " + module.getId()
                + " " + module.getDescription() + " " + module.getCategory().label()
                + " " + module.getCategory().englishName()).toLowerCase(Locale.ROOT);
        for (String token : queryTokens) {
            if (!token.isEmpty() && !haystack.contains(token)) return false;
        }
        return true;
    }

    @Override
    protected void renderScaled(DrawContext context, double mouseX, double mouseY, float delta) {
        long now = Util.getMeasuringTimeMs();
        float step = Math.min(0.05F, Math.max(0.0F, (now - lastFrameMs) / 1000.0F));
        lastFrameMs = now;

        ensureFilter();
        Theme theme = theme();
        int viewWidth = viewWidth();
        int viewHeight = viewHeight();

        layout(viewWidth, viewHeight);
        drawTopBar(context, theme, mouseX, mouseY, viewWidth);
        drawSearch(context, theme, mouseX, mouseY);
        drawColumns(context, theme, mouseX, mouseY, viewHeight, step);
        drawFooter(context, theme, viewWidth, viewHeight);
        drawHoverTooltip(context, theme, mouseX, mouseY, viewWidth, viewHeight, now);
    }

    private void layout(int viewWidth, int viewHeight) {
        searchWidth = Math.min(260, viewWidth - 16);
        searchX = (viewWidth - searchWidth) / 2;
        searchY = TOP_HEIGHT + 2;
        columnY = searchY + SEARCH_HEIGHT + 5;
        columnHeight = Math.max(40, viewHeight - columnY - FOOTER_HEIGHT);

        int count = Math.max(1, visibleCategories.size());
        columnWidth = Math.max(56, (viewWidth - 12 - GAP * (count - 1)) / count);
        int total = columnWidth * count + GAP * (count - 1);
        int startX = Math.max(6, (viewWidth - total) / 2);
        for (int i = 0; i < visibleCategories.size(); i++) {
            categoryX[i] = startX + i * (columnWidth + GAP);
        }

        topButtonY = 6;
        scaleButtonX = viewWidth - 40;
        langX = scaleButtonX - 26;
        swatchStartX = langX - 8 - Theme.values().length * 10;
        swatchY = 9;
    }

    private void drawTopBar(DrawContext context, Theme theme, double mouseX, double mouseY, int viewWidth) {
        HudDraw.panel(context, 6, 4, viewWidth - 12, TOP_HEIGHT - 4, 82);
        HudDraw.logo(context, 10, 7, 14);
        HudDraw.gradientText(context, "NECROZDLC", 28, 10, theme.accentFrom, theme.text, false);
        int afterTitle = 28 + HudDraw.textWidth("NECROZDLC") + 5;
        HudDraw.text(context, "v" + NecrozDLCClient.getVersion(), afterTitle, 10, theme.textDim, false);

        Theme[] themes = Theme.values();
        Theme current = ThemeManager.current();
        for (int i = 0; i < themes.length; i++) {
            int x = swatchStartX + i * 10;
            boolean hovered = Gui.inside(mouseX, mouseY, x, swatchY, 8, 8);
            Gui.swatch(context, x, swatchY, 8, themes[i].accentFrom, themes[i] == current, hovered);
        }

        boolean langHover = Gui.inside(mouseX, mouseY, langX, topButtonY, 22, 12);
        Gui.button(context, langX, topButtonY, 22, 12, Lang.isRussian() ? "RU" : "EN", theme, langHover, true);

        boolean scaleHover = Gui.inside(mouseX, mouseY, scaleButtonX, topButtonY, 34, 12);
        int percent = (int) Math.round(ClientPreferences.get().guiScale() * 100.0D);
        Gui.button(context, scaleButtonX, topButtonY, 34, 12, percent + "%", theme, scaleHover, false);
    }

    private void drawSearch(DrawContext context, Theme theme, double mouseX, double mouseY) {
        HudDraw.panel(context, searchX, searchY, searchWidth, SEARCH_HEIGHT, searchFocused ? 96 : 80);
        if (searchFocused) {
            context.fill(searchX + 1, searchY + SEARCH_HEIGHT - 2, searchX + searchWidth - 1,
                    searchY + SEARCH_HEIGHT - 1, HudDraw.alpha(theme.accentFrom, 200));
        }
        int textX = searchX + 6;
        int textY = searchY + 3;
        String value = search.getText();

        if (value.isEmpty()) {
            HudDraw.text(context, Lang.get("Search modules...", "Поиск модулей..."), textX, textY, theme.textDim, false);
        } else {
            if (search.hasSelection()) {
                int from = textX + HudDraw.textWidth(value.substring(0, search.selectionStart()));
                int to = textX + HudDraw.textWidth(value.substring(0, search.selectionEnd()));
                context.fill(from, textY - 1, to, textY + 8, HudDraw.alpha(theme.accentFrom, 90));
            }
            HudDraw.text(context, value, textX, textY, theme.text, false);
        }
        if (searchFocused) {
            Gui.caret(context, textX + HudDraw.textWidth(value.substring(0, search.caret())), textY - 1, 9, theme);
        }

        String counter = flat.size() + "/" + NecrozDLCClient.MODULES.size();
        int counterX = searchX + searchWidth - 6 - HudDraw.textWidth(counter);
        HudDraw.text(context, counter, counterX, textY, theme.textDim, false);

        if (!value.isEmpty()) {
            int clearX = counterX - 11;
            boolean hovered = Gui.inside(mouseX, mouseY, clearX, searchY + 2, 9, 10);
            int c = hovered ? 0xFFF87171 : theme.textDim;
            int cx = clearX + 4;
            int cy = textY + 3;
            context.fill(cx - 2, cy - 2, cx + 3, cy - 1, c);
            context.fill(cx - 2, cy + 2, cx + 3, cy + 3, c);
            context.fill(cx - 2, cy - 1, cx - 1, cy + 2, c);
            context.fill(cx + 2, cy - 1, cx + 3, cy + 2, c);
            context.fill(cx - 1, cy, cx, cy + 1, c);
            context.fill(cx + 1, cy, cx + 2, cy + 1, c);
        }
    }

    private void drawColumns(DrawContext context, Theme theme, double mouseX, double mouseY, int viewHeight, float step) {
        String hoveredId = null;
        int visibleRows = Math.max(1, (columnHeight - HEADER_HEIGHT - 4) / ROW_HEIGHT);

        for (int i = 0; i < visibleCategories.size(); i++) {
            ModuleCategory category = visibleCategories.get(i);
            List<Module> modules = filtered.getOrDefault(category, List.of());
            int x = categoryX[i];
            int offset = Math.max(0, Math.min(scroll.getOrDefault(category, 0), Math.max(0, modules.size() - visibleRows)));
            scroll.put(category, offset);

            HudDraw.panel(context, x, columnY, columnWidth, columnHeight, 84);
            context.fillGradient(x + 1, columnY + 1, x + columnWidth - 1, columnY + HEADER_HEIGHT,
                    HudDraw.alpha(category.tint(), 40), HudDraw.alpha(category.tint(), 8));
            String header = Gui.ellipsize(category.label(), columnWidth - 22);
            HudDraw.text(context, header, x + 6, columnY + 3, category.tint(), false);
            String count = Integer.toString(modules.size());
            HudDraw.text(context, count, x + columnWidth - 6 - HudDraw.textWidth(count), columnY + 3, theme.textDim, false);

            int rowY = columnY + HEADER_HEIGHT + 2;
            for (int row = offset; row < modules.size() && row < offset + visibleRows; row++) {
                Module module = modules.get(row);
                boolean hovered = Gui.inside(mouseX, mouseY, x + 2, rowY, columnWidth - 4, ROW_HEIGHT - 1);
                if (hovered) hoveredId = module.getId();
                boolean selected = !flat.isEmpty() && selectedIndex >= 0 && selectedIndex < flat.size() && flat.get(selectedIndex) == module;

                float hoverTarget = hovered ? 1.0F : 0.0F;
                float hover = animate(hoverAnim, module.getId(), hoverTarget, step);
                if (hover > 0.01F) {
                    context.fill(x + 2, rowY, x + columnWidth - 2, rowY + ROW_HEIGHT - 1,
                            HudDraw.alpha(theme.accentFrom, Math.round(hover * 34)));
                }
                if (selected) {
                    context.fill(x + 2, rowY, x + 3, rowY + ROW_HEIGHT - 1, theme.accentFrom);
                }

                float target = module.isEnabled() ? 1.0F : 0.0F;
                float progress = animate(toggleAnim, module.getId(), target, step);
                int nameColor = module.isEnabled() ? theme.text : theme.textDim;
                String name = Gui.ellipsize(module.getName(), columnWidth - 32);
                HudDraw.text(context, name, x + 6, rowY + 2, nameColor, false);
                Gui.pill(context, x + columnWidth - 24, rowY + 2, progress, theme);

                rowY += ROW_HEIGHT;
            }
            Gui.scrollbar(context, x + columnWidth - 4, columnY + HEADER_HEIGHT + 2, columnHeight - HEADER_HEIGHT - 6, modules.size(), visibleRows, offset, theme);
        }

        if (hoveredId == null) hoverModuleId = null;
        else if (!hoveredId.equals(hoverModuleId)) {
            hoverModuleId = hoveredId;
            hoverSince = Util.getMeasuringTimeMs();
        }
    }

    private static float animate(Map<String, Float> map, String key, float target, float step) {
        float current = map.getOrDefault(key, target);
        float next = current + (target - current) * Math.min(1.0F, step * 14.0F);
        if (Math.abs(next - target) < 0.005F) next = target;
        map.put(key, next);
        return next;
    }

    private void drawFooter(DrawContext context, Theme theme, int viewWidth, int viewHeight) {
        String hint = Lang.get("LMB toggle   RMB settings   TAB search   ESC close", "ЛКМ вкл/выкл   ПКМ настройки   TAB поиск   ESC закрыть");
        HudDraw.text(context, Gui.ellipsize(hint, viewWidth - 90), 8, viewHeight - 11, theme.textDim, false);
        String enabled = Lang.get("enabled: ", "включено: ") + NecrozDLCClient.MODULES.enabledCount();
        HudDraw.text(context, enabled, viewWidth - 8 - HudDraw.textWidth(enabled), viewHeight - 11, theme.accentFrom, false);
    }

    private void drawHoverTooltip(DrawContext context, Theme theme, double mouseX, double mouseY, int viewWidth, int viewHeight, long now) {
        if (hoverModuleId == null || now - hoverSince < 380L) return;
        Module module = NecrozDLCClient.MODULES.byId(hoverModuleId);
        if (module == null) return;
        String body = module.getDescription();
        if (body.isEmpty()) body = Lang.get("No description.", "Нет описания.");
        Gui.tooltip(context, (int) mouseX, (int) mouseY, viewWidth, viewHeight, module.getName(), body, theme);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double x = mx(mouseX);
        double y = my(mouseY);

        Theme[] themes = Theme.values();
        for (int i = 0; i < themes.length; i++) {
            if (Gui.inside(x, y, swatchStartX + i * 10, swatchY, 8, 8)) {
                ThemeManager.set(themes[i]);
                ClientPreferences.get().setTheme(themes[i]);
                Notifications.ok(Lang.get("Theme: " + themes[i].name, "Тема: " + themes[i].name));
                return true;
            }
        }
        if (Gui.inside(x, y, langX, topButtonY, 22, 12)) {
            ClientPreferences.get().setRussian(!Lang.isRussian());
            filterDirty = true;
            return true;
        }
        if (Gui.inside(x, y, scaleButtonX, topButtonY, 34, 12)) {
            ClientPreferences.get().nextScale();
            return true;
        }

        if (Gui.inside(x, y, searchX, searchY, searchWidth, SEARCH_HEIGHT)) {
            String value = search.getText();
            if (!value.isEmpty()) {
                int counterWidth = HudDraw.textWidth(flat.size() + "/" + NecrozDLCClient.MODULES.size());
                int clearX = searchX + searchWidth - 6 - counterWidth - 11;
                if (Gui.inside(x, y, clearX, searchY + 2, 9, 10)) {
                    search.clear();
                    searchFocused = true;
                    return true;
                }
            }
            searchFocused = true;
            int relative = (int) Math.max(0, x - (searchX + 6));
            int position = 0;
            while (position < search.length() && HudDraw.textWidth(search.getText().substring(0, position + 1)) <= relative) {
                position++;
            }
            search.keyPressed(GLFW.GLFW_KEY_HOME, 0);
            for (int i = 0; i < position; i++) search.keyPressed(GLFW.GLFW_KEY_RIGHT, 0);
            return true;
        }
        searchFocused = false;

        int visibleRows = Math.max(1, (columnHeight - HEADER_HEIGHT - 4) / ROW_HEIGHT);
        for (int i = 0; i < visibleCategories.size(); i++) {
            ModuleCategory category = visibleCategories.get(i);
            List<Module> modules = filtered.getOrDefault(category, List.of());
            int columnX = categoryX[i];
            if (!Gui.inside(x, y, columnX, columnY, columnWidth, columnHeight)) continue;
            int offset = scroll.getOrDefault(category, 0);
            int rowY = columnY + HEADER_HEIGHT + 2;
            for (int row = offset; row < modules.size() && row < offset + visibleRows; row++) {
                if (Gui.inside(x, y, columnX + 2, rowY, columnWidth - 4, ROW_HEIGHT - 1)) {
                    Module module = modules.get(row);
                    selectedIndex = flat.indexOf(module);
                    if (button == 1) {
                        open(new ModuleSettingsScreen(module));
                    } else {
                        module.toggle();
                        Notifications.show(module.getName(), module.isEnabled() ? Lang.get("enabled", "включено") : Lang.get("disabled", "выключено"),
                                module.isEnabled() ? Notifications.Kind.OK : Notifications.Kind.INFO);
                    }
                    return true;
                }
                rowY += ROW_HEIGHT;
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        return scrollAt(mx(mouseX), my(mouseY), amount);
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        return scrollAt(mx(mouseX), my(mouseY), verticalAmount);
    }

    private boolean scrollAt(double x, double y, double amount) {
        if (amount == 0.0D) return false;
        int visibleRows = Math.max(1, (columnHeight - HEADER_HEIGHT - 4) / ROW_HEIGHT);
        int direction = amount > 0 ? -1 : 1;
        int rows = Math.max(1, (int) Math.ceil(Math.abs(amount)));
        for (int i = 0; i < visibleCategories.size(); i++) {
            ModuleCategory category = visibleCategories.get(i);
            if (!Gui.inside(x, y, categoryX[i], columnY, columnWidth, columnHeight)) continue;
            int total = filtered.getOrDefault(category, List.of()).size();
            int max = Math.max(0, total - visibleRows);
            int next = Math.max(0, Math.min(max, scroll.getOrDefault(category, 0) + direction * rows));
            scroll.put(category, next);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_TAB) {
            searchFocused = !searchFocused;
            if (searchFocused && selectedIndex < 0 && !flat.isEmpty()) selectedIndex = 0;
            return true;
        }
        if (searchFocused) {
            if (keyCode == GLFW.GLFW_KEY_UP || keyCode == GLFW.GLFW_KEY_DOWN) {
                if (!flat.isEmpty()) {
                    int next = selectedIndex + (keyCode == GLFW.GLFW_KEY_UP ? -1 : 1);
                    selectedIndex = Math.max(0, Math.min(flat.size() - 1, next));
                    revealSelected();
                }
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                if (selectedIndex >= 0 && selectedIndex < flat.size()) {
                    Module module = flat.get(selectedIndex);
                    boolean control = (modifiers & GLFW.GLFW_MOD_CONTROL) != 0;
                    if (control) open(new ModuleSettingsScreen(module));
                    else {
                        module.toggle();
                        Notifications.show(module.getName(), module.isEnabled() ? Lang.get("enabled", "включено") : Lang.get("disabled", "выключено"),
                                module.isEnabled() ? Notifications.Kind.OK : Notifications.Kind.INFO);
                    }
                }
                return true;
            }
            if (keyCode != GLFW.GLFW_KEY_ESCAPE && search.keyPressed(keyCode, modifiers)) return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void revealSelected() {
        if (selectedIndex < 0 || selectedIndex >= flat.size()) return;
        Module module = flat.get(selectedIndex);
        ModuleCategory category = module.getCategory();
        List<Module> modules = filtered.getOrDefault(category, List.of());
        int index = modules.indexOf(module);
        int visibleRows = Math.max(1, (columnHeight - HEADER_HEIGHT - 4) / ROW_HEIGHT);
        int offset = scroll.getOrDefault(category, 0);
        if (index < offset) scroll.put(category, index);
        else if (index >= offset + visibleRows) scroll.put(category, index - visibleRows + 1);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (searchFocused && search.charTyped(chr)) {
            selectedIndex = flat.isEmpty() ? -1 : 0;
            return true;
        }
        return super.charTyped(chr, modifiers);
    }
}
