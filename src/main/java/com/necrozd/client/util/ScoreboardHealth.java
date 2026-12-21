package com.necrozd.client.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.scoreboard.ReadableScoreboardScore;
import net.minecraft.scoreboard.ScoreHolder;
import net.minecraft.scoreboard.ScoreboardDisplaySlot;
import net.minecraft.scoreboard.ScoreboardObjective;

/** Reads the server-synchronized below-name score without creating or changing scores. */
public final class ScoreboardHealth {
    private ScoreboardHealth() {}

    /** @return scoreboard HP, or NaN when the server does not publish a below-name score. */
    public static float read(PlayerEntity player) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (player == null || client == null || client.world == null
                || player.getWorld() != client.world || !player.isAlive()) return Float.NaN;

        var scoreboard = client.world.getScoreboard();
        ScoreboardObjective objective = scoreboard.getObjectiveForSlot(ScoreboardDisplaySlot.BELOW_NAME);
        if (objective == null) return Float.NaN;

        ReadableScoreboardScore score = scoreboard.getScore(
                ScoreHolder.fromName(player.getGameProfile().getName()), objective);
        if (score == null || score.isLocked()) return Float.NaN;

        int value = score.getScore();
        return value >= 0 && value <= 2048 ? value : Float.NaN;
    }
}
