package com.necrozd.client.command;

import com.necrozd.client.core.RenderBudget;
import java.util.Locale;

/** On-demand render and tick telemetry; formatting never runs in a hot path. */
public final class PerfCommand extends Command {
    public PerfCommand() {
        super("perf", "perf", "Show frame/tick budget and pooled framebuffer usage.",
                "Показать EMA кадра/тика, quality-tier и бюджет framebuffer.");
    }

    @Override
    public void execute(String[] args) {
        double frame = RenderBudget.frameEmaMs();
        double tick = RenderBudget.tickEmaMs();
        double vramMb = RenderBudget.estimatedFramebufferBytes() / 1048576.0D;
        CommandManager.info(String.format(Locale.ROOT,
                "Perf: frame %.2f ms EMA | tick %.3f ms EMA | tier %s",
                frame, tick, RenderBudget.tier().name()));
        CommandManager.info(String.format(Locale.ROOT,
                "Render: %d passes/frame | FBO %d/%d | pool %dx%d | VRAM %.2f MiB",
                RenderBudget.passesLastFrame(), RenderBudget.activeFramebuffers(),
                RenderBudget.poolTargets(), RenderBudget.poolWidth(),
                RenderBudget.poolHeight(), vramMb));
    }
}
