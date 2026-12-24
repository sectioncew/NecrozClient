package com.necrozd.client.modules.combat;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.social.SocialManager;
import com.necrozd.client.util.RotationManager;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/** Legitimate, camera-visible aim assistance with mouse-grid quantization. */
public final class AimAssistModule extends Module {
    private final NumberSetting fov = add(NumberSetting.ofDouble(
            "fov", "FOV", "Угол захвата", "Maximum angle from the crosshair.",
            "Максимальный угол от прицела.", 35.0, 5.0, 180.0, 1.0, "°"));
    private final NumberSetting range = add(NumberSetting.ofDouble(
            "range", "Range", "Дистанция", "Maximum target distance.",
            "Максимальная дистанция до цели.", 4.0, 1.0, 8.0, 0.1, "m"));
    private final NumberSetting speed = add(NumberSetting.ofDouble(
            "speed", "Speed", "Плавность", "Maximum camera rotation speed.",
            "Максимальная скорость поворота камеры.", 4.0, 0.5, 18.0, 0.5, "°/tick"));
    private final NumberSetting aimHeight = add(NumberSetting.ofDouble(
            "aim_height", "Aim Height", "Высота прицела", "Aim point as a fraction of the target hitbox height.",
            "Точка прицеливания как доля высоты хитбокса.", 0.72, 0.1, 1.0, 0.01, ""));
    private final BooleanSetting onlyWeapon = add(new BooleanSetting(
            "only_weapon", "Only Weapon", "Только с оружием", "Assist only while holding a weapon.",
            "Работать только с оружием в основной руке.", true));
    private final BooleanSetting clickOnly = add(new BooleanSetting(
            "click_only", "Click Only", "Только при клике", "Assist only while the attack key is held.",
            "Работать только при удержании кнопки атаки.", false));

    public AimAssistModule() {
        super("aim_assist", "Aim Assist", "Легитная наводка",
                "Subtle visible aim correction with hitbox-relative targeting.",
                "Мягкая видимая доводка прицела с учётом хитбокса.",
                ModuleCategory.COMBAT, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || client.currentScreen != null || client.player.isUsingItem()) {
            RotationManager.clearTarget();
            return;
        }
        if ((clickOnly.get() && !client.options.attackKey.isPressed())
                || (onlyWeapon.get() && !isWeapon(client))) {
            RotationManager.clearTarget();
            return;
        }

        LivingEntity target = findTarget(client);
        if (target == null) {
            RotationManager.clearTarget();
            return;
        }

        Vec3d eye = client.player.getEyePos();
        double y = target.getBoundingBox().minY
                + target.getBoundingBox().getLengthY() * aimHeight.get();
        double x = (target.getBoundingBox().minX + target.getBoundingBox().maxX) * 0.5D;
        double z = (target.getBoundingBox().minZ + target.getBoundingBox().maxZ) * 0.5D;
        double dx = x - eye.x;
        double dy = y - eye.y;
        double dz = z - eye.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0D);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontal));
        yaw = quantize(yaw, client);
        pitch = quantize(pitch, client);
        RotationManager.request(yaw, pitch, (float) speed.get(), false, "Smooth", 5);
    }

    private LivingEntity findTarget(MinecraftClient client) {
        LivingEntity best = null;
        double bestDistance = range.get() * range.get();
        float halfFov = (float) (fov.get() * 0.5D);
        for (Entity entity : client.world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || living == client.player
                    || !living.isAlive() || living.isInvisible()) continue;
            if (living instanceof PlayerEntity player) {
                String name = player.getGameProfile().getName();
                if (SocialManager.isFriend(name) || SocialManager.isStaff(name)
                        || AntiBotModule.isBot(player)) continue;
                if (client.getNetworkHandler() != null
                        && client.getNetworkHandler().getPlayerListEntry(player.getUuid()) == null) continue;
            }
            double distance = living.squaredDistanceTo(client.player);
            if (distance > bestDistance) continue;
            Vec3d direction = living.getBoundingBox().getCenter().subtract(client.player.getEyePos()).normalize();
            double dot = direction.dotProduct(client.player.getRotationVec(1.0F));
            float angle = (float) Math.toDegrees(Math.acos(MathHelper.clamp(dot, -1.0D, 1.0D)));
            if (angle > halfFov) continue;
            best = living;
            bestDistance = distance;
        }
        return best;
    }

    private static boolean isWeapon(MinecraftClient client) {
        var stack = client.player.getMainHandStack();
        return stack.isIn(net.minecraft.registry.tag.ItemTags.SWORDS)
                || stack.isIn(net.minecraft.registry.tag.ItemTags.AXES)
                || stack.isOf(Items.BOW) || stack.isOf(Items.CROSSBOW)
                || stack.isOf(Items.TRIDENT) || stack.isOf(Items.MACE);
    }

    private static float quantize(float angle, MinecraftClient client) {
        float sensitivity = client.options.getMouseSensitivity().getValue().floatValue();
        float factor = sensitivity * 0.6F + 0.2F;
        float gcd = factor * factor * factor * 1.2F;
        return gcd > 0.0F ? Math.round(angle / gcd) * gcd : angle;
    }

    @Override
    public void onDisable() {
        RotationManager.clearTarget();
    }

    @Override
    public void onWorldChange() {
        RotationManager.clearTarget();
    }
}
