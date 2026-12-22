package com.necrozd.client.core;

/**
 * Deterministic composition root for built-in client modules.
 * All module construction and registration is performed in one ordered pass.
 */
public final class ClientBootstrap {
    private ClientBootstrap() {
    }

    public static void registerModules(ModuleManager modules) {
        // HUD
        modules.register(new com.necrozd.client.modules.hud.HudModule());
        MODULES.register(new com.necrozd.client.modules.hud.CoordinatesModule());
        MODULES.register(new com.necrozd.client.modules.hud.ArrayListModule());
        MODULES.register(new com.necrozd.client.modules.hud.TargetHudModule());
        MODULES.register(new com.necrozd.client.modules.hud.KeystrokesModule());
        MODULES.register(new com.necrozd.client.modules.hud.PotionHudModule());

        // Combat
        MODULES.register(new com.necrozd.client.modules.combat.NoFriendDamageModule());
        MODULES.register(new com.necrozd.client.modules.combat.AntiBotModule());
        MODULES.register(new com.necrozd.client.modules.combat.HitBoxesModule());
        MODULES.register(new com.necrozd.client.modules.combat.KillAuraModule());
        MODULES.register(new com.necrozd.client.modules.combat.WindMaceComboModule());
        MODULES.register(new com.necrozd.client.modules.combat.MaceSwapModule());
        MODULES.register(new com.necrozd.client.modules.combat.CriticalsModule());
        MODULES.register(new com.necrozd.client.modules.combat.TargetStrafeModule());

        // Movement
        MODULES.register(new com.necrozd.client.modules.movement.AutoSprintModule());
        MODULES.register(new com.necrozd.client.modules.movement.SafeWalkModule());
        MODULES.register(new com.necrozd.client.modules.movement.ElytraBoostModule());
        MODULES.register(new com.necrozd.client.modules.movement.GuiMoveModule());
        MODULES.register(new com.necrozd.client.modules.movement.AutoJumpModule());
        MODULES.register(new com.necrozd.client.modules.movement.NoJumpDelayModule());
        MODULES.register(new com.necrozd.client.modules.movement.AirStuckModule());
        MODULES.register(new com.necrozd.client.modules.movement.SpeedModule());
        MODULES.register(new com.necrozd.client.modules.movement.FlyModule());
        MODULES.register(new com.necrozd.client.modules.movement.VelocityModule());
        MODULES.register(new com.necrozd.client.modules.movement.NoPushModule());
        MODULES.register(new com.necrozd.client.modules.movement.NoSlowModule());

        // Player
        MODULES.register(new com.necrozd.client.modules.player.FovChangerModule());
        MODULES.register(new com.necrozd.client.modules.player.AutoTotemModule());
        MODULES.register(new com.necrozd.client.modules.player.AutoPotionModule());
        MODULES.register(new com.necrozd.client.modules.player.AutoArmorModule());
        MODULES.register(new com.necrozd.client.modules.player.AutoToolModule());
        MODULES.register(new com.necrozd.client.modules.player.ChestStealerModule());
        MODULES.register(new com.necrozd.client.modules.player.AutoExpModule());
        MODULES.register(new com.necrozd.client.modules.player.ItemScrollerModule());
        MODULES.register(new com.necrozd.client.modules.player.FastPlaceModule());
        MODULES.register(new com.necrozd.client.modules.player.MiddleClickPearlModule());
        MODULES.register(new com.necrozd.client.modules.player.MiddleClickFriendModule());
        MODULES.register(new com.necrozd.client.modules.player.ServerItemsModule());
        MODULES.register(new com.necrozd.client.modules.player.FreecamModule());

        // Render
        MODULES.register(new com.necrozd.client.modules.render.FullbrightModule());
        MODULES.register(new com.necrozd.client.modules.render.NoHurtCamModule());
        MODULES.register(new com.necrozd.client.modules.render.NoRenderModule());
        MODULES.register(new com.necrozd.client.modules.render.EspModule());
        MODULES.register(new com.necrozd.client.modules.render.TargetEspModule());
        MODULES.register(new com.necrozd.client.modules.render.JumpCirclesModule());
        MODULES.register(new com.necrozd.client.modules.render.ItemPhysicsModule());
        MODULES.register(new com.necrozd.client.modules.render.ViewModelModule());
        MODULES.register(new com.necrozd.client.modules.render.WallhackModule());
        MODULES.register(new com.necrozd.client.modules.render.StorageEspModule());
        MODULES.register(new com.necrozd.client.modules.render.TrajectoriesModule());

        // Misc
        MODULES.register(new com.necrozd.client.modules.misc.OptimizationModule());
        MODULES.register(new com.necrozd.client.modules.misc.DisablerModule());
        MODULES.register(new com.necrozd.client.modules.misc.PacketLoggerModule());
        MODULES.register(new com.necrozd.client.modules.misc.FlagDetectorModule());
        MODULES.register(new com.necrozd.client.modules.misc.AutoReconnectModule());
        MODULES.register(new com.necrozd.client.modules.misc.MemoryOnlyModule());
        MODULES.register(new PanicModule());
    }
}
