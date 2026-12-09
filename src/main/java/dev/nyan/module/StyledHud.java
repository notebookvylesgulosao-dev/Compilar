package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** HUD com aparência configurável (tamanho, cor, fundo). A posição é ajustada no HUD Editor. */
public abstract class StyledHud extends HudModule {
    private static final int[] COLORS = {0xFFE9D5FF, 0xFFFFFFFF, 0xFFA855F7, 0xFF22C55E, 0xFFEF4444, 0xFF22D3EE, 0xFFFACC15};

    protected StyledHud(String id, String name, int x, int y) {
        this(id, name, x, y, 2);
    }

    protected StyledHud(String id, String name, int x, int y, int tab) {
        super(id, name, name, tab, x, y);
        keybind = true;
        number("scale", "Tamanho (%)", "Size (%)", 100, 50, 200, 10);
        choice("color", "Cor do texto", "Text color", 0, "Lilac", "White", "Purple", "Green", "Red", "Cyan", "Yellow");
        number("bg", "Fundo (%)", "Background (%)", 60, 0, 100, 10);
    }

    protected int color() { return COLORS[get("color")]; }

    /** Desenha a partir de (0,0) sem escala e devolve {largura, altura}; {0,0} = nada a mostrar. */
    protected abstract int[] content(DrawContext c, MinecraftClient mc, boolean preview);

    protected void background(DrawContext c, int w, int h) {
        if (get("bg") > 0) c.fill(0, 0, w, h, (get("bg") * 255 / 100) << 24 | 0x201830);
    }

    protected int[] lines(DrawContext c, MinecraftClient mc, java.util.List<String> text) {
        if (text.isEmpty()) return new int[]{0, 0};
        int w = 0;
        for (String s : text) w = Math.max(w, mc.textRenderer.getWidth(s) + 8);
        int h = text.size() * 11 + 3;
        background(c, w, h);
        for (int i = 0; i < text.size(); i++) c.drawText(mc.textRenderer, text.get(i), 4, 3 + i * 11, color(), true);
        return new int[]{w, h};
    }

    @Override
    public final void render(DrawContext c, MinecraftClient mc, int x, int y, boolean preview) {
        float scale = get("scale") / 100f;
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        c.getMatrices().scale(scale, scale);
        int[] size = content(c, mc, preview);
        c.getMatrices().popMatrix();
        if (size[0] > 0) { width = Math.round(size[0] * scale); height = Math.round(size[1] * scale); }
    }
}
