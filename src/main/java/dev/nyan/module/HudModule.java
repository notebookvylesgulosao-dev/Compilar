package dev.nyan.module;

import dev.nyan.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Elemento móvel; posição salva em milésimos da tela. */
public abstract class HudModule extends Module {
    private final int defX, defY;
    public int width = 60, height = 14;

    protected HudModule(String id, String pt, String en, int tab, int x, int y) { super(id, pt, en, tab); defX = x; defY = y; }

    public int x(int screen) { return Math.max(0, Math.min(screen - width, Config.get().values.getOrDefault(id + ".x", defX) * screen / 1000)); }
    public int y(int screen) { return Math.max(0, Math.min(screen - height, Config.get().values.getOrDefault(id + ".y", defY) * screen / 1000)); }
    public void move(int x, int y, int sw, int sh) {
        Config.get().values.put(id + ".x", Math.round(x * 1000f / sw));
        Config.get().values.put(id + ".y", Math.round(y * 1000f / sh));
    }
    /** preview = true no editor, para mostrar o elemento mesmo sem dados. */
    public abstract void render(DrawContext c, MinecraftClient mc, int x, int y, boolean preview);

    protected void label(DrawContext c, MinecraftClient mc, String text, int x, int y) {
        c.fill(x, y, x + mc.textRenderer.getWidth(text) + 8, y + 13, 0x90201830);
        c.drawText(mc.textRenderer, text, x + 4, y + 3, 0xFFE9D5FF, true);
    }
}
