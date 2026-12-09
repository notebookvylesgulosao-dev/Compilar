package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.util.List;

/** Somente X, Y e Z (posição do bloco). */
public class CoordinatesModule extends StyledHud {
    public CoordinatesModule() {
        super("coords", "Coordinates", 10, 130);
        choice("layout", "Layout", "Layout", 0, "Line", "Column");
    }

    @Override protected int[] content(DrawContext c, MinecraftClient mc, boolean preview) {
        if (mc.player == null) return preview ? lines(c, mc, List.of("X: 0  Y: 64  Z: 0")) : new int[]{0, 0};
        var p = mc.player.getBlockPos();
        String x = "X: " + p.getX(), y = "Y: " + p.getY(), z = "Z: " + p.getZ();
        return lines(c, mc, get("layout") == 0 ? List.of(x + "  " + y + "  " + z) : List.of(x, y, z));
    }
}
