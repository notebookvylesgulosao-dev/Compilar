package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.util.List;

public class LowHealthModule extends AlertHud {
    public LowHealthModule() {
        super("lowhealth", "Low Health Alert", 450, 400);
        number("hearts", "Avisar com corações", "Warn at hearts", 4, 1, 10, 1);
        choice("border", "Borda vermelha", "Red border", 1, "Off", "On");
    }
    private boolean low(MinecraftClient mc) {
        return mc.player != null && mc.player.isAlive() && !mc.player.isSpectator() && !mc.player.isCreative()
                && mc.player.getHealth() <= get("hearts") * 2;
    }
    @Override public void tick(MinecraftClient mc) { alert(mc, low(mc)); }
    public void border(DrawContext c, MinecraftClient mc) {
        if (!enabled() || get("border") == 0 || !low(mc)) return;
        int w = c.getScaledWindowWidth(), h = c.getScaledWindowHeight();
        for (int i = 0; i < 8; i++) c.drawStrokedRectangle(i, i, w - i * 2, h - i * 2, (110 - i * 12) << 24 | 0xEF4444);
    }
    @Override protected int[] content(DrawContext c, MinecraftClient mc, boolean preview) {
        return lines(c, mc, preview || low(mc) ? List.of("VIDA BAIXA!") : List.of());
    }
}
