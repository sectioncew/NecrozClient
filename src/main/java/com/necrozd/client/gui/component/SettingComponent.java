package com.necrozd.client.gui.component;

import com.necrozd.client.core.Setting;
import net.minecraft.client.gui.DrawContext;

/** Base for inline setting controls rendered under an expanded module row. */
public abstract class SettingComponent {

    protected final Setting setting;

    protected SettingComponent(Setting setting) {
        this.setting = setting;
    }

    public Setting setting() {
        return setting;
    }

    public abstract int height();

    public abstract void render(DrawContext context, int x, int y, int width,
                                double mouseX, double mouseY, float delta, float alpha);

    public boolean mouseClicked(int x, int y, int width, double mouseX, double mouseY, int button) {
        return false;
    }

    public boolean mouseDragged(int x, int y, int width, double mouseX, double mouseY) {
        return false;
    }

    public boolean mouseReleased() {
        return false;
    }
}