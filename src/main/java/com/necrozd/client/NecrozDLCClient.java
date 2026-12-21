package com.necrozd.client;

import com.necrozd.client.command.CommandManager;
import com.necrozd.client.command.MacroManager;
import com.necrozd.client.command.Commands;
import com.necrozd.client.core.ClientPreferences;
import com.necrozd.client.core.ConfigManager;
import com.necrozd.client.core.KeySetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleManager;
import com.necrozd.client.event.ClientEventBus;
import com.necrozd.client.core.Setting;
import net.minecraft.client.gui.screen.TitleScreen;
import com.necrozd.client.gui.ClickGuiScreen;
import com.necrozd.client.gui.NecrozTitleScreen;
import com.necrozd.client.gui.theme.ThemeManager;
import com.necrozd.client.modules.render.EspRenderer;
import com.necrozd.client.modules.misc.PanicModule;
import com.necrozd.client.security.IntegrityVerifier;
import com.necrozd.client.storage.ClientStorage;
import com.necrozd.client.security.ServerBypassManager;
import com.necrozd.client.social.SocialManager;
import com.necrozd.client.util.Notifications;
import com.necrozd.client.util.GpsManager;
import com.necrozd.client.util.SpectateManager;
import com.necrozd.client.util.StaffTracker;
import com.necrozd.client.util.PerfSampler;
import com.necrozd.client.util.RotationManager;
import com.necrozd.client.util.TargetTracker;
import com.necrozd.client.util.TpsCounter;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.message.v1.ClientSendMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudLayerRegistrationCallback;
import net.fabricmc.fabric.api.client.rendering.v1.IdentifiedLayer;
import net.minecraft.util.Identifier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.Map;

public final class NecrozDLCClient implements ClientModInitializer {

    public static final String MOD_ID = "necrozd";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ModuleManager MODULES = new ModuleManager();
    public static final ClientEventBus EVENTS = new ClientEventBus();

    private static volatile String cachedVersion;

    private static volatile Map<Integer, Module> keyToModule = java.util.Collections.emptyMap();
    private static final Map<Integer, Boolean> previousKeyState = new HashMap<>();

    public static String getVersion() {
        String cached = cachedVersion;
        if (cached != null) return cached;
        String resolved = FabricLoader.getInstance()
                .getModContainer(MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse(null);
        String result = resolved == null ? "unknown" : resolved;
        cachedVersion = result;
        return result;
    }

    @Override
    public void onInitializeClient() {
        String version = getVersion();

        ClientStorage.initialize();
        registerBuiltInModules();

        ConfigManager.load(MODULES);
        MODULES.setPersistenceHook(() -> {
            ConfigManager.markDirty();
            rebuildModuleKeyBindings();
        });
        rebuildModuleKeyBindings();
        ClientPreferences preferences = ClientPreferences.get();
        com.necrozd.client.core.Lang.setRussian("ru_ru".equals(preferences.language()));
        SocialManager.load();
        ThemeManager.load();

        IntegrityVerifier.initialize();

        MacroManager.load();
        GpsManager.load();
        Commands.registerAll();

        EspRenderer.register();

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> necrozd$resetWorldState());
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            necrozd$resetWorldState();
            ServerBypassManager.apply(client);
        });

        ClientSendMessageEvents.ALLOW_CHAT.register(message -> !CommandManager.handle(message));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.currentScreen != null
                    && client.currentScreen.getClass() == TitleScreen.class) {
                client.setScreen(new NecrozTitleScreen());
            }

            handleInternalUiKeys(client);
            pollModuleKeyBindings(client);
            MacroManager.tick(client);
            SpectateManager.tick(client);
            StaffTracker.tick(client);

            MODULES.tickAll(client);

            ConfigManager.flush(false);
            ClientPreferences.get().flush(false);
        });

        Identifier hudLayerId = Identifier.of(MOD_ID, "hud");
        HudLayerRegistrationCallback.EVENT.register(layeredDrawer -> layeredDrawer.attachLayerAfter(
                IdentifiedLayer.MISC_OVERLAYS,
                hudLayerId,
                (context, tickCounter) -> {
                    PerfSampler.INSTANCE.onFrame();
                    MinecraftClient client = MinecraftClient.getInstance();

                    if (!(client.currentScreen instanceof ClickGuiScreen)) {
                        MODULES.renderAll(context, tickCounter);
                    }

                    Notifications.render(context,
                            context.getScaledWindowWidth(),
                            context.getScaledWindowHeight());
                    GpsManager.render(context);
                    SpectateManager.render(context);
                    StaffTracker.render(context);
                }));

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            MODULES.shutdownAll();
            ConfigManager.flush(true);
            ClientPreferences.get().flush(true);
            ClientStorage.saveAll();
        });

        LOGGER.info("NECROZDLC {} initialized, {} module(s), {} enabled, authenticity {}",
                version, MODULES.size(), MODULES.enabledCount(), IntegrityVerifier.status());
    }

    private void necrozd$resetWorldState() {
        MODULES.onWorldChange();
        RotationManager.reset();
        com.necrozd.client.util.InventoryActionGuard.reset();
        TargetTracker.clear();
        SpectateManager.stop();
        StaffTracker.clear();
        TpsCounter.INSTANCE.reset();
    }

    public static void rebuildModuleKeyBindings() {
        Map<Integer, Module> next = new HashMap<>();
        for (Module module : MODULES.all()) {
            KeySetting keySetting = module.keybindSetting();
            if (keySetting == null || "unpanic_key".equals(keySetting.getId())) continue;
            int key = keySetting.getKeyCode();
            if (key != -1) {
                Module previous = next.putIfAbsent(key, module);
                if (previous != null) {
                    LOGGER.warn("Duplicate keybind {} between {} and {}; keeping {}",
                            key, previous.getId(), module.getId(), previous.getId());
                }
            }
        }
        keyToModule = java.util.Collections.unmodifiableMap(next);
        previousKeyState.keySet().removeIf(k -> !next.containsKey(k));
        for (Integer key : next.keySet()) {
            previousKeyState.putIfAbsent(key, false);
        }
    }

    private static void pollModuleKeyBindings(MinecraftClient client) {
        if (PanicModule.isPanicking()) return;
        Map<Integer, Module> bindings = keyToModule;
        if (client == null || client.player == null || client.world == null || client.getWindow() == null) return;
        long window = client.getWindow().getHandle();
        if (suppressKeybindPollOnce) {
            for (Map.Entry<Integer, Module> entry : bindings.entrySet()) {
                previousKeyState.put(entry.getKey(),
                        necrozd$isBindingPressed(window, entry.getKey()));
            }
            suppressKeybindPollOnce = false;
            return;
        }
        boolean screenOpen = client.currentScreen != null;
        if (bindings.isEmpty()) return;

        for (Map.Entry<Integer, Module> entry : bindings.entrySet()) {
            int key = entry.getKey();
            boolean pressed = necrozd$isBindingPressed(window, key);
            boolean wasPressed = previousKeyState.getOrDefault(key, false);
            if (!screenOpen && pressed && !wasPressed) {
                entry.getValue().toggle();
            }
            previousKeyState.put(key, pressed);
        }
    }

    private static boolean necrozd$isBindingPressed(long window, int key) {
        int button = KeySetting.mouseButtonForKey(key);
        return button >= 0
                ? GLFW.glfwGetMouseButton(window, button) == GLFW.GLFW_PRESS
                : GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
    }

    private static final Map<Integer, Boolean> uiKeyState = new HashMap<>();
    private static boolean suppressKeybindPollOnce;

    private static void handleInternalUiKeys(MinecraftClient client) {
        if (client == null || client.getWindow() == null) return;
        long window = client.getWindow().getHandle();
        boolean panicPressed = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_F12) == GLFW.GLFW_PRESS;
        if (PanicModule.isPanicking()) {
            PanicModule.pollRecoveryKey(client);
            uiKeyState.put(GLFW.GLFW_KEY_F12, panicPressed);
            return;
        }
        boolean panicWasPressed = uiKeyState.getOrDefault(GLFW.GLFW_KEY_F12, false);
        uiKeyState.put(GLFW.GLFW_KEY_F12, panicPressed);
        if (panicPressed && !panicWasPressed) {
            PanicModule.activate();
            return;
        }
        boolean screenOpen = client.currentScreen != null;

        handleUiToggle(window, () -> {
            if (client.currentScreen instanceof ClickGuiScreen gui) {
                gui.requestClose();
            } else if (!screenOpen) {
                client.setScreen(new ClickGuiScreen());
            }
        });
    }

    public static void resetInputStates() {
        previousKeyState.replaceAll((key, pressed) -> false);
        uiKeyState.clear();
        uiKeyState.put(GLFW.GLFW_KEY_RIGHT_SHIFT, true);
        uiKeyState.put(GLFW.GLFW_KEY_F12, true);
        suppressKeybindPollOnce = true;
    }

    private static void handleUiToggle(long window, Runnable action) {
        boolean pressed = GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS;
        boolean wasPressed = uiKeyState.getOrDefault(GLFW.GLFW_KEY_RIGHT_SHIFT, false);
        if (pressed && !wasPressed) {
            action.run();
        }
        uiKeyState.put(GLFW.GLFW_KEY_RIGHT_SHIFT, pressed);
    }

    private void registerBuiltInModules() {
        // HUD
        MODULES.register(new com.necrozd.client.modules.hud.HudModule());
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