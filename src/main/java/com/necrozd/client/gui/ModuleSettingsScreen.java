package com.necrozd.client.gui;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.ClientPreferences;
import com.necrozd.client.core.ConfigManager;
import com.necrozd.client.core.Lang;
import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.core.RangeSetting;
import com.necrozd.client.core.Setting;
import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import com.necrozd.client.util.HudDraw;
import com.necrozd.client.util.Notifications;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Per-module settings: toggles, drag sliders, mode cycling, numeric keyboard input. */
public final class ModuleSettingsScreen extends NecrozBaseScreen {

    private static final int ROW_HEIGHT = 18;
    private static final int HEADER_HEIGHT = 22;
    private static final int FOOTER_HEIGHT = 20;
    private static final int SLIDER_WIDTH = 84;
    private static final int VALUE_WIDTH = 34;

    private final Module module;
    private final TextInput numericInput = new TextInput(12, true);
    private final Map<String, Float> toggleAnim = new HashMap<>();

    private Setting editing;
    private NumberSetting dragging;
    private RangeSetting draggingRange;
    private boolean draggingRangeMax;
    private KeySetting listeningKey;
    private int scroll;
    private long lastFrameMs;

    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private int listY;
    private int listHeight;
    private int backX;
    private int resetX;
    private int doneX;
    private int footerY;
    private int enabledPillX;

    public ModuleSettingsScreen(Module module) {
        super("NECROZDLC settings");
        this.module = module;
    }

    @Override
    protected void init() {
        super.init();
        lastFrameMs = Util.getMeasuringTimeMs();
    }

    private int descriptionHeight(int width) {
        String description = module.getDescription();
        if (description.isEmpty()) {
            return 0;
        }
        return Gui.wrap(description, width - 14).size() * 9 + 4;
    }

    @Override
    protected void renderScaled(DrawContext context, double mouseX, double mouseY, float delta) {
        long now = Util.getMeasuringTimeMs();
        float step = Math.min(0.05F, Math.max(0.0F, (now - lastFrameMs) / 1000.0F));
        lastFrameMs = now;

        Theme theme = ThemeManager.current();
        int viewWidth = viewWidth();
        int viewHeight = viewHeight();
        List<Setting> settings = module.getSettings().stream().filter(Setting::isVisible).toList();

        panelWidth = Math.min(268, viewWidth - 16);
        int descriptionHeight = descriptionHeight(panelWidth);
        int contentHeight = HEADER_HEIGHT + descriptionHeight + settings.size() * ROW_HEIGHT + FOOTER_HEIGHT + 8;
        panelHeight = Math.min(viewHeight - 16, Math.max(90, contentHeight));
        panelX = (viewWidth - panelWidth) / 2;
        panelY = (viewHeight - panelHeight) / 2;

        listY = panelY + HEADER_HEIGHT + descriptionHeight + 4;
        footerY = panelY + panelHeight - FOOTER_HEIGHT - 2;
        listHeight = Math.max(ROW_HEIGHT, footerY - listY - 2);
        int visibleRows = Math.max(1, listHeight / ROW_HEIGHT);
        int maxScroll = Math.max(0, settings.size() - visibleRows);
        scroll = Math.max(0, Math.min(maxScroll, scroll));

        backX = panelX + 5;
        enabledPillX = panelX + panelWidth - 24;
        resetX = panelX + 6;
        doneX = panelX + panelWidth - 46;

        HudDraw.panel(context, panelX, panelY, panelWidth, panelHeight, 94);
        HudDraw.accentEdge(context, panelX, panelY, panelHeight);

        boolean backHover = Gui.inside(mouseX, mouseY, backX, panelY + 5, 14, 12);
        Gui.button(context, backX, panelY + 5, 14, 12, "<", theme, backHover, false);

        String title = Gui.ellipsize(module.getName(), panelWidth - 80);
        HudDraw.text(context, title, panelX + 24, panelY + 7, theme.accentFrom, false);
        String category = module.getCategory().label();
        HudDraw.text(context, category, panelX + 24, panelY + 15, theme.textDim, false);

        float target = module.isEnabled() ? 1.0F : 0.0F;
        float progress = toggleAnim.getOrDefault("enabled", target);
        progress += (target - progress) * Math.min(1.0F, step * 14.0F);
        toggleAnim.put("enabled", progress);
        Gui.pill(context, enabledPillX, panelY + 8, progress, theme);

        int descriptionY = panelY + HEADER_HEIGHT;
        if (descriptionHeight > 0) {
            for (String line : Gui.wrap(module.getDescription(), panelWidth - 14)) {
                HudDraw.text(context, line, panelX + 7, descriptionY, theme.textDim, false);
                descriptionY += 9;
            }
        }

        int rowY = listY;
        for (int index = scroll; index < settings.size() && index < scroll + visibleRows; index++) {
            drawSettingRow(context, theme, settings.get(index), rowY, mouseX, mouseY, step);
            rowY += ROW_HEIGHT;
        }
        Gui.scrollbar(context, panelX + panelWidth - 5, listY, listHeight,
                settings.size(), visibleRows, scroll, theme);

        boolean resetHover = Gui.inside(mouseX, mouseY, resetX, footerY, 52, 14);
        Gui.button(context, resetX, footerY, 52, 14, Lang.get("Reset all", "Сбросить всё"),
                theme, resetHover, false);
        boolean doneHover = Gui.inside(mouseX, mouseY, doneX, footerY, 40, 14);
        Gui.button(context, doneX, footerY, 40, 14, Lang.get("Done", "Готово"), theme, doneHover, true);
    }

    private void drawSettingRow(DrawContext context, Theme theme, Setting setting,
                                int rowY, double mouseX, double mouseY, float step) {
        boolean hovered = Gui.inside(mouseX, mouseY, panelX + 4, rowY, panelWidth - 10, ROW_HEIGHT - 2);
        if (hovered) {
            context.fill(panelX + 4, rowY, panelX + panelWidth - 6, rowY + ROW_HEIGHT - 2,
                    HudDraw.alpha(theme.accentFrom, 22));
        }
        int controlRight = panelX + panelWidth - 10;
        String label = Gui.ellipsize(setting.getName(), panelWidth - 130);
        HudDraw.text(context, label, panelX + 8, rowY + 4, theme.text, false);

        if (setting instanceof BooleanSetting booleanSetting) {
            float target = booleanSetting.get() ? 1.0F : 0.0F;
            float current = toggleAnim.getOrDefault(setting.getId(), target);
            current += (target - current) * Math.min(1.0F, step * 14.0F);
            toggleAnim.put(setting.getId(), current);
            Gui.pill(context, controlRight - 18, rowY + 3, current, theme);
        } else if (setting instanceof NumberSetting numberSetting) {
            int valueX = controlRight - VALUE_WIDTH;
            int sliderX = valueX - SLIDER_WIDTH - 5;
            boolean active = dragging == numberSetting;
            Gui.slider(context, sliderX, rowY + 4, SLIDER_WIDTH, numberSetting.getFraction(), theme, active);

            boolean valueHover = Gui.inside(mouseX, mouseY, valueX, rowY + 2, VALUE_WIDTH, 12);
            boolean isEditing = editing == setting;
            HudDraw.panel(context, valueX, rowY + 2, VALUE_WIDTH, 12, isEditing ? 100 : 74);
            String shown = isEditing ? numericInput.getText() : numberSetting.format();
            shown = Gui.ellipsize(shown, VALUE_WIDTH - 6);
            HudDraw.text(context, shown, valueX + 3, rowY + 4,
                    isEditing || valueHover ? theme.accentFrom : theme.text, false);
            if (isEditing) {
                Gui.caret(context, valueX + 3 + HudDraw.textWidth(
                        numericInput.getText().substring(0, numericInput.caret())), rowY + 3, 9, theme);
            }
        } else if (setting instanceof RangeSetting pair) {
            String shown = String.format(java.util.Locale.ROOT, "%.0f — %.0f", pair.getMinValue(), pair.getMaxValue());
            int valueX = controlRight - 76;
            HudDraw.panel(context, valueX, rowY + 2, 70, 12, 78);
            HudDraw.text(context, shown, valueX + 4, rowY + 4, theme.accentFrom, false);
            int trackX = panelX + 8, trackW = Math.max(12, panelWidth - 100), trackY = rowY + 15;
            context.fill(trackX, trackY, trackX + trackW, trackY + 2, HudDraw.alpha(theme.textDim, 100));
            int left = (int) Math.round(pair.getMinFraction() * trackW);
            int right = (int) Math.round(pair.getMaxFraction() * trackW);
            context.fill(trackX + left, trackY, trackX + right, trackY + 2, HudDraw.alpha(theme.accentFrom, 220));
            context.fill(trackX + left - 1, trackY - 1, trackX + left + 2, trackY + 3, theme.text);
            context.fill(trackX + right - 1, trackY - 1, trackX + right + 2, trackY + 3, theme.text);
        } else if (setting instanceof ModeSetting modeSetting) {
            String mode = modeSetting.get();
            int width = Math.min(90, HudDraw.textWidth(mode) + 12);
            int x = controlRight - width;
            boolean modeHover = Gui.inside(mouseX, mouseY, x, rowY + 2, width, 12);
            HudDraw.panel(context, x, rowY + 2, width, 12, modeHover ? 100 : 78);
            context.fill(x + 1, rowY + 3, x + 2, rowY + 13, HudDraw.alpha(theme.accentFrom, 160));
            HudDraw.text(context, Gui.ellipsize(mode, width - 10), x + 6, rowY + 4, theme.accentFrom, false);
        } else if (setting instanceof KeySetting keySetting) {
            boolean listening = listeningKey == keySetting;
            String keyName = listening ? Lang.get("[Press key...]", "[Нажмите клавишу...]") : keySetting.getKeyName();
            int width = Math.min(110, HudDraw.textWidth(keyName) + 12);
            int x = controlRight - width;
            boolean hover = Gui.inside(mouseX, mouseY, x, rowY + 2, width, 12);
            HudDraw.panel(context, x, rowY + 2, width, 12, (listening || hover) ? 100 : 78);
            HudDraw.text(context, Gui.ellipsize(keyName, width - 8), x + 4, rowY + 4,
                    listening ? 0xFFFACC15 : (hover ? theme.accentFrom : theme.text), false);
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        double x = mx(mouseX);
        double y = my(mouseY);

        if (Gui.inside(x, y, backX, panelY + 5, 14, 12)) {
            commitNumeric();
            listeningKey = null;
            open(new NecrozScreen());
            return true;
        }
        if (Gui.inside(x, y, doneX, footerY, 40, 14)) {
            commitNumeric();
            listeningKey = null;
            open(new NecrozScreen());
            return true;
        }
        if (Gui.inside(x, y, resetX, footerY, 52, 14)) {
            commitNumeric();
            module.resetSettings();
            Notifications.warn(Lang.get("Settings reset", "Настройки сброшены"));
            return true;
        }
        if (Gui.inside(x, y, enabledPillX - 2, panelY + 6, 22, 13)) {
            module.toggle();
            return true;
        }

        List<Setting> settings = module.getSettings().stream().filter(Setting::isVisible).toList();
        int visibleRows = Math.max(1, listHeight / ROW_HEIGHT);
        int rowY = listY;
        for (int index = scroll; index < settings.size() && index < scroll + visibleRows; index++) {
            Setting setting = settings.get(index);
            if (Gui.inside(x, y, panelX + 4, rowY, panelWidth - 10, ROW_HEIGHT - 2)) {
                if (hasAltDown()) {
                    commitNumeric();
                    setting.reset();
                    Notifications.info(Lang.get("Reset: ", "Сброс: ") + setting.getName());
                    return true;
                }
                handleSettingClick(setting, rowY, x, button);
                return true;
            }
            rowY += ROW_HEIGHT;
        }
        commitNumeric();
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private void handleSettingClick(Setting setting, int rowY, double x, int button) {
        int controlRight = panelX + panelWidth - 10;
        if (setting instanceof BooleanSetting booleanSetting) {
            commitNumeric();
            listeningKey = null;
            booleanSetting.toggle();
        } else if (setting instanceof ModeSetting modeSetting) {
            commitNumeric();
            listeningKey = null;
            modeSetting.cycle(button == 1 ? -1 : 1);
        } else if (setting instanceof NumberSetting numberSetting) {
            int valueX = controlRight - VALUE_WIDTH;
            int sliderX = valueX - SLIDER_WIDTH - 5;
            if (Gui.inside(x, rowY + 2, valueX, rowY + 2, VALUE_WIDTH, 12)) {
                commitNumeric();
                listeningKey = null;
                editing = numberSetting;
                numericInput.setText(numberSetting.format().replaceAll("[^0-9.\\-]", ""));
                numericInput.selectAll();
            } else if (Gui.inside(x, rowY + 4, sliderX, rowY + 2, SLIDER_WIDTH, 10)) {
                commitNumeric();
                listeningKey = null;
                dragging = numberSetting;
                applySlider(numberSetting, x, sliderX);
            } else {
                commitNumeric();
                listeningKey = null;
            }
        } else if (setting instanceof RangeSetting pair) {
            commitNumeric();
            listeningKey = null;
            draggingRange = pair;
            double fraction = Math.max(0.0D, Math.min(1.0D, (x - (panelX + 8)) / Math.max(1.0D, panelWidth - 100.0D)));
            draggingRangeMax = Math.abs(fraction - pair.getMaxFraction()) < Math.abs(fraction - pair.getMinFraction());
            applyRange(pair, x);
        } else if (setting instanceof KeySetting keySetting) {
            commitNumeric();
            listeningKey = (listeningKey == keySetting) ? null : keySetting;
        } else {
            commitNumeric();
            listeningKey = null;
        }
    }

    private void applyRange(RangeSetting setting, double x) {
        double fraction = Math.max(0.0D, Math.min(1.0D, (x - (panelX + 8)) / Math.max(1.0D, panelWidth - 100.0D)));
        double value = setting.getMinBound() + fraction * (setting.getMaxBound() - setting.getMinBound());
        if (draggingRangeMax) setting.setMaxValue(value); else setting.setMinValue(value);
    }

    private void applySlider(NumberSetting setting, double x, int sliderX) {
        double fraction = (x - sliderX) / (double) SLIDER_WIDTH;
        fraction = Math.max(0.0D, Math.min(1.0D, fraction));
        double span = setting.getMax() - setting.getMin();
        double raw = setting.getMin() + fraction * span;
        double stepSize = setting.getStep() * (hasShiftDown() ? 10.0D : 1.0D);
        if (stepSize > 0.0D) {
            raw = setting.getMin() + Math.round((raw - setting.getMin()) / stepSize) * stepSize;
        }
        setting.set(raw);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (draggingRange != null) {
            applyRange(draggingRange, mx(mouseX));
            return true;
        }
        if (dragging != null) {
            int sliderX = panelX + panelWidth - 10 - VALUE_WIDTH - SLIDER_WIDTH - 5;
            applySlider(dragging, mx(mouseX), sliderX);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggingRange != null) {
            draggingRange = null;
            ConfigManager.markDirty();
            return true;
        }
        if (dragging != null) {
            dragging = null;
            ConfigManager.markDirty();
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
        return scrollBy(amount);
    }

    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        return scrollBy(verticalAmount);
    }

    private boolean scrollBy(double amount) {
        if (amount == 0.0D) {
            return false;
        }
        int visibleRows = Math.max(1, listHeight / ROW_HEIGHT);
        int max = Math.max(0, module.getSettings().size() - visibleRows);
        int direction = amount > 0 ? -1 : 1;
        scroll = Math.max(0, Math.min(max, scroll + direction * Math.max(1, (int) Math.ceil(Math.abs(amount)))));
        return true;
    }

    private void commitNumeric() {
        if (editing instanceof NumberSetting setting) {
            String raw = numericInput.getText().trim();
            if (!raw.isEmpty() && !raw.equals("-") && !raw.equals(".")) {
                try {
                    setting.set(Double.parseDouble(raw));
                } catch (NumberFormatException e) {
                    Notifications.warn(Lang.get("Invalid number", "Некорректное число"));
                }
            }
            ConfigManager.markDirty();
        }
        editing = null;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (listeningKey != null) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_DELETE || keyCode == GLFW.GLFW_KEY_BACKSPACE) {
                listeningKey.setKeyCode(-1);
            } else {
                listeningKey.setKeyCode(keyCode);
            }
            listeningKey = null;
            ConfigManager.markDirty();
            return true;
        }
        if (editing != null) {
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                commitNumeric();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
                editing = null;
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_TAB) {
                commitNumeric();
                return true;
            }
            if (numericInput.keyPressed(keyCode, modifiers)) {
                return true;
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (editing != null && numericInput.charTyped(chr)) {
            return true;
        }
        return super.charTyped(chr, modifiers);
    }

    @Override
    protected void closeScreen() {
        commitNumeric();
        ClientPreferences.get().flush(true);
        super.closeScreen();
    }
}
