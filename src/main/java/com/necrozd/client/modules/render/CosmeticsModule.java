package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.gui.Palette;
import com.necrozd.client.social.SocialManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Vec3d;

/** Local 3D cosmetics rendered through Minecraft's buffered world-render pipeline. */
public final class CosmeticsModule extends Module {
    private static volatile boolean active;
    private static volatile String wingStyle = "Demon";
    private static volatile boolean halo = true;
    private static volatile boolean aura = true;
    private static volatile float scale = 0.85F;
    private static volatile boolean friends;
    private static volatile int accent = Palette.ACCENT_TO;
    private static volatile long animationTick;

    private final ModeSetting wings = add(new ModeSetting(
            "wings", "Wings", "Крылья", "Choose the animated wing silhouette.",
            "Выберите форму анимированных крыльев.", 0, "Demon", "Angel", "Cyber", "Off"));
    private final BooleanSetting haloSetting = add(new BooleanSetting(
            "halo", "Halo", "Нимб", "Render a soft accent halo above the head.",
            "Отображать мягко светящийся нимб над головой.", true));
    private final BooleanSetting auraSetting = add(new BooleanSetting(
            "aura", "Aura", "Аура", "Render animated rings around your feet.",
            "Отображать анимированные кольца вокруг ног.", true));
    private final NumberSetting size = add(NumberSetting.ofDouble(
            "size", "Size", "Размер", "Cosmetic scale.", "Масштаб косметики.", 0.85, 0.5, 1.4, 0.05, "x"));
    private final BooleanSetting friendCosmetics = add(new BooleanSetting(
            "friends", "Friends", "Друзья", "Reserve cosmetic visibility for friend-aware rendering.",
            "Включить поддержку косметики для друзей.", false));

    public CosmeticsModule() {
        super("cosmetics", "Cosmetics", "Косметика",
                "Buffered 3D wings, halo and aura in the client's Crimson palette.",
                "Буферные 3D-крылья, нимб и аура в багровой палитре клиента.",
                ModuleCategory.RENDER, false);
    }

    @Override public void onEnable() { sync(); }
    @Override public void onDisable() { active = false; animationTick = 0L; }
    @Override public void onShutdown() { onDisable(); }
    @Override public void onWorldChange() { animationTick = 0L; }

    @Override
    public void onTick(MinecraftClient client) {
        sync();
        if (client == null || client.player == null || client.world == null) active = false;
        else animationTick++;
    }

    private void sync() {
        active = isEnabled();
        wingStyle = wings.get();
        halo = haloSetting.get();
        aura = auraSetting.get();
        scale = (float) size.get();
        friends = friendCosmetics.get();
        accent = Palette.ACCENT_TO;
    }

    public static void clear() { active = false; }

    public static void render(MatrixStack matrices, VertexConsumerProvider consumers,
                              Camera camera, float tickDelta) {
        if (!active || matrices == null || consumers == null || camera == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null || client.world == null) return;
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
        long phase = animationTick;
        renderPlayer(client.player, client.player, camera, tickDelta, entry, lines, phase);
        if (!friends) return;
        for (PlayerEntity player : client.world.getPlayers()) {
            if (player == client.player || player.isRemoved()
                    || !SocialManager.isFriend(player.getGameProfile().getName())) continue;
            renderPlayer(player, client.player, camera, tickDelta, entry, lines, phase);
        }
    }

    private static void renderPlayer(PlayerEntity subject, PlayerEntity localPlayer,
                                     Camera camera, float tickDelta, MatrixStack.Entry entry,
                                     VertexConsumer lines, long phase) {
        Vec3d cam = camera.getPos();
        Vec3d pos = subject.getLerpedPos(tickDelta);
        double x = pos.x - cam.x;
        double y = pos.y - cam.y;
        double z = pos.z - cam.z;
        double s = scale;
        if (!WorldRenderUtil.isVisible(pos.x - 1.4D*s, pos.y - 0.2D,
                pos.z - 0.8D*s, pos.x + 1.4D*s,
                pos.y + 2.8D*s, pos.z + 0.8D*s)) return;

        double flap = Math.sin(phase / 18.6D) * 0.12D;
        if (subject.isGliding()) flap += 0.32D;
        else if (!subject.isOnGround()) flap += 0.12D;
        else if (subject.forwardSpeed > 0.05F) flap += 0.08D;

        if (!"Off".equals(wingStyle)) {
            drawWing(entry, lines, x, y, z, -1.0D, flap, s, wingStyle, phase);
            drawWing(entry, lines, x, y, z, 1.0D, flap, s, wingStyle, phase);
        }
        if (halo) drawHalo(entry, lines, x, y + subject.getHeight() + 0.16D, z, s, phase);
        if (aura) drawAura(entry, lines, x, y + 0.06D, z, s, phase);
    }

    private static void drawWing(MatrixStack.Entry entry, VertexConsumer out, double x, double y, double z,
                                 double side, double flap, double s, String style, long now) {
        double rootX = x + side * 0.12D*s;
        double rootY = y + 1.25D*s;
        double rootZ = z + 0.18D*s;
        double tipX = x + side * (style.equals("Cyber") ? 1.18D : 1.02D)*s;
        double tipY = y + (style.equals("Angel") ? 2.20D : 2.00D)*s;
        double tipZ = z + (flap + (style.equals("Demon") ? 0.10D : 0.0D))*s;
        double midX = x + side * 0.70D*s;
        double midY = y + (style.equals("Angel") ? 1.78D : 1.62D)*s;
        double midZ = z - 0.06D*s;
        double backZ = z + 0.26D*s;
        int color = style.equals("Angel") ? 0xFFFFD8EA : style.equals("Cyber") ? 0xFF66E6F2 : accent;
        WorldRenderUtil.glowLine(entry, out, rootX, rootY, rootZ, midX, midY, midZ, color, 0.9F);
        WorldRenderUtil.glowLine(entry, out, midX, midY, midZ, tipX, tipY, tipZ, color, 0.9F);
        WorldRenderUtil.line(entry, out, tipX, tipY, tipZ, x + side*0.68D*s, y + 0.88D*s, backZ, color, 0.72F);
        WorldRenderUtil.line(entry, out, x + side*0.68D*s, y + 0.88D*s, backZ, rootX, rootY, rootZ, color, 0.72F);
        if (style.equals("Cyber")) {
            WorldRenderUtil.glowLine(entry, out, midX, midY, midZ, x + side*0.72D*s, y + 1.12D*s, z + 0.30D*s,
                    0xFF9AF7FF, 0.75F);
            WorldRenderUtil.line(entry, out, tipX, tipY, tipZ, x + side*0.42D*s, y + 1.35D*s, z + 0.28D*s,
                    0xFF9AF7FF, 0.75F);
        } else {
            for (int feather = 1; feather <= 3; feather++) {
                double f = feather * 0.22D;
                WorldRenderUtil.line(entry, out, midX, midY, midZ,
                        x + side*(0.95D-f)*s, y + (1.55D-feather*0.19D)*s, z + 0.22D*s,
                        color, 0.62F);
            }
        }
    }

    private static void drawHalo(MatrixStack.Entry entry, VertexConsumer out,
                                 double x, double y, double z, double s, long now) {
        double pulse = 0.92D + Math.sin(now / 420.0D) * 0.06D;
        double radius = 0.31D*s*pulse;
        for (int i = 0; i < 32; i++) {
            double a1 = i * Math.PI * 2.0D / 32.0D;
            double a2 = (i+1) * Math.PI * 2.0D / 32.0D;
            WorldRenderUtil.glowLine(entry, out,
                    x + Math.cos(a1)*radius, y, z + Math.sin(a1)*radius,
                    x + Math.cos(a2)*radius, y, z + Math.sin(a2)*radius, 0xFFFFD6E4, 0.78F);
        }
    }

    private static void drawAura(MatrixStack.Entry entry, VertexConsumer out,
                                 double x, double y, double z, double s, long now) {
        double phase = now / 850.0D;
        for (int ring = 0; ring < 2; ring++) {
            double radius = (0.56D + ring*0.16D)*s;
            double height = y + ring*0.12D + Math.sin(phase + ring)*0.07D;
            for (int i = 0; i < 40; i++) {
                double a1 = phase + i * Math.PI * 2.0D / 40.0D;
                double a2 = phase + (i+1) * Math.PI * 2.0D / 40.0D;
                WorldRenderUtil.line(entry, out,
                        x + Math.cos(a1)*radius, height, z + Math.sin(a1)*radius,
                        x + Math.cos(a2)*radius, height, z + Math.sin(a2)*radius,
                        ring == 0 ? accent : 0xFFFF7CA8, 0.48F);
            }
        }
    }
}
