package com.necrozd.client.mixin;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.ClientPreferences;
import com.necrozd.client.core.ModuleManager;
import com.necrozd.client.gui.GuiRenderPipeline;
import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ChatScreen;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/**
 * Drag-and-drop for HUD widgets while the vanilla chat screen is open.
 *
 * <p>Behaviour:</p>
 * <ul>
 *     <li>Hovering a HUD widget draws a thin, rounded selection frame.</li>
 *     <li>Pressing LMB on a widget starts a drag; the widget follows the cursor
 *         smoothly and is clamped to the screen bounds.</li>
 *     <li>Releasing LMB commits the new position in RAM; it is persisted on client shutdown.</li>
 *     <li>Clicks that hit a HUD widget are swallowed so the chat text field is
 *         not focused/typed into by accident.</li>
 * </ul>
 */
@Mixin(ChatScreen.class)
public abstract class ChatScreenMixin {

    @Unique
    private String necrozd$draggedId;
    @Unique
    private int necrozd$grabDx;
    @Unique
    private int necrozd$grabDy;
    @Unique
    private boolean necrozd$dragging;
    @Unique
    private boolean necrozd$snapCenterX;
    @Unique
    private boolean necrozd$snapCenterY;

    @Inject(method = "render(Lnet/minecraft/client/gui/DrawContext;IIF)V", at = @At("TAIL"))
    private void necrozd$renderHudEditor(DrawContext context, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null) return;

        ModuleManager.HudBox hovered = necrozd$findHovered(mouseX, mouseY);

        // The widget being dragged is still highlighted even if the cursor
        // outruns it (fast drags).
        ModuleManager.HudBox highlighted = hovered;
        if (necrozd$dragging && necrozd$draggedId != null) {
            ModuleManager.HudBox dragged = necrozd$box(necrozd$draggedId);
            if (dragged != null && dragged.valid) highlighted = dragged;
        }
        if (highlighted != null) {
            necrozd$drawSelection(context, highlighted.x, highlighted.y, highlighted.width, highlighted.height);
        }

        if (client.getWindow() == null) return;
        boolean leftDown = GLFW.glfwGetMouseButton(client.getWindow().getHandle(),
                GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;

        if (necrozd$dragging && necrozd$draggedId != null) {
            ModuleManager.HudBox box = necrozd$box(necrozd$draggedId);

            if (!leftDown) {
                // Release detected without relying on ChatScreen#mouseReleased
                // (that method is inherited from Screen and cannot be mixed in).
                if (box != null && box.valid) {
                    // Commit the logical anchor: box.x/y include the HUD scale
                    // transform, while positions are stored in logical pixels.
                    ClientPreferences.get().setHudPosition(necrozd$draggedId,
                            box.baseX, box.baseY,
                            context.getScaledWindowWidth(), context.getScaledWindowHeight());
                }
                necrozd$dragging = false;
                necrozd$draggedId = null;
                necrozd$grabDx = 0;
                necrozd$grabDy = 0;
                necrozd$snapCenterX = false;
                necrozd$snapCenterY = false;
                return;
            }

            if (box == null || !box.valid) return;

            int screenW = context.getScaledWindowWidth();
            int screenH = context.getScaledWindowHeight();
            int maxX = Math.max(2, screenW - box.width - 2);
            int maxY = Math.max(2, screenH - box.height - 2);
            int newX = clamp(mouseX - necrozd$grabDx, 2, maxX);
            int newY = clamp(mouseY - necrozd$grabDy, 2, maxY);

            // Snap to screen center when close; otherwise align to an 8px grid.
            int centeredX = (screenW - box.width) / 2;
            int centeredY = (screenH - box.height) / 2;
            necrozd$snapCenterX = Math.abs(newX - centeredX) <= 6;
            necrozd$snapCenterY = Math.abs(newY - centeredY) <= 6;
            if (necrozd$snapCenterX) {
                newX = centeredX;
            } else {
                newX = clamp(Math.round(newX / 8f) * 8, 2, maxX);
            }
            if (necrozd$snapCenterY) {
                newY = centeredY;
            } else {
                newY = clamp(Math.round(newY / 8f) * 8, 2, maxY);
            }
            newX = clamp(newX, 2, maxX);
            newY = clamp(newY, 2, maxY);

            // Move immediately so the widget follows the cursor on the next frame.
            ClientPreferences.get().setHudPositionTransient(necrozd$draggedId, newX, newY, screenW, screenH);
            box.baseX = newX;
            box.baseY = newY;
            box.x = newX;
            box.y = newY;
            necrozd$drawSnapGuides(context, screenW, screenH);
        }
    }

    @Inject(method = "mouseClicked(DDI)Z", at = @At("HEAD"), cancellable = true)
    private void necrozd$onMouseClicked(double mouseX, double mouseY, int button, CallbackInfoReturnable<Boolean> cir) {
        // Right click on a HUD widget opens its editor (scale/position/enabled).
        if (button == 1) {
            ModuleManager.HudBox hovered = necrozd$findHovered((int) mouseX, (int) mouseY);
            if (hovered != null && hovered.moduleId != null) {
                MinecraftClient client = MinecraftClient.getInstance();
                if (client != null) {
                    client.setScreen(new com.necrozd.client.gui.HudEditorScreen(hovered.moduleId));
                    cir.setReturnValue(true);
                }
            }
            return;
        }
        if (button != 0) return;
        ModuleManager.HudBox hovered = necrozd$findHovered((int) mouseX, (int) mouseY);
        if (hovered == null) return;

        necrozd$dragging = true;
        necrozd$snapCenterX = false;
        necrozd$snapCenterY = false;
        necrozd$draggedId = hovered.moduleId;
        necrozd$grabDx = (int) mouseX - hovered.x;
        necrozd$grabDy = (int) mouseY - hovered.y;

        // Swallow the click: it must not focus the chat field or place the caret.
        cir.setReturnValue(true);
    }

    @Inject(method = "removed()V", at = @At("HEAD"))
    private void necrozd$onRemoved(CallbackInfo ci) {
        if (necrozd$dragging && necrozd$draggedId != null) {
            ModuleManager.HudBox box = necrozd$box(necrozd$draggedId);
            MinecraftClient client = MinecraftClient.getInstance();
            if (box != null && box.valid && client != null && client.getWindow() != null) {
                ClientPreferences.get().setHudPosition(necrozd$draggedId, box.baseX, box.baseY,
                        client.getWindow().getScaledWidth(), client.getWindow().getScaledHeight());
            }
        }
        necrozd$dragging = false;
        necrozd$draggedId = null;
        necrozd$snapCenterX = false;
        necrozd$snapCenterY = false;
    }

    @Unique
    private static int clamp(int value, int min, int max) {
        return value < min ? min : Math.min(value, max);
    }

    @Unique
    private void necrozd$drawSnapGuides(DrawContext context, int screenW, int screenH) {
        Theme theme = ThemeManager.current();
        int color = GuiRenderPipeline.withAlpha(theme.accentTo, 105);
        if (necrozd$snapCenterX) {
            context.fill(screenW / 2, 0, screenW / 2 + 1, screenH, color);
        }
        if (necrozd$snapCenterY) {
            context.fill(0, screenH / 2, screenW, screenH / 2 + 1, color);
        }
    }

    @Unique
    private ModuleManager.HudBox necrozd$findHovered(int mouseX, int mouseY) {
        // Deterministic priority for overlapping pills: the smallest box wins.
        ModuleManager.HudBox best = null;
        long bestArea = Long.MAX_VALUE;
        for (ModuleManager.HudBox box : necrozd$boxes().values()) {
            if (box == null || !box.valid || box.moduleId == null) continue;
            if (!GuiRenderPipeline.inside(mouseX, mouseY, box.x, box.y, box.width, box.height)) continue;
            long area = (long) Math.max(1, box.width) * Math.max(1, box.height);
            if (area < bestArea) {
                bestArea = area;
                best = box;
            }
        }
        return best;
    }

    @Unique
    private ModuleManager.HudBox necrozd$box(String moduleId) {
        return necrozd$boxes().get(moduleId);
    }

    @Unique
    private static Map<String, ModuleManager.HudBox> necrozd$boxes() {
        return NecrozDLCClient.MODULES.hudBoxesView();
    }

    /**
     * Thin, precise selection frame with subtle corner accents.
     */
    @Unique
    private void necrozd$drawSelection(DrawContext context, int x, int y, int w, int h) {
        Theme theme = ThemeManager.current();
        int color = theme.accentFrom;
        int outline = GuiRenderPipeline.withAlpha(color, 170);

        com.necrozd.client.util.GuiRenderPipeline.roundedOutline(context, x - 1, y - 1, w + 2, h + 2, 4, 1, outline);

        // Soft hover wash inside the frame for feedback without hiding content.
        com.necrozd.client.util.GuiRenderPipeline.roundedOutline(context, x - 3, y - 3, w + 6, h + 6, 6, 1,
                GuiRenderPipeline.withAlpha(color, 40));

        // Corner ticks
        int tick = 5;
        int alpha = 210;
        int c = GuiRenderPipeline.withAlpha(color, alpha);
        com.necrozd.client.util.GuiRenderPipeline.rect(context, x - 1, y - 1, tick, 2, c);
        com.necrozd.client.util.GuiRenderPipeline.rect(context, x - 1, y - 1, 2, tick, c);
        com.necrozd.client.util.GuiRenderPipeline.rect(context, x + w - tick + 1, y - 1, tick, 2, c);
        com.necrozd.client.util.GuiRenderPipeline.rect(context, x + w, y - 1, 2, tick, c);
        com.necrozd.client.util.GuiRenderPipeline.rect(context, x - 1, y + h, tick, 2, c);
        com.necrozd.client.util.GuiRenderPipeline.rect(context, x - 1, y + h - tick + 1, 2, tick, c);
        com.necrozd.client.util.GuiRenderPipeline.rect(context, x + w - tick + 1, y + h, tick, 2, c);
        com.necrozd.client.util.GuiRenderPipeline.rect(context, x + w, y + h - tick + 1, 2, tick, c);
    }
}
