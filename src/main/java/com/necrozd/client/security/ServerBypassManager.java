package com.necrozd.client.security;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.modules.misc.DisablerModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;

import java.util.Locale;

/**
 * Определяет античит/сервер по IP и бренду и включает нужный профиль дисейблера.
 * Вызывается при JOIN. Если сервер не распознан — ничего не делает.
 */
public final class ServerBypassManager {

    private ServerBypassManager() {}

    public static void apply(MinecraftClient client) {
        if (client == null || client.getNetworkHandler() == null) return;
        ServerInfo info = client.getNetworkHandler().getServerInfo();
        if (info == null) return;

        String ip = info.address == null ? "" : info.address.toLowerCase(Locale.ROOT);
        String brand = client.getNetworkHandler().getBrand();
        if (brand == null) brand = "";
        brand = brand.toLowerCase(Locale.ROOT);

        DisablerModule disabler = (DisablerModule) NecrozDLCClient.MODULES.byId("disabler");
        if (disabler == null) return;

        // 1) Серверы с известными IP
        if (ip.contains("funtime")) {
            disabler.enableForServer("funtime");
            return;
        }
        if (ip.contains("holyworld")) {
            disabler.enableForServer("holyworld");
            return;
        }
        if (ip.contains("spookytime")) {
            disabler.enableForServer("spookytime");
            return;
        }

        // 2) Определение по бренду античита
        if (brand.contains("grim")) {
            disabler.enableForAnticheat("grim");
        } else if (brand.contains("vulcan")) {
            disabler.enableForAnticheat("vulcan");
        } else if (brand.contains("matrix")) {
            disabler.enableForAnticheat("matrix");
        } else if (brand.contains("polar")) {
            disabler.enableForAnticheat("polar");
        } else if (brand.contains("mls")) {
            disabler.enableForAnticheat("mlsac");
        } else if (brand.contains("shard")) {
            disabler.enableForAnticheat("shard");
        } else if (brand.contains("neuro")) {
            disabler.enableForAnticheat("neuro");
        } else if (brand.contains("sloth")) {
            disabler.enableForAnticheat("slothac");
        }
    }
}