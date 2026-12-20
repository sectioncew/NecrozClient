package com.necrozd.client.modules.misc;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import net.minecraft.client.MinecraftClient;

/**
 * Disabler: набор трюков под конкретные античиты и серверы.
 * Каждый профиль включает свои подрежимы. Не включайте всё сразу — это палит.
 */
public final class DisablerModule extends Module {

    // Флаги, которые читают миксины
    public static volatile boolean grimSpectate = false;
    public static volatile boolean vulcanScaffold = false;
    public static volatile boolean matrixFlag = false;
    public static volatile boolean polarBypass = false;
    public static volatile boolean mlsBypass = false;
    public static volatile boolean shardBypass = false;
    public static volatile boolean neuroBypass = false;

    private final BooleanSetting grim = add(new BooleanSetting("grim", "Grim", "Grim",
            "GrimAC disabler", "Дисейблер Grim", false));
    private final BooleanSetting vulcan = add(new BooleanSetting("vulcan", "Vulcan", "Vulcan",
            "Vulcan disabler", "Дисейблер Vulcan", false));
    private final BooleanSetting matrix = add(new BooleanSetting("matrix", "Matrix", "Matrix",
            "Matrix disabler", "Дисейблер Matrix", false));
    private final BooleanSetting polar = add(new BooleanSetting("polar", "Polar", "Polar",
            "Polar disabler", "Дисейблер Polar", false));
    private final BooleanSetting mls = add(new BooleanSetting("mls", "MLSAC", "MLSAC",
            "MLSAC disabler", "Дисейблер MLSAC", false));
    private final BooleanSetting shard = add(new BooleanSetting("shard", "Shard", "Shard",
            "Shard disabler", "Дисейблер Shard", false));
    private final BooleanSetting neuro = add(new BooleanSetting("neuro", "Neuro", "Neuro",
            "Neuro disabler", "Дисейблер Neuro", false));

    public DisablerModule() {
        super("disabler", "Disabler", "Дисейблер",
                "Server/anticheat-specific bypass tricks.",
                "Трюки обхода под конкретные серверы и античиты.",
                ModuleCategory.MISC, false);
    }

    @Override
    public void onTick(MinecraftClient client) {
        if (!isEnabled()) {
            clearAll();
            return;
        }
        grimSpectate = grim.get();
        vulcanScaffold = vulcan.get();
        matrixFlag = matrix.get();
        polarBypass = polar.get();
        mlsBypass = mls.get();
        shardBypass = shard.get();
        neuroBypass = neuro.get();
    }

    @Override
    public void onDisable() {
        clearAll();
    }

    @Override
    public void onShutdown() {
        clearAll();
    }

    private void clearAll() {
        grimSpectate = false;
        vulcanScaffold = false;
        matrixFlag = false;
        polarBypass = false;
        mlsBypass = false;
        shardBypass = false;
        neuroBypass = false;
    }

    /** Включает профиль под конкретный сервер. */
    public void enableForServer(String server) {
        setEnabled(true);
        switch (server) {
            case "funtime" -> {
                grim.set(true);
                vulcan.set(true);
                matrix.set(true);
            }
            case "holyworld" -> {
                matrix.set(true);
                polar.set(true);
            }
            case "spookytime" -> {
                grim.set(true);
                vulcan.set(true);
            }
            default -> {}
        }
        NecrozDLCClient.LOGGER.info("[necrozd] Disabler profile for server: {}", server);
    }

    /** Включает профиль под конкретный античит. */
    public void enableForAnticheat(String ac) {
        setEnabled(true);
        switch (ac) {
            case "grim" -> grim.set(true);
            case "vulcan" -> vulcan.set(true);
            case "matrix" -> matrix.set(true);
            case "polar" -> polar.set(true);
            case "mlsac" -> mls.set(true);
            case "shard" -> shard.set(true);
            case "neuro" -> neuro.set(true);
            default -> {}
        }
        NecrozDLCClient.LOGGER.info("[necrozd] Disabler profile for anticheat: {}", ac);
    }
}