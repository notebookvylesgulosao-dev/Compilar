package dev.nyan.module;
import net.minecraft.client.gui.DrawContext;

public class CrosshairModule extends Module {
    private static final int[] COLORS = {0xFFA855F7, 0xFFFFFFFF, 0xFF22C55E, 0xFFEF4444, 0xFF22D3EE};
    public CrosshairModule() {
        super("crosshair", "Crosshair", "Crosshair", 1);
        choice("shape", "Formato", "Shape", 0, "Cross", "Custom");
        number("size", "Tamanho", "Size", 5, 1, 15, 1);
        number("thick", "Espessura", "Thickness", 1, 1, 5, 1);
        number("gap", "Espaço", "Gap", 2, 0, 10, 1);
        choice("color", "Cor", "Color", 0, "Purple", "White", "Green", "Red", "Cyan");
        // Usados apenas no formato Custom
        choice("top", "Custom: cima", "Custom: top", 0, "Off", "On");
        choice("bottom", "Custom: baixo", "Custom: bottom", 1, "Off", "On");
        choice("sides", "Custom: lados", "Custom: sides", 1, "Off", "On");
        choice("dot", "Custom: ponto", "Custom: dot", 1, "Off", "On");
    }
    public void draw(DrawContext c) {
        int x = c.getScaledWindowWidth() / 2, y = c.getScaledWindowHeight() / 2;
        int s = get("size"), t = get("thick"), g = get("gap"), col = COLORS[get("color")], o = t / 2;
        boolean custom = get("shape") == 1;
        if (!custom || get("top") == 1) c.fill(x - o, y - g - s, x - o + t, y - g, col);
        if (!custom || get("bottom") == 1) c.fill(x - o, y + g + 1, x - o + t, y + g + 1 + s, col);
        if (!custom || get("sides") == 1) {
            c.fill(x - g - s, y - o, x - g, y - o + t, col);
            c.fill(x + g + 1, y - o, x + g + 1 + s, y - o + t, col);
        }
        if (custom && get("dot") == 1) c.fill(x - o, y - o, x - o + t, y - o + t, col);
    }
}
