package com.necrozd.client.modules.render;

import com.necrozd.client.NecrozDLCClient;

/** Keeps render-only registrations together without expanding the change outside this package. */
final class RenderModuleRegistry {

    private RenderModuleRegistry() {
    }

    static void registerAdditional() {
        if (NecrozDLCClient.MODULES.byId("tracers") == null) {
            NecrozDLCClient.MODULES.register(new TracersModule());
        }
        if (NecrozDLCClient.MODULES.byId("trails") == null) {
            NecrozDLCClient.MODULES.register(new TrailsModule());
        }
        if (NecrozDLCClient.MODULES.byId("china_hat") == null) {
            NecrozDLCClient.MODULES.register(new ChinaHatModule());
        }
        if (NecrozDLCClient.MODULES.byId("particles") == null) {
            NecrozDLCClient.MODULES.register(new ParticlesModule());
        }
        if (NecrozDLCClient.MODULES.byId("block_overlay") == null) {
            NecrozDLCClient.MODULES.register(new BlockOverlayModule());
        }
    }
}
