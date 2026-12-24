package com.necrozd.client.modules.combat;

import com.necrozd.client.modules.combat.NoFriendDamageModule;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.ModeSetting;
import com.necrozd.client.core.NumberSetting;
import com.necrozd.client.core.RangeSetting;
import com.necrozd.client.social.SocialManager;
import com.necrozd.client.util.TargetTracker;
import com.necrozd.client.util.RotationManager;
import com.necrozd.client.neural.NeuralCombatEngine;
import net.minecraft.client.MinecraftClient;
import net.minecraft.block.Blocks;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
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
public final class KillAuraModule extends Module {

    private final NumberSetting range = add(NumberSetting.ofDouble(
            "attack_range", "Range", "Дистанция удара", "Maximum distance to the nearest target hitbox point.",
            "Максимальная дистанция до ближайшей точки хитбокса.", 3.0, 2.5, 6.0, 0.05, "m"));
    private final NumberSetting fov = add(NumberSetting.ofDouble(
            "fov", "FOV", "Угол захвата", "Target acquisition angle, up to a full circle.",
            "Угол захвата цели, вплоть до полного круга.", 360.0, 10.0, 360.0, 5.0, "°"));
    private final RangeSetting cpsRange = add(new RangeSetting(
            "cps_range", "CPS", "Клики в секунду", "Built-in click rate range.", "Встроенный диапазон частоты кликов.",
            9.0, 14.0, 1.0, 25.0, 1.0));
    private final RangeSetting delayRange = add(new RangeSetting(
            "delay_range", "Delay", "Задержка", "Built-in additional delay range.", "Встроенный диапазон дополнительной задержки.",
            15.0, 45.0, 0.0, 250.0, 1.0));
    private final ModeSetting timingMode = add(new ModeSetting(
            "attack_timing_mode", "Attack Timing", "Тайминг атаки", "Built-in 1.9 cooldown and CPS profile.",
            "Встроенный профиль кулдауна 1.9 и CPS.", 0, "Smart 1.9 + CPS", "Pure 1.9 Cooldown", "Classic CPS"));
    private final NumberSetting cooldownThreshold = add(NumberSetting.ofDouble(
            "cooldown_threshold", "Cooldown Threshold", "Порог перезарядки",
            "Minimum 1.9 attack cooldown progress.", "Минимальный заряд атаки 1.9+.", 0.92, 0.50, 1.00, 0.01, ""));
    private final NumberSetting aimSpeed = add(NumberSetting.ofDouble(
            "aim_speed", "Rotation Speed", "Скорость ротации", "Maximum rotation change per tick.",
            "Максимальное изменение ротации за тик.", 90.0, 15.0, 180.0, 1.0, "°"));
    private final BooleanSetting players = add(new BooleanSetting(
            "players", "Target Players", "Игроки", "Attack players.", "Атаковать игроков.", true));
    private final BooleanSetting invisibles = add(new BooleanSetting(
            "invisibles", "Invisibles", "Невидимые", "Include invisible players after network and friend checks.",
            "Учитывать невидимых игроков после сетевой проверки и проверки друзей.", true));
    private final ModeSetting movementFix = add(new ModeSetting(
            "movement_fix", "MoveFix", "Коррекция движения", "Synchronize keyboard movement with server yaw.",
            "Синхронизация WASD с серверным yaw.", 0, "Strict", "Silent", "Off"));
    private final BooleanSetting monsters = add(new BooleanSetting(
            "monsters", "HostileMobs", "Враждебные мобы", "Attack hostile mobs.", "Атаковать враждебных мобов.", true));
    private final BooleanSetting onlyCrits = add(new BooleanSetting(
            "only_crits", "Only Crits", "Только криты", "Attack only during a falling critical window.",
            "Атаковать исключительно в фазе падения.", false));
    private final BooleanSetting breakShield = add(new BooleanSetting(
            "break_shield", "Break Shield", "Сбив щита", "Swap to a hotbar axe against a blocking target.",
            "Переключаться на топор против блокирующей цели.", true));
    private final BooleanSetting unpressShield = add(new BooleanSetting(
            "unpress_shield", "Unpress Shield", "Отжатие щита", "Temporarily release your active shield before attacking.",
            "Временно отпускать собственный щит перед атакой.", true));
    private final ModeSetting resetSprint = add(new ModeSetting(
            "reset_sprint", "Sprint Reset", "Сброс спринта",
            "Choose no reset, a legitimate W-Tap, or an explicit packet reset.",
            "Выберите отключение, легитный W-Tap или пакетный сброс.",
            1, "None", "Legit", "Packet"));
    private final ModeSetting rotationMode = add(new ModeSetting(
            "rotation_mode", "Rotation Mode", "Режим ротации", "Silent, visible smooth, snap, or disabled rotation.",
            "Тихая, видимая плавная, резкая или отключённая ротация.", 0, "Silent", "Smooth", "Snap", "None"));
    private final NumberSetting rotateRange = add(NumberSetting.ofDouble(
            "aim_range", "AimRange", "Дистанция наводки", "Additional acquisition distance beyond Range.",
            "Дополнительная дистанция захвата сверх Range.", 1.2, 0.0, 3.0, 0.1, "m"));
    private final BooleanSetting smartFallCrits = add(new BooleanSetting(
            "smart_fall_crits", "Smart Crits", "Умные криты",
            "Wait for a falling window only while airborne; grounded and special environments do not block attacks.",
            "Ждать фазу падения только в воздухе; земля и особые условия не блокируют обычные удары.", true));
    private final BooleanSetting mobs = add(new BooleanSetting(
            "mobs", "Animals", "Животные", "Include passive animals.", "Учитывать мирных животных.", false));
    private final BooleanSetting wallCheck = add(new BooleanSetting(
            "wall_check", "Wall Check", "Проверка стен", "Require a clear line of sight to the target.",
            "Требовать прямую видимость цели.", true));
    private final BooleanSetting pauseOnUse = add(new BooleanSetting(
            "pause_on_use", "Pause On Use", "Пауза при использовании",
            "Pause combat while eating, drinking, blocking or using an item.",
            "Приостанавливать бой во время еды, питья, блока или использования предмета.", true));
    private final ModeSetting neuroProfile = add(new ModeSetting(
            "neuro_profile", "Neuro Profile", "Нейропрофиль", "Use the active trained neural profile or the built-in default.",
            "Использовать активный обученный профиль или встроенный профиль.", 0, "Active", "Default"));
    private final ModeSetting sortMode = add(new ModeSetting(
            "sort_mode", "SortMode", "Приоритет цели", "Target priority.", "Приоритет выбора цели.",
            0, "Distance", "Health", "FOV", "Armor"));
    private final BooleanSetting naked = add(new BooleanSetting(
            "naked", "Naked", "Без брони", "Include unarmored players.", "Учитывать игроков без брони.", true));
    private final BooleanSetting ignoreFriends = add(new BooleanSetting(
            "ignore_friends", "Ignore Friends", "Игнорировать друзей", "Never target friends.", "Не выбирать друзей.", true));
    private final BooleanSetting antiBot = add(new BooleanSetting(
            "anti_bot", "AntiBot", "Антибот", "Ignore tab-list absent and marked bot players.",
            "Игнорировать игроков без записи в табе и отмеченных как боты.", true));

    private LivingEntity target;
    private int targetAge;
    private long nextClickNanos;
    private int pendingRestoreSlot = -1;
    private int aimPointRefresh;
    private int bigTurnCooldown;
    private double velYaw;
    private double velPitch;
    private float yawNoise;
    private float pitchNoise;
    /** Rotation the server has already received for this tick (pre-aimStep). */
    private float serverYaw;
    private float serverPitch;

    public KillAuraModule() {
        super("kill_aura", "KillAura", "KillAura",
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
                || client.player.isDead() || (pauseOnUse.get() && client.player.isUsingItem())) {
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
                nextClickNanos = System.nanoTime() + 180_000_000L;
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
        if (rotationMode.is("None")) {
            RotationManager.clearTarget();
            return;
        }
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
        double profileGain = neuroProfile.is("Default") ? 0.28D
                : com.necrozd.client.neural.NeuroTrainingManager.gain();
        double profileDamping = neuroProfile.is("Default") ? 0.42D
                : com.necrozd.client.neural.NeuroTrainingManager.damping();
        double stiffness = profileGain * (targetAge < 6 ? 0.45D + 0.09D * targetAge : 1.0D)
                * (1.0D + Math.min(0.35D, Math.max(0.0D, errorMagnitude) * 0.006D));
        if (neuroProfile.is("Default")) NeuralCombatEngine.observeError(errorMagnitude);
        velYaw += errYaw * stiffness - velYaw * profileDamping;
        velPitch += errPitch * (stiffness + 0.02D) - velPitch * (profileDamping + 0.03D);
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
        if (rotationMode.is("Snap")) { stepYaw = errYaw; stepPitch = errPitch; }
        boolean silentRotation = rotationMode.is("Silent") || rotationMode.is("Snap");
        String profile = rotationMode.is("Snap") ? "Snap" : "Smooth";
        RotationManager.request(curYaw + stepYaw,
                MathHelper.clamp(curPitch + stepPitch, -90.0F, 90.0F),
                (float) step, silentRotation, profile, 100);

        // R5: settle gate — no attack tick right after a large turn
        if (Math.abs(stepYaw) > 8.0F) {
            bigTurnCooldown = 2;
        }
    }

    /** Physical mouse quantum at current sensitivity (vanilla Mouse math). */
    private static float mouseStepDegrees(MinecraftClient client) {
        float sensitivity = client.options.getMouseSensitivity().getValue().floatValue();
        float f = sensitivity * 0.6F + 0.2F;
        return f * f * f * 1.2F;
    }

    private static float quantize(float value, float step) {
        return Math.round(value / step) * step;
    }

    private Vec3d currentAimPoint() {
        Box box = target.getBoundingBox();
        Vec3d eye = MinecraftClient.getInstance().player.getEyePos();
        double x = MathHelper.clamp(eye.x, box.minX, box.maxX);
        double z = MathHelper.clamp(eye.z, box.minZ, box.maxZ);
        double y = MathHelper.clamp(eye.y, box.minY + 0.05D, box.maxY - 0.05D);
        {
            Vec3d point = new Vec3d(x, y, z);
            if (clientWorldBlocked(eye, point)) {
                double chestY = box.minY + box.getLengthY() * 0.62D;
                Vec3d chest = new Vec3d(x, chestY, z);
                if (!clientWorldBlocked(eye, chest)) return chest;
                Vec3d head = new Vec3d(x, box.maxY - 0.10D, z);
                if (!clientWorldBlocked(eye, head)) return head;
            }
        }
        return new Vec3d(x, y, z);
    }

    private boolean clientWorldBlocked(Vec3d from, Vec3d to) {
        MinecraftClient client = MinecraftClient.getInstance();
        return client.world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, client.player)).getType() != HitResult.Type.MISS;
    }

    // ---------- attacking (R1, R4, R5, R7) ----------

    private void maybeAttack(MinecraftClient client) {
        long now = System.nanoTime();
        if (!timingMode.is("Pure 1.9 Cooldown") && now < nextClickNanos) return;
        float cooldown = client.player.getAttackCooldownProgress(0.5F);
        if (!timingMode.is("Classic CPS") && cooldown < cooldownThreshold.get()) return;
        if (onlyCrits.get() && !canCritical(client)) return;
        if (smartFallCrits.get() && shouldWaitForSmartCrit(client)) return;

        EntityHitResult hit = raycastServerHit(client, serverYaw, serverPitch);
        if (hit == null || hit.getEntity() != target) { scheduleNextClick(); return; }
        Vec3d eye = client.player.getEyePos();
        double distance = eye.distanceTo(hit.getPos());
        boolean visible = canSee(client, eye, target);
        double allowed = visible ? range.get() : 0.0D;
        if (distance > allowed) { scheduleNextClick(); return; }

        Hand shieldHand = null;
        if (unpressShield.get() && client.player.isUsingItem()
                && client.player.getActiveItem().isOf(net.minecraft.item.Items.SHIELD)) {
            shieldHand = client.player.getActiveHand();
            client.getNetworkHandler().sendPacket(new net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket(
                    net.minecraft.network.packet.c2s.play.PlayerActionC2SPacket.Action.RELEASE_USE_ITEM,
                    net.minecraft.util.math.BlockPos.ORIGIN, net.minecraft.util.math.Direction.DOWN));
            client.player.stopUsingItem();
        }

        int originalSlot = client.player.getInventory().selectedSlot;
        int axeSlot = breakShield.get() && target instanceof PlayerEntity blocking
                && blocking.isBlocking() && shieldFacesAttacker(blocking, client) ? findAxeSlot(client) : -1;
        if (axeSlot >= 0 && axeSlot != originalSlot) {
            client.player.getInventory().selectedSlot = axeSlot;
            client.getNetworkHandler().sendPacket(new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(axeSlot));
            pendingRestoreSlot = originalSlot;
        }

        boolean sprinting = client.player.isSprinting();
        if (!resetSprint.is("None") && sprinting) {
            if (resetSprint.is("Legit")) {
                client.player.setSprinting(false);
            } else {
                client.getNetworkHandler().sendPacket(new ClientCommandC2SPacket(
                        client.player, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
            }
        }
        client.interactionManager.attackEntity(client.player, target);
        client.player.swingHand(Hand.MAIN_HAND);

        if (pendingRestoreSlot >= 0) {
            int restore = pendingRestoreSlot;
            pendingRestoreSlot = -1;
            client.player.getInventory().selectedSlot = restore;
            client.getNetworkHandler().sendPacket(new net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket(restore));
        }
        if (sprinting && !resetSprint.is("None") && canRestoreSprint(client)) {
            client.player.setSprinting(true);
            if (resetSprint.is("Packet")) {
                client.getNetworkHandler().sendPacket(new ClientCommandC2SPacket(
                        client.player, ClientCommandC2SPacket.Mode.START_SPRINTING));
            }
        }
        if (shieldHand != null && client.options.useKey.isPressed()) {
            client.interactionManager.interactItem(client.player, shieldHand);
        }
        if (rotationMode.is("Snap")) RotationManager.clearTarget();
        scheduleNextClick();
    }

    private boolean shouldWaitForSmartCrit(MinecraftClient client) {
        if (isCritExemptEnvironment(client)) return false;
        return !canCritical(client);
    }

    /** Environments where jumping is unavailable or a normal hit is the sensible fallback. */
    private static boolean isCritExemptEnvironment(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return true;
        var player = client.player;
        if (player.isOnGround() || player.isTouchingWater() || player.isInLava()
                || player.isClimbing() || player.hasVehicle()) return true;
        var feet = player.getBlockPos();
        if (client.world.getBlockState(feet).isOf(Blocks.COBWEB)
                || client.world.getBlockState(feet.up()).isOf(Blocks.COBWEB)) return true;
        // A solid block two blocks above the feet leaves no room to jump.
        return !client.world.getBlockState(feet.up(2)).isAir();
    }

    private static boolean shieldFacesAttacker(PlayerEntity target, MinecraftClient client) {
        Vec3d towardAttacker = client.player.getEyePos().subtract(target.getEyePos()).normalize();
        return target.getRotationVec(1.0F).dotProduct(towardAttacker) > 0.15D;
    }

    private static int findAxeSlot(MinecraftClient client) {
        for (int slot = 0; slot < 9; slot++) {
            if (client.player.getInventory().getStack(slot).getItem() instanceof net.minecraft.item.AxeItem) return slot;
        }
        return -1;
    }

    private boolean canRestoreSprint(MinecraftClient client) {
        return client != null && client.player != null && client.player.getHungerManager().getFoodLevel() > 6
                && !client.player.isTouchingWater() && !client.player.horizontalCollision;
    }

    private boolean canCritical(MinecraftClient client) {
        return client != null && client.player != null && !client.player.isOnGround()
                && client.player.fallDistance > 0.08F && !client.player.isTouchingWater()
                && !client.player.isInLava() && !client.player.isClimbing()
                && !client.player.hasVehicle() && !client.player.isGliding();
    }

    private double gaussianRange(RangeSetting setting) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        double low = setting.getMinValue(), high = setting.getMaxValue();
        double sample = (low + high) * 0.5D + random.nextGaussian() * Math.max(0.25D, (high - low) / 6.0D);
        return Math.max(low, Math.min(high, sample));
    }

    private void scheduleNextClick() {
        if (timingMode.is("Pure 1.9 Cooldown")) { nextClickNanos = System.nanoTime(); return; }
        double cps = Math.max(1.0D, gaussianRange(cpsRange));
        double delay = gaussianRange(delayRange);
        double microShift = ThreadLocalRandom.current().nextInt(-7, 8);
        nextClickNanos = System.nanoTime() + (long) (Math.max(1.0D, 1000.0D / cps + delay + microShift) * 1_000_000.0D);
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
        int ping = 0;
        if (target instanceof PlayerEntity playerTarget && client.getNetworkHandler() != null) {
            var entry = client.getNetworkHandler().getPlayerListEntry(playerTarget.getUuid());
            if (entry != null) ping = Math.max(0, entry.getLatency());
        }
        Box box = target.getBoundingBox().expand(0.10D + Math.min(0.12D, ping * 0.0005D));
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
            if (living instanceof PlayerEntity playerEntity) {
                if (!players.get() || (living.isInvisible() && !invisibles.get())
                        || NoFriendDamageModule.isProtected(living)) continue;
                if (!naked.get() && playerEntity.getArmor() <= 0) continue;
                String name = living.getName().getString();
                if (ignoreFriends.get() && (SocialManager.isFriend(name) || SocialManager.isStaff(name))) continue;
                if (antiBot.get() && (AntiBotModule.isBot(living)
                        || (playerEntity.getUuid().version() != 3
                        && client.getNetworkHandler().getPlayerListEntry(playerEntity.getUuid()) == null))) continue;
            } else if (living instanceof HostileEntity) {
                if (!monsters.get()) continue;
            } else if (living instanceof net.minecraft.entity.passive.AnimalEntity) {
                if (!mobs.get()) continue;
            } else continue;
            if (living.distanceTo(client.player) > range.get() + rotateRange.get()) continue;
            boolean visible = canSee(client, eye, living);
            if (wallCheck.get() && !visible) continue;
            float angle = Math.abs(angleFromCrosshair(client, living));
            if (angle > fovLimit && target != living) continue;
            double score = switch (sortMode.get()) {
                case "Health" -> living.getHealth();
                case "FOV" -> angle;
                case "Armor" -> -living.getArmor();
                default -> living.squaredDistanceTo(client.player);
            };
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
        MinecraftClient client = MinecraftClient.getInstance();
        target = null;
        targetAge = 0;
        nextClickNanos = 0L;
        pendingRestoreSlot = -1;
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
        RotationManager.setMovementFixMode("Off");
    }

    /** Panic path clears target, timers and pending hotbar restoration immediately. */
    public void panicReset() {
        pendingRestoreSlot = -1;
        resetState();
        RotationManager.reset();
    }

    private static int rand(int min, int max) {
        return min + ThreadLocalRandom.current().nextInt(max - min + 1);
    }
}