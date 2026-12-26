package com.necrozd.client.core;

import com.necrozd.client.command.Commands;
import com.necrozd.client.modules.render.EspRenderer;
import com.necrozd.client.modules.misc.PanicModule;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/** Deterministic composition root for built-in client modules. */
public final class ClientBootstrap {
    private ClientBootstrap() {}
    public static void registerRenderLayers() {
        EspRenderer.registerLayers();
        EspRenderer.register();
        net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents.END.register(context ->
                com.necrozd.client.gui.AtmosphereVignette.render());
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
                com.necrozd.client.gui.PostProcessCoordinator.resetWorld());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
                com.necrozd.client.gui.PostProcessCoordinator.resetWorld());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client ->
                com.necrozd.client.gui.PostProcessCoordinator.shutdown());
    }
    public static void registerCommands() {
        Commands.registerAll();
        com.necrozd.client.command.CommandManager.register(new com.necrozd.client.command.PerfCommand());
    }
    public static void registerModules(ModuleManager modules) {
        // HUD
        modules.register(new com.necrozd.client.modules.hud.HudModule());
        modules.register(new com.necrozd.client.modules.hud.CoordinatesModule());
        modules.register(new com.necrozd.client.modules.hud.ArrayListModule());
        modules.register(new com.necrozd.client.modules.hud.TargetHudModule());
        modules.register(new com.necrozd.client.modules.hud.KeystrokesModule());
        modules.register(new com.necrozd.client.modules.hud.PotionHudModule());
        modules.register(new com.necrozd.client.modules.render.CrosshairModule());
        // Combat
        modules.register(new com.necrozd.client.modules.combat.NoFriendDamageModule());
        modules.register(new com.necrozd.client.modules.combat.AntiBotModule());
        modules.register(new com.necrozd.client.modules.combat.HitBoxesModule());
        modules.register(new com.necrozd.client.modules.combat.KillAuraModule());
        modules.register(new com.necrozd.client.modules.combat.AimAssistModule());
        modules.register(new com.necrozd.client.modules.combat.TriggerBotModule());
        modules.register(new com.necrozd.client.modules.combat.WindMaceComboModule());
        modules.register(new com.necrozd.client.modules.combat.MaceSwapModule());
        modules.register(new com.necrozd.client.modules.combat.CriticalsModule());
        modules.register(new com.necrozd.client.modules.combat.TargetStrafeModule());
        modules.register(new com.necrozd.client.modules.combat.AutoCrystalModule());
        // Movement
        modules.register(new com.necrozd.client.modules.movement.ScaffoldModule());
        modules.register(new com.necrozd.client.modules.movement.ElytraTargetModule());
        modules.register(new com.necrozd.client.modules.movement.AutoSprintModule());
        modules.register(new com.necrozd.client.modules.movement.SafeWalkModule());
        modules.register(new com.necrozd.client.modules.movement.ElytraBoostModule());
        modules.register(new com.necrozd.client.modules.movement.GuiMoveModule());
        modules.register(new com.necrozd.client.modules.movement.AutoJumpModule());
        modules.register(new com.necrozd.client.modules.movement.NoJumpDelayModule());
        modules.register(new com.necrozd.client.modules.movement.AirStuckModule());
        modules.register(new com.necrozd.client.modules.movement.SpeedModule());
        modules.register(new com.necrozd.client.modules.movement.FlyModule());
        modules.register(new com.necrozd.client.modules.movement.VelocityModule());
        modules.register(new com.necrozd.client.modules.movement.NoPushModule());
        modules.register(new com.necrozd.client.modules.movement.NoSlowModule());
        modules.register(new com.necrozd.client.modules.movement.JesusModule());
        // Player
        modules.register(new com.necrozd.client.modules.player.FovChangerModule());
        modules.register(new com.necrozd.client.modules.player.AutoTotemModule());
        modules.register(new com.necrozd.client.modules.player.AutoPotionModule());
        modules.register(new com.necrozd.client.modules.player.AutoArmorModule());
        modules.register(new com.necrozd.client.modules.player.AutoToolModule());
        modules.register(new com.necrozd.client.modules.player.ChestStealerModule());
        modules.register(new com.necrozd.client.modules.player.AutoExpModule());
        modules.register(new com.necrozd.client.modules.player.ItemScrollerModule());
        modules.register(new com.necrozd.client.modules.player.FastPlaceModule());
        modules.register(new com.necrozd.client.modules.player.MiddleClickPearlModule());
        modules.register(new com.necrozd.client.modules.player.MiddleClickFriendModule());
        modules.register(new com.necrozd.client.modules.player.ServerItemsModule());
        modules.register(new com.necrozd.client.modules.player.FreecamModule());
        // Render
        modules.register(new com.necrozd.client.modules.render.CosmeticsModule());
        modules.register(new com.necrozd.client.modules.render.FullbrightModule());
        modules.register(new com.necrozd.client.modules.render.NoHurtCamModule());
        modules.register(new com.necrozd.client.modules.render.NoRenderModule());
        modules.register(new com.necrozd.client.modules.render.EspModule());
        modules.register(new com.necrozd.client.modules.render.HitColorModule());
        modules.register(new com.necrozd.client.modules.render.TargetEspModule());
        modules.register(new com.necrozd.client.modules.render.JumpCirclesModule());
        modules.register(new com.necrozd.client.modules.render.ItemPhysicsModule());
        modules.register(new com.necrozd.client.modules.render.ViewModelModule());
        modules.register(new com.necrozd.client.modules.render.WallhackModule());
        modules.register(new com.necrozd.client.modules.render.StorageEspModule());
        modules.register(new com.necrozd.client.modules.render.TrajectoriesModule());
        modules.register(new com.necrozd.client.modules.render.TracersModule());
        modules.register(new com.necrozd.client.modules.render.TrailsModule());
        modules.register(new com.necrozd.client.modules.render.ChinaHatModule());
        modules.register(new com.necrozd.client.modules.render.ParticlesModule());
        modules.register(new com.necrozd.client.modules.render.AtmosphereModule());
        modules.register(new com.necrozd.client.modules.render.AmbienceModule());
        modules.register(new com.necrozd.client.modules.render.CustomFogModule());
        modules.register(new com.necrozd.client.modules.render.SkyShaderModule());
        modules.register(new com.necrozd.client.modules.render.WetWorldModule());
        modules.register(new com.necrozd.client.modules.render.MotionBlurModule());
        modules.register(new com.necrozd.client.modules.render.BlockOverlayModule());
        modules.register(new com.necrozd.client.modules.render.AspectRatioModule());
        modules.register(new com.necrozd.client.modules.render.CameraClipModule());
        modules.register(new com.necrozd.client.modules.render.KillEffectsModule());
        // Misc
        modules.register(new com.necrozd.client.modules.misc.OptimizationModule());
        modules.register(new com.necrozd.client.modules.misc.DisablerModule());
        modules.register(new com.necrozd.client.modules.misc.FlagDetectorModule());
        modules.register(new com.necrozd.client.modules.misc.AutoReconnectModule());
        modules.register(new com.necrozd.client.modules.misc.MemoryOnlyModule());
        modules.register(new PanicModule());
        Module arrayList = modules.byId("array_list");
        if (arrayList instanceof com.necrozd.client.modules.hud.ArrayListModule hud) hud.initializeCache();
    }
}
