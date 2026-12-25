package com.necrozd.client.modules.render;

import com.necrozd.client.core.BooleanSetting;
import com.necrozd.client.core.Module;
import com.necrozd.client.core.ModuleCategory;
import com.necrozd.client.core.NumberSetting;
import net.minecraft.client.MinecraftClient;

/**
 * Wallhack (chams) v2. Pure render-layer module: draws entity models through
 * terrain with depth test forced to GL_ALWAYS during our own synchronized draw.
 * Zero packets, zero network channels, no vanilla option is ever modified.
 */
public final class WallhackModule extends Module {

    public static volatile boolean passActive = false;
    private static volatile boolean espRequested;
    public static void setEspRequested(boolean requested) { espRequested = requested; }
    public static boolean isEspRequested() { return espRequested; }

    private final BooleanSetting players = add(new BooleanSetting(
            "players", "Players", "Игроки",
            "Show players through walls.", "Показывать игроков сквозь стены.", true));
    private final BooleanSetting monsters = add(new BooleanSetting(
            "monsters", "Monsters", "Монстры",
            "Show hostile mobs through walls.", "Показывать мобов сквозь стены.", true));
    private final BooleanSetting animals = add(new BooleanSetting(
            "animals", "Animals", "Животные",
            "Show animals through walls.", "Показывать животных сквозь стены.", false));
    private final BooleanSetting occludedOnly = add(new BooleanSetting(
            "occluded_only", "Occluded Only", "Только за стенами",
            "Skip entities in plain sight (no overdraw, looks cleaner).",
            "Пропускать сущности в прямой видимости, без перерисовки.", true));
    private final BooleanSetting skipFriends = add(new BooleanSetting(
            "skip_friends", "Skip Friends", "Пропускать друзей",
            "Never render friends through walls.", "Не показывать друзей сквозь стены.", true));
    private final BooleanSetting skipStaff = add(new BooleanSetting(
            "skip_staff", "Skip Staff", "Пропускать стафф",
            "Never render marked staff through walls.", "Не показывать отмеченных стафф.", true));
    private final NumberSetting maxDistance = add(NumberSetting.ofInt(
            "max_distance", "Max Distance", "Дистанция",
            "Render distance cap in blocks.", "Ограничение дальности в блоках.",
            128, 16, 512, "m"));

    private static WallhackModule instance;

    public WallhackModule() {
        super("wallhack", "Wallhack", "Воллхак",
                "Renders living entity models through walls.",
                "Рисует модели сущностей сквозь стены.",
                ModuleCategory.RENDER, false);
        instance = this;
    }

    @Override
    public void onEnable() {
        WallhackRenderer.invalidateCache();
    }

    @Override
    public void onDisable() {
        WallhackRenderer.invalidateCache();
    }

    @Override
    public void onShutdown() {
        WallhackRenderer.release();
    }

    /** Called from EspRenderer BEFORE any global RenderSystem state changes. */
    public static void render(MinecraftClient client, net.minecraft.client.util.math.MatrixStack matrices,
                              net.minecraft.client.render.Camera camera, float tickDelta) {
        WallhackModule module = instance;
        if (module == null || (!module.isEnabled() && !espRequested) || passActive) {
            return;
        }
        WallhackRenderer.render(client, matrices, camera, tickDelta, module);
    }

    boolean wantPlayers() { return players.get(); }
    boolean wantMonsters() { return monsters.get(); }
    boolean wantAnimals() { return animals.get(); }
    boolean occludedOnly() { return occludedOnly.get(); }
    boolean skipFriends() { return skipFriends.get(); }
    boolean skipStaff() { return skipStaff.get(); }
    int maxDistance() { return maxDistance.getInt(); }
}