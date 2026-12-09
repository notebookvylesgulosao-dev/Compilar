package dev.nyan.module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class FpsModule extends HudModule {
    public FpsModule() { super("fps", "FPS", "FPS", 2, 10, 10); }
    @Override public void render(DrawContext c, MinecraftClient mc, int x, int y, boolean preview) {
        label(c, mc, mc.getCurrentFps() + " FPS", x, y);
    }
}
