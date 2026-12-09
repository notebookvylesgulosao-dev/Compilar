package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class IndicatorsModule extends HudModule {
    public IndicatorsModule() {
        super("indicators", "Indicador de Sprint", "Sprint Indicator", 2, 10, 220);
        width = 70;
    }
    @Override public void render(DrawContext c, MinecraftClient mc, int x, int y, boolean preview) {
        if (mc.player != null || preview)
            label(c, mc, "Sprint: " + (mc.player != null && mc.player.isSprinting() ? "ON" : "OFF"), x, y);
    }
}
