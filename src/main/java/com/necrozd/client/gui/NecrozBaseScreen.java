package com.necrozd.client.gui;

import com.necrozd.client.core.ClientPreferences;
import com.necrozd.client.core.ConfigManager;
import com.necrozd.client.util.Notifications;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Shared chrome: dim layer, GUI scaling, notifications, persistence on close. */
public abstract class NecrozBaseScreen extends Screen {

    protected NecrozBaseScreen(String title) {
        super(Text.literal(title));
    }

    protected final com.necrozd.client.gui.theme.Theme theme() {
        return com.necrozd.client.gui.theme.ThemeManager.current();
    }

    protected final float scale() {
        return (float) ClientPreferences.get().guiScale();
    }

    protected final int viewWidth() {
        return (int) (width / scale());
    }

    protected final int viewHeight() {
        return (int) (height / scale());
    }

    protected final double mx(double mouseX) {
        return mouseX / scale();
    }

    protected final double my(double mouseY) {
        return mouseY / scale();
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        Gui.dim(context, width, height);
        float factor = scale();
        context.getMatrices().push();
        context.getMatrices().scale(factor, factor, 1.0F);
        renderScaled(context, mouseX / factor, mouseY / factor, delta);
        context.getMatrices().pop();
        Notifications.render(context, width, height);
    }

    /** Screens that manage their own transform override render() instead. */
    protected void renderScaled(DrawContext context, double mouseX, double mouseY, float delta) {
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            closeScreen();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    protected void closeScreen() {
        ConfigManager.flush(true);
        ClientPreferences.get().flush(true);
        if (client != null) {
            client.setScreen(null);
        }
    }

    protected void open(Screen screen) {
        ConfigManager.flush(true);
        ClientPreferences.get().flush(true);
        if (client != null) {
            client.setScreen(screen);
        }
    }
}