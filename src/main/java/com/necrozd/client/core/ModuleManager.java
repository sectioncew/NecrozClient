package com.necrozd.client.core;

import com.necrozd.client.NecrozDLCClient;
import com.necrozd.client.util.HudDraw;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.util.math.MatrixStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class ModuleManager {

    public static final class HudBox {
        public boolean valid;
        public String moduleId;
        public int baseX;
        public int baseY;
        public int baseWidth;
        public int baseHeight;
        public int x;
        public int y;
        public int width;
        public int height;
        public float scale = 1.0F;
    }

    private final Registry<Module> modules = new Registry<>(Module::getId);
    private final Set<String> displayNames = new HashSet<>();
    private final Map<String, HudBox> hudBoxes = new HashMap<>();

    private volatile List<Module> allView = List.of();
    private volatile List<Module> tickView = List.of();
    private volatile List<Module> renderView = List.of();

    private volatile long revision;
    private long snapshotRevision = -1L;

    public boolean register(Module module) {
        if (module == null) return false;
        String id = module.getId();
        if (modules.get(id) != null) {
            NecrozDLCClient.LOGGER.warn("[necrozd] duplicate module id '{}', registration rejected", id);
            return false;
        }
        String nameKey = module.getEnglishName().toLowerCase(Locale.ROOT);
        if (!displayNames.add(nameKey)) {
            NecrozDLCClient.LOGGER.warn("[necrozd] duplicate module name '{}', registration rejected", module.getEnglishName());
            return false;
        }
        module.ensureKeybindSetting();
        module.setChangeListener(this::onModuleChanged);
        if (!modules.register(module)) return false;
        allView = List.copyOf(modules.values());
        revision++;
        return true;
    }

    private void onModuleChanged() {
        revision++;

    }

    public Module byId(String id) {
        String normalized = Module.toId(id);
        if ("neuro_aura".equals(normalized) || "aim_assist".equals(normalized)
                || "trigger_bot".equals(normalized)) normalized = "kill_aura";
        return modules.get(normalized);
    }

    public List<Module> all() { return allView; }

    public List<Module> byCategory(ModuleCategory category) {
        List<Module> result = new ArrayList<>();
        for (Module module : allView) {
            if (module.getCategory() == category) result.add(module);
        }
        return result;
    }

    public int size() { return modules.size(); }

    /** Monotonic change counter, safe for cheap cache invalidation in hot paths. */
    public long revision() { return revision; }

    public int enabledCount() {
        int count = 0;
        for (Module module : allView) {
            if (module.isEnabled()) count++;
        }
        return count;
    }

    public HudBox hudBox(String moduleId) {
        HudBox box = hudBoxes.get(Module.toId(moduleId));
        return box != null && box.valid ? box : null;
    }

    /** Read-only view for the chat drag editor (no reflection needed). */
    public Map<String, HudBox> hudBoxesView() {
        return java.util.Collections.unmodifiableMap(hudBoxes);
    }

    private void ensureSnapshots() {
        long current = revision;
        if (current == snapshotRevision) return;
        List<Module> ticking = new ArrayList<>();
        List<Module> rendering = new ArrayList<>();
        for (Module module : modules.values()) {
            if (!module.isEnabled()) continue;
            ticking.add(module);
            if (module.isHud()) rendering.add(module);
        }
        tickView = List.copyOf(ticking);
        renderView = List.copyOf(rendering);
        snapshotRevision = current;
    }

    public void tickAll(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) return;
        ensureSnapshots();
        long budgetStart = System.nanoTime();
        for (Module module : tickView) {
            if (!module.isEnabled()) continue;
            if (com.necrozd.client.modules.misc.FlagDetectorModule.shouldPause(module.getId())) continue;
            try {
                module.onTick(client);
            } catch (Exception e) {
                isolate(module, "tick", e);
            }
        }
        com.necrozd.client.core.RenderBudget.recordTick(System.nanoTime() - budgetStart);
    }

    public void renderAll(DrawContext context, RenderTickCounter tickCounter) {
        // Invalidate every box before re-capturing: disabled modules and widgets
        // that early-return this frame must not stay hoverable in the chat editor.
        for (HudBox box : hudBoxes.values()) {
            box.valid = false;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.world == null || client.options.hudHidden) return;
        ensureSnapshots();
        ClientPreferences preferences = ClientPreferences.get();
        int screenWidth = context.getScaledWindowWidth();
        int screenHeight = context.getScaledWindowHeight();
        for (Module module : renderView) {
            if (!module.isEnabled()) continue;
            try {
                renderWidget(context, tickCounter, module, preferences, screenWidth, screenHeight);
            } catch (Exception e) {
                isolate(module, "render", e);
            }
        }
    }

    private void renderWidget(DrawContext context, RenderTickCounter tickCounter, Module module,
                              ClientPreferences preferences, int screenWidth, int screenHeight) {
        HudBox box = hudBoxes.computeIfAbsent(module.getId(), key -> new HudBox());
        // Read the scale from preferences every frame. box.valid is cleared at
        // the start of renderAll, so it cannot be used to decide whether the
        // previous frame produced bounds.
        float scale = (float) preferences.hudScale(module.getId());
        if (box.baseWidth > 0 && box.baseHeight > 0) {
            float maxScaleX = Math.max(0.05F, (screenWidth - 4.0F) / box.baseWidth);
            float maxScaleY = Math.max(0.05F, (screenHeight - 4.0F) / box.baseHeight);
            scale = Math.min(scale, Math.min(maxScaleX, maxScaleY));
        }
        boolean transformed = scale != 1.0F && box.baseWidth > 0 && box.baseHeight > 0;

        int offsetX = 0;
        int offsetY = 0;
        if (transformed) {
            int scaledWidth = Math.round(box.baseWidth * scale);
            int scaledHeight = Math.round(box.baseHeight * scale);
            if (box.baseX + scaledWidth > screenWidth - 2) offsetX = (screenWidth - 2) - (box.baseX + scaledWidth);
            if (box.baseY + scaledHeight > screenHeight - 2) offsetY = (screenHeight - 2) - (box.baseY + scaledHeight);
            if (box.baseX + offsetX < 2) offsetX = 2 - box.baseX;
            if (box.baseY + offsetY < 2) offsetY = 2 - box.baseY;
        }

        MatrixStack matrices = context.getMatrices();
        if (transformed) {
            matrices.push();
            matrices.translate(box.baseX + offsetX, box.baseY + offsetY, 0.0D);
            matrices.scale(scale, scale, 1.0F);
            matrices.translate(-box.baseX, -box.baseY, 0.0D);
        }
        HudDraw.armWidgetCapture();
        try {
            module.onRender(context, tickCounter);
        } finally {
            HudDraw.disarmWidgetCapture();
            if (transformed) matrices.pop();
        }

        if (HudDraw.hasCapturedWidget()) {
            box.moduleId = module.getId();
            box.baseX = HudDraw.capturedX();
            box.baseY = HudDraw.capturedY();
            box.baseWidth = HudDraw.capturedWidth();
            box.baseHeight = HudDraw.capturedHeight();
            box.x = box.baseX + offsetX;
            box.y = box.baseY + offsetY;
            box.width = Math.round(box.baseWidth * scale);
            box.height = Math.round(box.baseHeight * scale);
            box.valid = true;
            // Use configured HUD scale; render transform is applied above.
            box.scale = scale;
        } else {
            box.valid = false;
        }
    }

    public void onWorldChange() {
        for (Module module : allView) {
            try {
                module.onWorldChange();
            } catch (Exception e) {
                NecrozDLCClient.LOGGER.error("[necrozd] module '{}' failed during world transition", module.getId(), e);
            }
        }
    }

    public void shutdownAll() {
        List<Module> snapshot = allView;
        for (int i = snapshot.size() - 1; i >= 0; i--) {
            Module module = snapshot.get(i);
            if (module instanceof com.necrozd.client.modules.misc.PanicModule) {
                try { module.onShutdown(); }
                catch (Exception e) {
                    NecrozDLCClient.LOGGER.error("[necrozd] Panic module failed during shutdown", e);
                }
                continue;
            }
            try {
                if (module.isEnabled()) module.setEnabled(false);
            } catch (Exception e) {
                NecrozDLCClient.LOGGER.error("[necrozd] module '{}' failed during shutdown disable", module.getId(), e);
            }
            try {
                module.onShutdown();
            } catch (Exception e) {
                NecrozDLCClient.LOGGER.error("[necrozd] module '{}' failed during shutdown", module.getId(), e);
            }
        }
        NecrozDLCClient.EVENTS.clear();
        com.necrozd.client.util.RotationManager.reset();
        com.necrozd.client.util.TargetTracker.clear();
        com.necrozd.client.util.InventoryActionGuard.reset();
        com.necrozd.client.modules.render.StorageEspModule.clearCache();
        com.necrozd.client.modules.render.TrajectoriesModule.clearCache();
        com.necrozd.client.util.Notifications.dismissAll();
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && (client.currentScreen instanceof com.necrozd.client.gui.ClickGuiScreen
                || client.currentScreen instanceof com.necrozd.client.gui.HudEditorScreen)) {
            client.setScreen(null);
        }
        hudBoxes.clear();
        tickView = List.of();
        renderView = List.of();
        snapshotRevision = -1L;
    }

    private void isolate(Module module, String phase, Exception error) {
        NecrozDLCClient.LOGGER.error("[necrozd] module '{}' failed during {} and was disabled", module.getId(), phase, error);
        try {
            module.setEnabled(false);
        } catch (Exception nested) {
            NecrozDLCClient.LOGGER.error("[necrozd] module '{}' could not be disabled cleanly", module.getId(), nested);
        }
    }
}
