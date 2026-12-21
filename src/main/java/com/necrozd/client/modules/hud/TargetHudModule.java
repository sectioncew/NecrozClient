package com.necrozd.client.modules.hud;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.ClientPreferences;
import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.gui.theme.Theme;
import com.necrozd.client.gui.theme.ThemeManager;
import com.necrozd.client.util.Animation;
import com.necrozd.client.util.Easing;
import com.necrozd.client.util.HudDraw;
import com.necrozd.client.util.RenderUtil;
import com.necrozd.client.util.TargetTracker;
import com.necrozd.client.util.ScoreboardHealth;
import com.necrozd.client.social.SocialManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/**
 * Target HUD card. The layout is measured from its actual contents, so long
 * names, effects, absorption and armor never spill outside the panel.
 */
public final class TargetHudModule extends Module {

    private final BooleanSetting showArmor = add(new BooleanSetting(
            "show_armor", "Show Armor", "Показывать броню",
            "Show armor durability bar", "Показывать полоску прочности брони", true));

    private final BooleanSetting showEffects = add(new BooleanSetting(
            "show_effects", "Show Effects", "Эффекты зелий",
            "Show active potion effect indicators", "Показывать индикаторы активных эффектов", true));

    private final BooleanSetting scoreboardHp = add(new BooleanSetting(
            "scoreboard_hp", "Scoreboard HP", "Здоровье из табло",
            "Prefer the network scoreboard below-name health value for players.",
            "Использовать сетевое значение здоровья из табло под именем игрока.", true));

    private final BooleanSetting showAbsorption = add(new BooleanSetting(
            "show_absorption", "Show Absorption", "Поглощение",
            "Show absorption hearts", "Показывать сердечки поглощения", true));

    private final BooleanSetting animate = add(new BooleanSetting(
            "animate", "Animate", "Анимация",
            "Smooth appear/slide animation", "Плавное появление и уход", true));

    private final KeySetting key = add(new KeySetting(
            "key", "Toggle Key", "Клавиша переключения",
            "Key to toggle this module.", "Клавиша для переключения модуля.",
            GLFW.GLFW_KEY_F9
    ));

    private final Animation appearAnim = new Animation(0f, 1f, 210L, Easing::easeOutCubic);
    private final Animation slideAnim = new Animation(0f, 1f, 190L, Easing::easeOutCubic);

    private LivingEntity lastTarget;
    private float displayedHealth = 1f;
    private float delayedDamageHealth = 1f;
    private float displayedAbsorption = 0f;
    private int lastTargetHash;
    private long lastFrameNs;
    private final StatusEffectInstance[] effectScratch = new StatusEffectInstance[6];

    public TargetHudModule() {
        super("target_hud", "Target HUD", "Target HUD",
                "Premium target info with animations, absorption and effects.",
                "Премиальная информация о цели с анимациями, поглощением и эффектами.",
                ModuleCategory.HUD, true);
    }

    @Override
    public void onRender(DrawContext ctx, RenderTickCounter tick) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) {
            resetTargetState();
            return;
        }

        boolean preview = mc.currentScreen instanceof ChatScreen;
        LivingEntity target = preview ? mc.player : resolveTarget(mc);
        if (target == null || !target.isAlive()) {
            resetTargetState();
            return;
        }

        long nowNs = System.nanoTime();
        float delta = lastFrameNs == 0L ? 0.016f
                : Math.min(0.1f, (nowNs - lastFrameNs) / 1_000_000_000.0f);
        lastFrameNs = nowNs;

        float scoreboardHealth = !preview && scoreboardHp.get() && target instanceof PlayerEntity player
                ? ScoreboardHealth.read(player) : Float.NaN;
        float healthValue = Float.isFinite(scoreboardHealth) ? scoreboardHealth : target.getHealth();
        float hpPct = preview ? 0.78f
                : MathHelper.clamp(healthValue / Math.max(1f, target.getMaxHealth()), 0f, 1f);
        float absorptionPct = preview ? 0f
                : MathHelper.clamp(target.getAbsorptionAmount() / 20f, 0f, 1f);

        int hash = System.identityHashCode(target);
        if (hash != lastTargetHash) {
            lastTargetHash = hash;
            lastTarget = target;
            displayedHealth = hpPct;
            delayedDamageHealth = hpPct;
            displayedAbsorption = 0f;
            if (animate.get()) {
                appearAnim.start();
                slideAnim.start();
            } else {
                appearAnim.resetTo(1f);
                slideAnim.resetTo(1f);
            }
        }

        if (hpPct < displayedHealth) {
            delayedDamageHealth = Math.max(delayedDamageHealth, displayedHealth);
        }
        displayedHealth = Easing.smoothApproach(displayedHealth, hpPct, delta * 12f);
        delayedDamageHealth = Easing.smoothApproach(delayedDamageHealth, hpPct, delta * 2.4f);
        displayedAbsorption = Easing.smoothApproach(displayedAbsorption, absorptionPct, delta * 9f);

        float eased = animate.get() ? appearAnim.tick() : 1f;
        float slide = animate.get() ? slideAnim.tick() : 1f;
        int alpha = Math.round(255 * Easing.clamp01(eased));
        if (alpha <= 2) return;

        Theme theme = ThemeManager.current();
        int screenW = ctx.getScaledWindowWidth();
        int screenH = ctx.getScaledWindowHeight();

        int effectCount = 0;
        if (!preview && showEffects.get() && target instanceof PlayerEntity player) {
            for (StatusEffectInstance effect : player.getStatusEffects()) {
                if (effectCount < effectScratch.length) effectScratch[effectCount] = effect;
                effectCount++;
            }
        }

        int armorCount = 0;
        int armorDurability = 0;
        int armorMax = 0;
        if (showArmor.get() && target instanceof PlayerEntity player) {
            for (ItemStack stack : player.getArmorItems()) {
                if (stack.isEmpty() || stack.getMaxDamage() <= 0) continue;
                armorCount++;
                armorDurability += Math.max(0, stack.getMaxDamage() - stack.getDamage());
                armorMax += stack.getMaxDamage();
            }
        }
        float armorPct = armorMax <= 0 ? 0f : MathHelper.clamp(armorDurability / (float) armorMax, 0f, 1f);

        boolean friendTarget = !preview && target instanceof PlayerEntity player
                && SocialManager.isFriend(player.getGameProfile().getName());
        boolean invisibleTarget = !preview && target instanceof PlayerEntity player && player.isInvisible();
        String rawName = preview ? "Target Preview"
                : friendTarget ? "♥ " + target.getName().getString() : target.getName().getString();
        if (invisibleTarget) rawName += " [INVIS]";
        String distance = preview ? "4.2m" : String.format(Locale.ROOT, "%.1fm", mc.player.distanceTo(target));
        int distanceWidth = HudDraw.textWidth(distance);

        int maxPanelW = Math.max(1, Math.min(252, screenW - 8));
        int panelW = Math.min(maxPanelW,
                Math.max(190, HudDraw.textWidth(rawName) + distanceWidth + 82));
        int contentW = panelW - 20;
        int detailW = Math.max(20, contentW - 50);
        String name = HudDraw.trim(rawName, Math.max(18, detailW - distanceWidth - 8));

        int maxDots = Math.min(effectScratch.length, effectCount);
        int dotsWidth = maxDots == 0 ? 0 : maxDots * 6 + (maxDots - 1) * 3;
        while (maxDots > 0 && dotsWidth > contentW - 18) {
            maxDots--;
            dotsWidth = maxDots == 0 ? 0 : maxDots * 6 + (maxDots - 1) * 3;
        }
        int extraEffects = effectCount - maxDots;

        boolean hasAbsorption = showAbsorption.get() && target.getAbsorptionAmount() > 0.01f;
        int effectsHeight = maxDots > 0 ? 11 : 0;
        int absorptionHeight = hasAbsorption ? 5 : 0;
        int armorHeight = armorCount > 0 ? 13 : 0;
        int panelH = 8 + 34 + 4 + effectsHeight + absorptionHeight + armorHeight + 8;
        panelH = Math.max(50, panelH);

        ClientPreferences prefs = ClientPreferences.get();
        int defaultX = screenW / 2 - panelW / 2;
        int defaultY = screenH - 38 - panelH;
        int maxX = Math.max(0, screenW - panelW);
        int maxY = Math.max(0, screenH - panelH);
        int anchorX = MathHelper.clamp(prefs.hudX("target_hud", defaultX, screenW, panelW), 0, maxX);
        int y = MathHelper.clamp(prefs.hudY("target_hud", defaultY, screenH, panelH), 0, maxY);
        int x = MathHelper.clamp(anchorX + Math.round((1f - Easing.clamp01(slide)) * 18f), 0, maxX);

        // Capture the stable, on-screen anchor rather than the transient slide position.
        HudDraw.captureWidget(anchorX, y, panelW, panelH);
        RenderUtil.roundedRect(ctx, x, y, panelW, panelH, 8,
                HudDraw.alpha(theme.panelBg, Math.round(alpha * 0.86f)));
        RenderUtil.roundedOutline(ctx, x, y, panelW, panelH, 8, 1,
                HudDraw.alpha(0xFFFFFFFF, Math.round(alpha * 0.12f)));
        RenderUtil.roundedRect(ctx, x + 1, y + 7, 2, panelH - 14, 1,
                HudDraw.alpha(theme.accentTo, Math.round(alpha * 0.9f)));

        int innerX = x + 10;
        int innerY = y + 8;
        drawAvatar(ctx, target, innerX, innerY, theme, alpha);
        ItemStack heldItem = target.getMainHandStack();
        if (!heldItem.isEmpty()) ctx.drawItem(heldItem, x + panelW - 22, y + 8);
        ItemStack offhandItem = target.getOffHandStack();
        if (!offhandItem.isEmpty()) ctx.drawItem(offhandItem, x + panelW - 22, y + 25);

        int detailX = innerX + 32;
        int nameColor = friendTarget ? 0xFF58E6A5 : theme.text;
        HudDraw.text(ctx, name, detailX, innerY + 1,
                HudDraw.alpha(nameColor, alpha), true);
        HudDraw.text(ctx, distance, detailX + detailW - distanceWidth, innerY + 1,
                HudDraw.alpha(theme.textDim, alpha), true);

        int barY = innerY + 15;
        int barW = detailW;
        int barH = 5;
        RenderUtil.roundedRect(ctx, detailX, barY, barW, barH, 2,
                HudDraw.alpha(theme.border, Math.round(alpha * 0.7f)));
        int delayedFill = Math.round(barW * Easing.clamp01(delayedDamageHealth));
        int filled = Math.round(barW * Easing.clamp01(displayedHealth));
        if (delayedFill > filled) {
            RenderUtil.roundedRect(ctx, detailX + filled, barY, delayedFill - filled, barH, 2,
                    HudDraw.alpha(0xFFF87171, Math.round(alpha * 0.46f)));
        }
        if (filled > 0) {
            RenderUtil.roundedRectGradient(ctx, detailX, barY, filled, barH, 2,
                    HudDraw.alpha(0xFFF87171, alpha),
                    HudDraw.alpha(Easing.mixColor(0xFFFACC15, 0xFF4ADE80, displayedHealth), alpha));
        }
        String healthText = preview ? "20 / 20 HP" : String.format(Locale.ROOT, "%.0f / %.0f HP",
                Math.ceil(healthValue), Math.round(target.getMaxHealth()));
        int healthWidth = HudDraw.textWidth(healthText);
        HudDraw.text(ctx, healthText, detailX + detailW - healthWidth, barY + 7,
                HudDraw.alpha(theme.textDim, alpha), false);

        innerY += 38;
        if (maxDots > 0) {
            for (int i = 0; i < maxDots; i++) {
                StatusEffectInstance effect = effectScratch[i];
                int color = effect.getEffectType().value().getColor();
                if ((color & 0xFFFFFF) == 0) color = theme.accentFrom;
                int dotX = innerX + i * 9;
                RenderUtil.roundedRect(ctx, dotX, innerY, 6, 6, 2,
                        HudDraw.alpha(0xFF000000 | (color & 0xFFFFFF), alpha));
                RenderUtil.roundedOutline(ctx, dotX, innerY, 6, 6, 2, 1,
                        HudDraw.alpha(0xFFFFFFFF, Math.round(alpha * 0.28f)));
            }
            if (extraEffects > 0) {
                HudDraw.text(ctx, "+" + extraEffects, innerX + dotsWidth + 4, innerY - 1,
                        HudDraw.alpha(theme.textFaint, alpha), false);
            }
            innerY += 11;
        }

        if (hasAbsorption) {
            int absorptionW = Math.round(contentW * Easing.clamp01(displayedAbsorption));
            RenderUtil.roundedRect(ctx, innerX, innerY, contentW, 3, 1,
                    HudDraw.alpha(theme.border, Math.round(alpha * 0.58f)));
            if (absorptionW > 0) {
                RenderUtil.roundedRect(ctx, innerX, innerY, absorptionW, 3, 1,
                        HudDraw.alpha(0xFFFFB800, alpha));
            }
            innerY += 5;
        }

        if (armorCount > 0) {
            String armorText = "ARMOR  " + Math.round(armorPct * 100f) + "%";
            int armorTextW = HudDraw.textWidth(armorText);
            HudDraw.text(ctx, armorText, innerX, innerY + 2,
                    HudDraw.alpha(theme.textDim, alpha), false);
            int armorBarX = innerX + armorTextW + 6;
            int armorBarW = Math.max(0, contentW - armorTextW - 6);
            if (armorBarW > 2) {
                RenderUtil.roundedRect(ctx, armorBarX, innerY + 4, armorBarW, 4, 2,
                        HudDraw.alpha(theme.border, Math.round(alpha * 0.5f)));
                int fill = Math.round(armorBarW * armorPct);
                if (fill > 0) {
                    RenderUtil.roundedRect(ctx, armorBarX, innerY + 4, fill, 4, 2,
                            HudDraw.alpha(Easing.mixColor(theme.accentFrom, theme.accentTo, armorPct), alpha));
                }
            }
        }
    }

    private void drawAvatar(DrawContext ctx, LivingEntity target, int x, int y, Theme theme, int alpha) {
        int size = 24;
        RenderUtil.shadow(ctx, x, y, size, size, 5, 3,
                HudDraw.alpha(0xFF000000, Math.round(alpha * 0.3f)));
        RenderUtil.roundedRectGradient(ctx, x, y, size, size, 5,
                HudDraw.alpha(theme.accentFrom, alpha), HudDraw.alpha(theme.accentTo, alpha));

        if (target instanceof AbstractClientPlayerEntity player) {
            PlayerSkinDrawer.draw(ctx, player.getSkinTextures(), x, y, size);
        } else {
            String initials = target.getName().getString();
            initials = initials.isEmpty() ? "N" : initials.substring(0, 1).toUpperCase(Locale.ROOT);
            int textX = x + (size - HudDraw.textWidth(initials)) / 2;
            int textY = y + (size - HudDraw.textHeight()) / 2;
            HudDraw.text(ctx, initials, textX, textY, HudDraw.alpha(0xFFFFFFFF, alpha), true);
        }
        RenderUtil.roundedOutline(ctx, x, y, size, size, 5, 1,
                HudDraw.alpha(0xFFFFFFFF, Math.round(alpha * 0.34f)));
    }

    private void resetTargetState() {
        lastTarget = null;
        lastTargetHash = 0;
        delayedDamageHealth = 1f;
        appearAnim.stop();
        slideAnim.stop();
        lastFrameNs = 0L;
    }

    private LivingEntity resolveTarget(MinecraftClient mc) {
        LivingEntity tracked = TargetTracker.get();
        if (tracked != null && tracked.isAlive()) return tracked;

        var looked = mc.targetedEntity;
        if (looked instanceof LivingEntity living && living.isAlive()) return living;
        return null;
    }

    @Override
    public void onDisable() {
        resetTargetState();
        displayedHealth = 1.0F;
        displayedAbsorption = 0.0F;
        java.util.Arrays.fill(effectScratch, null);
    }

    @Override
    public String getDisplayInfo() {
        return lastTarget != null
                ? String.format(Locale.ROOT, "%.0f HP", lastTarget.getHealth())
                : "";
    }
}
