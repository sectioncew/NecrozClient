package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.modules.render.HitColorModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import com.necrozd.client.social.SocialManager;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class EspModule extends Module {

    public static volatile boolean enabled = false;
    public static volatile boolean showPlayers = false;
    public static volatile boolean showMonsters = false;
    public static volatile boolean showAnimals = false;
    public static volatile float lineWidth = 1.5F;
    private static volatile float boxSize = 0.06F;
    private static volatile float animationSpeed = 1.0F;
    private static volatile boolean useThemeColors = true;
    private static volatile float opacity = 0.85F;
    private static volatile boolean showHealthBar = true;
    private static volatile int outlineMode;
    private static volatile boolean showFriends = true, showEnemies = true, chamsEnabled;
    private static volatile int friendColor = 0xFF58E6A5, enemyColor = 0xFFFF6B6B;
    private static volatile float maxDistance = 128.0F;
    private static volatile int entityLimit = 128;

    private final BooleanSetting players = add(new BooleanSetting(
            "players", "Players", "Игроки",
            "Highlight player entities.", "Подсвечивать игроков.", false));
    private final BooleanSetting monsters = add(new BooleanSetting(
            "monsters", "Monsters", "Монстры",
            "Highlight hostile mobs.", "Подсвечивать враждебных мобов.", true));
    private final BooleanSetting animals = add(new BooleanSetting(
            "animals", "Animals", "Животные",
            "Highlight passive mobs.", "Подсвечивать мирных мобов.", false));
    private final NumberSetting width = add(NumberSetting.ofDouble(
            "line_width", "Line width", "Толщина линии",
            "Thickness of the outline in pixels.",
            "Толщина контура в пикселях.",
            1.5, 0.5, 5.0, 0.1, "px"));
    private final NumberSetting boxSizeSetting = add(NumberSetting.ofDouble(
            "box_size", "Box Size", "Размер контура",
            "Adds a little breathing room around entity boxes.",
            "Добавляет небольшой отступ вокруг рамки сущности.",
            0.06, 0.0, 0.4, 0.02, "m"));
    private final NumberSetting speedSetting = add(NumberSetting.ofDouble(
            "animation_speed", "Animation Speed", "Скорость анимации",
            "Controls the outline pulse speed.", "Скорость пульсации контура.",
            1.0, 0.2, 2.5, 0.1, "x"));
    private final BooleanSetting themeColors = add(new BooleanSetting(
            "theme_colors", "Theme Colors", "Цвета темы",
            "Use the active client theme accents.", "Использовать акцентные цвета темы.", true));
    private final NumberSetting opacitySetting = add(NumberSetting.ofInt(
            "opacity", "Opacity", "Прозрачность",
            "Opacity of ESP outlines.", "Прозрачность контуров ESP.", 85, 10, 100, "%"));
    private final BooleanSetting healthBar = add(new BooleanSetting(
            "health_bar", "Health Bar", "Полоска здоровья",
            "Draw the target health beside its box.", "Рисовать здоровье цели рядом с рамкой.", true));
    private final BooleanSetting friendMask = add(new BooleanSetting("friend_mask", "Show Friends", "Показывать друзей", "Render friends with their own ESP color.", "Рисовать друзей отдельным цветом ESP.", true));
    private final BooleanSetting enemyMask = add(new BooleanSetting("enemy_mask", "Show Enemies", "Показывать врагов", "Render non-friend players with their own ESP color.", "Рисовать игроков не из списка друзей отдельным цветом.", true));
    private final NumberSetting friendRed = add(NumberSetting.ofInt("friend_red", "Friend Red", "Друг красный", "Friend color red channel.", "Красный канал цвета друга.", 88, 0, 255, ""));
    private final NumberSetting friendGreen = add(NumberSetting.ofInt("friend_green", "Friend Green", "Друг зелёный", "Friend color green channel.", "Зелёный канал цвета друга.", 230, 0, 255, ""));
    private final NumberSetting friendBlue = add(NumberSetting.ofInt("friend_blue", "Friend Blue", "Друг синий", "Friend color blue channel.", "Синий канал цвета друга.", 165, 0, 255, ""));
    private final NumberSetting enemyRed = add(NumberSetting.ofInt("enemy_red", "Enemy Red", "Враг красный", "Enemy color red channel.", "Красный канал цвета врага.", 255, 0, 255, ""));
    private final NumberSetting enemyGreen = add(NumberSetting.ofInt("enemy_green", "Enemy Green", "Враг зелёный", "Enemy color green channel.", "Зелёный канал цвета врага.", 107, 0, 255, ""));
    private final NumberSetting enemyBlue = add(NumberSetting.ofInt("enemy_blue", "Enemy Blue", "Враг синий", "Enemy color blue channel.", "Синий канал цвета врага.", 107, 0, 255, ""));
    private final NumberSetting maxDistanceSetting = add(NumberSetting.ofInt("max_distance", "Max Distance", "Макс. дистанция", "Maximum ESP distance.", "Максимальная дистанция ESP.", 128, 16, 256, "m"));
    private final NumberSetting entityLimitSetting = add(NumberSetting.ofInt("entity_limit", "Entity Limit", "Лимит сущностей", "Maximum entities processed per frame.", "Максимум сущностей за кадр.", 128, 16, 256, ""));
    private final BooleanSetting chamsPass = add(new BooleanSetting("chams_pass", "Chams Pass", "Chams-проход", "Use the existing depth-safe WallhackRenderer model pass.", "Использовать существующий проход моделей WallhackRenderer.", false));
    private final ModeSetting outlineStyle = add(new ModeSetting(
            "outline_style", "Outline Style", "Стиль контура",
            "Classic, layered glow, or corner brackets.",
            "Классический контур, многослойное свечение или угловые скобки.",
            1, "Classic", "Glow", "Corners"));

    public EspModule() {
        super("esp", "ESP", "ESP",
                "Draws wireframe boxes around streamed entities.",
                "Рисует контуры вокруг загруженных сущностей.",
                ModuleCategory.RENDER, false);
        // Construct this group before ConfigManager.load() so its settings persist normally.
    }

    @Override
    public void onEnable() {
        sync();
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (isEnabled()) sync();
    }

    @Override
    public void onDisable() {
        enabled = false;
        chamsEnabled = false;
        WallhackModule.setEspRequested(false);
    }

    @Override public void onShutdown() { onDisable(); }
    @Override public void onWorldChange() { WallhackModule.setEspRequested(false); }

    private void sync() {
        enabled = true;
        showPlayers = players.get();
        showMonsters = monsters.get();
        showAnimals = animals.get();
        lineWidth = (float) width.get();
        boxSize = (float) boxSizeSetting.get();
        animationSpeed = (float) speedSetting.get();
        useThemeColors = themeColors.get();
        opacity = (float) opacitySetting.get() / 100.0F;
        showHealthBar = healthBar.get();
        outlineMode = outlineStyle.getIndex();
        showFriends = friendMask.get();
        showEnemies = enemyMask.get();
        friendColor = 0xFF000000 | (friendRed.getInt() << 16) | (friendGreen.getInt() << 8) | friendBlue.getInt();
        enemyColor = 0xFF000000 | (enemyRed.getInt() << 16) | (enemyGreen.getInt() << 8) | enemyBlue.getInt();
        maxDistance = (float) maxDistanceSetting.get();
        entityLimit = entityLimitSetting.getInt();
        chamsEnabled = chamsPass.get();
        WallhackModule.setEspRequested(chamsEnabled);
    }

    public static void render(MatrixStack matrices, VertexConsumerProvider consumers, Camera camera, float tickDelta) {
        if (!enabled || matrices == null || consumers == null || camera == null) return;
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null) return;

        Vec3d camPos = camera.getPos();
        MatrixStack.Entry entry = matrices.peek();
        VertexConsumer lines = consumers.getBuffer(RenderLayer.getLines());
        float pulse = 0.82F + 0.18F * (float) Math.sin(System.currentTimeMillis() / (520.0D / animationSpeed));

        int processedEntities = 0;
        double maxDistanceSquared = maxDistance * maxDistance;
        for (Entity entity : client.world.getEntities()) {
            if (processedEntities >= entityLimit) break;
            if (entity == null || entity == client.player || !entity.isAlive()) continue;
            if (entity.squaredDistanceTo(client.player) > maxDistanceSquared) continue;
            boolean friend = entity instanceof PlayerEntity player
                    && SocialManager.isFriend(player.getGameProfile().getName());
            if (entity instanceof PlayerEntity && (friend ? !showFriends : !showEnemies)) continue;
            processedEntities++;
            double entityX = entity.getX();
            double entityY = entity.getY();
            double entityZ = entity.getZ();
            double halfWidth = entity.getWidth() * 0.5D;
            double entityHeight = entity.getHeight();
            if (!WorldRenderUtil.isVisible(entityX - halfWidth, entityY, entityZ - halfWidth,
                    entityX + halfWidth, entityY + entityHeight, entityZ + halfWidth)) continue;
            float colorT = colorPosition(entity);
            if (colorT < 0.0F) continue;
            int color = entity instanceof PlayerEntity ? (friend ? friendColor : enemyColor)
                    : useThemeColors ? WorldRenderUtil.themeColor(colorT) : pickColor(entity);
            color = HitColorModule.apply(entity, color);
            double offsetX = MathHelper.lerp(tickDelta, entity.lastRenderX, entityX) - entityX;
            double offsetY = MathHelper.lerp(tickDelta, entity.lastRenderY, entityY) - entityY;
            double offsetZ = MathHelper.lerp(tickDelta, entity.lastRenderZ, entityZ) - entityZ;
            double x1 = entityX - halfWidth - boxSize + offsetX - camPos.x;
            double y1 = entityY - boxSize + offsetY - camPos.y;
            double z1 = entityZ - halfWidth - boxSize + offsetZ - camPos.z;
            double x2 = entityX + halfWidth + boxSize + offsetX - camPos.x;
            double y2 = entityY + entityHeight + boxSize + offsetY - camPos.y;
            double z2 = entityZ + halfWidth + boxSize + offsetZ - camPos.z;

            float colorAlpha = ((color >>> 24) & 0xFF) / 255.0F;
            float alpha = colorAlpha * pulse * opacity;
            if (alpha <= 0.001F) continue;
            float red = ((color >>> 16) & 0xFF) / 255.0F;
            float green = ((color >>> 8) & 0xFF) / 255.0F;
            float blue = (color & 0xFF) / 255.0F;
            if (outlineMode == 2) {
                drawCornerBox(matrices, lines, x1, y1, z1, x2, y2, z2,
                        red, green, blue, alpha);
            } else {
                if (outlineMode == 1) {
                    drawWireBox(matrices, lines, x1, y1, z1, x2, y2, z2,
                            red, green, blue, alpha * 0.10F);
                    drawWireBox(matrices, lines, x1, y1, z1, x2, y2, z2,
                            red, green, blue, alpha * 0.30F);
                }
                drawWireBox(matrices, lines, x1, y1, z1, x2, y2, z2,
                        red, green, blue, alpha);
            }
            if (showHealthBar && entity instanceof LivingEntity living) {
                float health = MathHelper.clamp(living.getHealth() / Math.max(1.0F, living.getMaxHealth()), 0.0F, 1.0F);
                float barX = (float) (x1 - 0.045D);
                line(entry, lines, barX, (float) y1, (float) z1, barX, (float) y2, (float) z1,
                        0.05F, 0.05F, 0.05F, alpha);
                line(entry, lines, barX, (float) y1, (float) z1,
                        barX, (float) (y1 + (y2 - y1) * health), (float) z1,
                        1.0F - health, health, 0.12F, alpha);
            }
        }
    }

    private static float colorPosition(Entity entity) {
        if (entity instanceof PlayerEntity) return showPlayers ? 0.78F : -1.0F;
        if (entity instanceof HostileEntity) return showMonsters ? 0.12F : -1.0F;
        if (entity instanceof PassiveEntity) return showAnimals ? 0.92F : -1.0F;
        if (entity instanceof LivingEntity) return showMonsters ? 0.48F : -1.0F;
        return -1.0F;
    }

    private static int pickColor(Entity entity) {
        if (entity instanceof PlayerEntity) return 0xFFFF6B6B;
        if (entity instanceof HostileEntity) return 0xFFFF4D4D;
        if (entity instanceof PassiveEntity) return 0xFF4ADE80;
        return 0xFFFBBF24;
    }

    private static void drawCornerBox(MatrixStack matrices, VertexConsumer lines,
                                       double x1, double y1, double z1, double x2, double y2, double z2,
                                       float r, float g, float b, float a) {
        MatrixStack.Entry entry = matrices.peek();
        double sx = (x2 - x1) * 0.27D;
        double sy = (y2 - y1) * 0.22D;
        double sz = (z2 - z1) * 0.27D;
        for (int ix = 0; ix < 2; ix++) {
            double x = ix == 0 ? x1 : x2;
            double dx = ix == 0 ? sx : -sx;
            for (int iz = 0; iz < 2; iz++) {
                double z = iz == 0 ? z1 : z2;
                double dz = iz == 0 ? sz : -sz;
                line(entry, lines, x, y1, z, x + dx, y1, z, r, g, b, a);
                line(entry, lines, x, y1, z, x, y1, z + dz, r, g, b, a);
                line(entry, lines, x, y2, z, x + dx, y2, z, r, g, b, a);
                line(entry, lines, x, y2, z, x, y2, z + dz, r, g, b, a);
            }
        }
        for (int ix = 0; ix < 2; ix++) {
            double x = ix == 0 ? x1 : x2;
            for (int iz = 0; iz < 2; iz++) {
                double z = iz == 0 ? z1 : z2;
                line(entry, lines, x, y1, z, x, y1 + sy, z, r, g, b, a * 0.72F);
                line(entry, lines, x, y2, z, x, y2 - sy, z, r, g, b, a * 0.72F);
            }
        }
    }

    public static void drawWireBox(MatrixStack matrices, VertexConsumer lines,
                                    double x1, double y1, double z1,
                                    double x2, double y2, double z2,
                                    float r, float g, float b, float a) {
        MatrixStack.Entry entry = matrices.peek();
        line(entry, lines, x1, y1, z1, x2, y1, z1, r, g, b, a);
        line(entry, lines, x2, y1, z1, x2, y1, z2, r, g, b, a);
        line(entry, lines, x2, y1, z2, x1, y1, z2, r, g, b, a);
        line(entry, lines, x1, y1, z2, x1, y1, z1, r, g, b, a);

        line(entry, lines, x1, y2, z1, x2, y2, z1, r, g, b, a);
        line(entry, lines, x2, y2, z1, x2, y2, z2, r, g, b, a);
        line(entry, lines, x2, y2, z2, x1, y2, z2, r, g, b, a);
        line(entry, lines, x1, y2, z2, x1, y2, z1, r, g, b, a);

        line(entry, lines, x1, y1, z1, x1, y2, z1, r, g, b, a);
        line(entry, lines, x2, y1, z1, x2, y2, z1, r, g, b, a);
        line(entry, lines, x2, y1, z2, x2, y2, z2, r, g, b, a);
        line(entry, lines, x1, y1, z2, x1, y2, z2, r, g, b, a);
    }

    private static void line(MatrixStack.Entry entry, VertexConsumer lines,
                             double x1, double y1, double z1,
                             double x2, double y2, double z2,
                             float r, float g, float b, float a) {
        float nx = (float) (x2 - x1);
        float ny = (float) (y2 - y1);
        float nz = (float) (z2 - z1);
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len > 0) {
            nx /= len;
            ny /= len;
            nz /= len;
        }
        lines.vertex(entry, (float) x1, (float) y1, (float) z1)
                .color(r, g, b, a)
                .normal(entry, nx, ny, nz);
        lines.vertex(entry, (float) x2, (float) y2, (float) z2)
                .color(r, g, b, a)
                .normal(entry, nx, ny, nz);
    }
}
