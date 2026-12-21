package com.necrozd.client.modules.combat;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.social.SocialManager;
import com.necrozd.client.util.TargetTracker;
import com.necrozd.client.util.RotationManager;
import com.necrozd.client.neural.NeuralCombatEngine;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.math.Vec3d;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Human-model aura v2, hardened against documented vectors of Grim
 * (reach<=3.0, MoveFix, AimModulo360) and heuristic/ML aim checks:
 * R1 range<=3.0, R2 real rotations (MoveFix-safe), R3 GCD quantization,
 * R4 attack validated against the ALREADY-sent rotation, R5 settle gate,
 * R6 human aim curve, R7 randomized clicks + misses, R8 target filters.
 */
public final class NeuroAuraModule extends Module {

    private final NumberSetting range = add(NumberSetting.ofDouble(
            "range", "Range", "Дистанция",
            "Maximum attack distance (server limit is 3.0).",
            "Максимальная дистанция удара (лимит сервера 3.0).",
            2.9, 2.0, 3.0, 0.05, "m"));
    private final NumberSetting fov = add(NumberSetting.ofDouble(
            "fov", "FOV", "Угол обзора",
            "Acquisition cone from crosshair.", "Конус поиска цели от прицела.",
            70.0, 15.0, 180.0, 5.0, "°"));
    private final NumberSetting cps = add(NumberSetting.ofDouble(
            "cps", "Clicks per second", "Клики в секунду",
            "Average attack rate; interval randomized per click.",
            "Средняя частота; интервал рандомизируется каждый клик.",
            6.0, 2.0, 12.0, 0.5, "cps"));
    private final NumberSetting aimSpeed = add(NumberSetting.ofDouble(
            "aim_speed", "Aim Speed", "Скорость наведения",
            "Max rotation change per tick.", "Максимальное изменение поворота за тик.",
            22.0, 5.0, 45.0, 1.0, "°"));
    private final NumberSetting reactionMs = add(NumberSetting.ofInt(
            "reaction_ms", "Reaction Time", "Время реакции",
            "Delay before the first attack on a new target.",
            "Задержка перед первой атакой по новой цели.",
            200, 100, 400, "ms"));
    private final BooleanSetting players = add(new BooleanSetting(
            "players", "Target Players", "Игроки", "Attack players.", "Атаковать игроков.", true));
    private final BooleanSetting invisibles = add(new BooleanSetting(
            "invisibles", "Invisibles", "Невидимые", "Include invisible players after network and friend checks.",
            "Учитывать невидимых игроков после сетевой проверки и проверки друзей.", true));
    private final ModeSetting movementFix = add(new ModeSetting(
            "movement_fix", "Movement Fix", "Коррекция движения", "Preserve world movement during silent rotations.",
            "Сохранять направление движения при тихой ротации.", 0, "Silent", "Focused", "Off"));
    private final BooleanSetting monsters = add(new BooleanSetting(
            "monsters", "Target Monsters", "Монстры", "Attack hostile mobs.", "Атаковать мобов.", true));
    private final BooleanSetting requireLos = add(new BooleanSetting(
            "require_los", "Require Line of Sight", "Требовать видимость",
            "Never attack or track through blocks.", "Не работать сквозь блоки.", true));
    private final BooleanSetting respectCooldown = add(new BooleanSetting(
            "respect_cooldown", "Respect Attack Cooldown", "Учитывать кулдаун",
            "Attack only at full weapon charge.", "Атаковать при полном заряде оружия.", true));
    private final BooleanSetting humanMisses = add(new BooleanSetting(
            "human_misses", "Human Misses", "Человеческие промахи",
            "Sometimes swing without attacking.", "Иногда бить вхолостую.", true));

    private LivingEntity target;
    private int targetAge;
    private int nextClickTick;
    private int aimPointRefresh;
    private int bigTurnCooldown;
    private double velYaw;
    private double velPitch;
    private float yawNoise;
    private float pitchNoise;
    /** Rotation the server has already received for this tick (pre-aimStep). */
    private float serverYaw;
    private float serverPitch;

    public NeuroAuraModule() {
        super("neuro_aura", "Neuro Aura", "Нейро-аура",
                "Human-model combat aura for protected servers.",
                "Боевая аура с человеческой моделью для серверов с античитом.",
                ModuleCategory.COMBAT, false);
    }

    @Override
    public void onEnable() {
        NeuralCombatEngine.load();
    }

    @Override
    public void onDisable() {
        resetState();
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null
                || client.interactionManager == null || client.currentScreen != null
                || client.player.isDead()) {
            resetState();
            return;
        }

        RotationManager.setMovementFixMode(movementFix.get());
        LivingEntity found = findTarget(client);
        if (found != target) {
            target = found;
            targetAge = 0;
            aimPointRefresh = 0;
            if (target != null) {
                nextClickTick = nowTicks(client) + msToTicks(reactionMs.getInt() + rand(0, 90));
            }
        }
        if (target == null || !target.isAlive()) {
            resetState();
            return;
        }
        targetAge++;
        if (bigTurnCooldown > 0) {
            bigTurnCooldown--;
        }
        TargetTracker.set(target);

        // R4: rotation visible to the server right now = value already sent this tick
        serverYaw = RotationManager.serverYawOr(client.player.getYaw());
        serverPitch = RotationManager.serverPitchOr(client.player.getPitch());

        aimStep(client);
        maybeAttack(client);
    }

    // ---------- aiming (R3, R5, R6) ----------

    private void aimStep(MinecraftClient client) {
        Vec3d delta = currentAimPoint().subtract(client.player.getEyePos());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float dstYaw = (float) (Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90.0D);
        float dstPitch = (float) -Math.toDegrees(Math.atan2(delta.y, horizontal));

        // aim-point drift: breaks constant tracking correlation
        if (--aimPointRefresh <= 0) {
            aimPointRefresh = 8 + rand(0, 8);
            yawNoise = (float) (ThreadLocalRandom.current().nextGaussian() * 0.9D);
            pitchNoise = (float) (ThreadLocalRandom.current().nextGaussian() * 0.6D);
        }

        float curYaw = RotationManager.serverYawOr(client.player.getYaw());
        float curPitch = RotationManager.serverPitchOr(client.player.getPitch());
        float errYaw = MathHelper.wrapDegrees(dstYaw + yawNoise - curYaw);
        float errPitch = MathHelper.clamp(dstPitch + pitchNoise, -90.0F, 90.0F) - curPitch;

        double step = aimSpeed.get();
        // Fitts-like ramp: slow start on a fresh acquisition, full speed later
        double errorMagnitude = Math.hypot(errYaw, errPitch);
        double stiffness = NeuralCombatEngine.stiffness(targetAge, errorMagnitude);
        NeuralCombatEngine.observeError(errorMagnitude);
        velYaw += errYaw * stiffness - velYaw * NeuralCombatEngine.damping();
        velPitch += errPitch * (stiffness + 0.02D) - velPitch * (NeuralCombatEngine.damping() + 0.03D);
        velYaw = MathHelper.clamp(velYaw, -step, step);
        velPitch = MathHelper.clamp(velPitch, -step * 0.6D, step * 0.6D);

        // deadzone: inside the hitbox only jitter, no correction
        if (Math.abs(errYaw) < 1.6D && Math.abs(errPitch) < 1.1D) {
            velYaw *= 0.35D;
            velPitch *= 0.35D;
            // rare saccade while locked: small off-target flick, spring returns it
            if (targetAge > 25 && ThreadLocalRandom.current().nextInt(100) < 2) {
                velYaw += (ThreadLocalRandom.current().nextBoolean() ? 1 : -1)
                        * (2.0D + ThreadLocalRandom.current().nextDouble() * 3.0D);
            }
        }

        float gcd = mouseStepDegrees(client);
        float stepYaw = quantize((float) velYaw, gcd);
        float stepPitch = quantize((float) velPitch, gcd);
        RotationManager.request(curYaw + stepYaw,
                MathHelper.clamp(curPitch + stepPitch, -90.0F, 90.0F),
                (float) step, true, "Smooth");

        // R5: settle gate — no attack tick right after a large turn
        if (Math.abs(stepYaw) > 8.0F) {
            bigTurnCooldown = 2;
        }
    }

    /** Physical mouse quantum at current sensitivity (vanilla Mouse math). */
    private static float mouseStepDegrees(MinecraftClient client) {
        double s = client.options.getMouseSensitivity().getValue();
        double f = (s * 0.6D + 0.2D);
        f = f * f * f * 8.0D;
        return (float) Math.max(f * 0.15D, 1.0E-4D);
    }

    private static float quantize(float value, float step) {
        return Math.round(value / step) * step;
    }

    private Vec3d currentAimPoint() {
        Box box = target.getBoundingBox();
        double shrink = box.getLengthX() * 0.15D;
        double shrinkY = box.getLengthY() * 0.12D;
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return new Vec3d(
                r.nextDouble(box.minX + shrink, box.maxX - shrink),
                r.nextDouble(box.minY + shrinkY, box.maxY - shrinkY * 0.5D),
                r.nextDouble(box.minZ + shrink, box.maxZ - shrink));
    }

    // ---------- attacking (R1, R4, R5, R7) ----------

    private void maybeAttack(MinecraftClient client) {
        if (nowTicks(client) < nextClickTick || bigTurnCooldown > 0) {
            return;
        }
        scheduleNextClick();
        if (respectCooldown.get() && client.player.getAttackCooldownProgress(0.5F) < 0.98F) {
            return;
        }
        // validate with the rotation the server already has (pre-aimStep value)
        EntityHitResult serverHit = raycastServerHit(client, serverYaw, serverPitch);
        if (serverHit != null) {
            double dist = client.player.getEyePos().distanceTo(serverHit.getPos());
            double cap = range.get() * (0.97D + ThreadLocalRandom.current().nextDouble() * 0.03D);
            if (dist <= cap) {
                client.interactionManager.attackEntity(client.player, target);
                client.player.swingHand(Hand.MAIN_HAND);
                return;
            }
        }
        // miss: swing only, at a human rate
        if (humanMisses.get() && ThreadLocalRandom.current().nextInt(100) < 18) {
            client.player.swingHand(Hand.MAIN_HAND);
        }
    }

    private void scheduleNextClick() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        double base = 1000.0D / Math.max(cps.get(), 0.1D);
        double jitter = 0.75D + r.nextDouble() * 0.6D;
        if (r.nextInt(100) < 4) jitter *= 0.45D;                  // rare double click
        if (r.nextInt(100) < 3) jitter *= 2.5D + r.nextDouble();  // rare pause
        nextClickTick = nowTicks(MinecraftClient.getInstance()) + msToTicks((int) (base * jitter));
    }

    /** Server-side view: ray from the eye along the SENT rotation vs the target box (+0.1). */
    private EntityHitResult raycastServerHit(MinecraftClient client, float yawDeg, float pitchDeg) {
        Vec3d eye = client.player.getEyePos();
        float yawRad = (float) Math.toRadians(yawDeg);
        float pitchRad = (float) Math.toRadians(pitchDeg);
        Vec3d dir = new Vec3d(
                -Math.sin(yawRad) * Math.cos(pitchRad),
                -Math.sin(pitchRad),
                Math.cos(yawRad) * Math.cos(pitchRad));
        Vec3d end = eye.add(dir.multiply(6.0D));
        Box box = target.getBoundingBox().expand(0.1D);
        return box.raycast(eye, end).map(v -> new EntityHitResult(target, v)).orElse(null);
    }

    // ---------- target search (R8) ----------

    private LivingEntity findTarget(MinecraftClient client) {
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        Vec3d eye = client.player.getEyePos();
        float fovLimit = (float) fov.get();
        for (Entity entity : client.world.getEntities()) {
            if (!(entity instanceof LivingEntity living) || entity == client.player) continue;
            if (living instanceof ArmorStandEntity) continue;
            if (!living.isAlive()) continue;
            if (living instanceof PlayerEntity) {
                if (!players.get() || (living.isInvisible() && !invisibles.get())) continue;
                String name = living.getName().getString();
                if (SocialManager.isFriend(name) || SocialManager.isStaff(name)) continue;
                if (AntiBotModule.isBot(living)) continue;
            } else if (living instanceof HostileEntity) {
                if (!monsters.get()) continue;
            } else {
                continue;
            }
            if (living.distanceTo(client.player) > range.get() + 0.4D) continue;
            if (requireLos.get() && !canSee(client, eye, living)) continue;
            float angle = Math.abs(angleFromCrosshair(client, living));
            if (angle > fovLimit && target != living) continue; // hysteresis for current target

            double score = living.squaredDistanceTo(client.player) + angle * angle * 0.02D;
            if (score < bestScore) {
                bestScore = score;
                best = living;
            }
        }
        // switch cooldown: no bot-like flicking between two targets
        if (target != null && best != null && best != target && targetAge < 20) {
            return canSee(client, eye, target) ? target : best;
        }
        return best;
    }

    private static boolean canSee(MinecraftClient client, Vec3d eye, LivingEntity target) {
        BlockHitResult hit = client.world.raycast(new RaycastContext(
                eye, target.getBoundingBox().getCenter(),
                RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE,
                client.player));
        return hit.getType() == HitResult.Type.MISS;
    }

    private static float angleFromCrosshair(MinecraftClient client, LivingEntity target) {
        Vec3d delta = target.getBoundingBox().getCenter().subtract(client.player.getEyePos());
        double dot = delta.normalize().dotProduct(client.player.getRotationVec(1.0F).normalize());
        return (float) Math.toDegrees(Math.acos(MathHelper.clamp(dot, -1.0D, 1.0D)));
    }

    @Override
    public void onWorldChange() {
        resetState();
    }

    private void resetState() {
        target = null;
        targetAge = 0;
        nextClickTick = 0;
        aimPointRefresh = 0;
        bigTurnCooldown = 0;
        velYaw = 0.0D;
        velPitch = 0.0D;
        yawNoise = 0.0F;
        pitchNoise = 0.0F;
        serverYaw = 0.0F;
        serverPitch = 0.0F;
        TargetTracker.clearAura();
        RotationManager.clearTarget();
    }

    private static int nowTicks(MinecraftClient client) {
        return (int) (client.world.getTime() & 0x7FFFFFFFL);
    }

    private static int msToTicks(int ms) {
        return Math.max(1, Math.round(ms / 50.0F));
    }

    private static int rand(int min, int max) {
        return min + ThreadLocalRandom.current().nextInt(max - min + 1);
    }
}