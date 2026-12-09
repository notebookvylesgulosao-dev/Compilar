package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public class TotemCounterModule extends AlertHud {
    public TotemCounterModule() {
        super("totemcounter", "Totem Counter", 520, 850);
        number("warn", "Alerta com <=", "Warn at <=", 1, 0, 10, 1);
    }

    private int count(MinecraftClient mc) {
        int n = 0;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.size(); i++) if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) n += inv.getStack(i).getCount();
        return n;
    }

    @Override public void tick(MinecraftClient mc) {
        if (mc.player != null) alert(mc, count(mc) <= get("warn"));
    }

    @Override protected int[] content(DrawContext c, MinecraftClient mc, boolean preview) {
        if (mc.player == null && !preview) return new int[]{0, 0};
        int n = mc.player == null ? 3 : count(mc);
        String t = String.valueOf(n);
        int w = 24 + mc.textRenderer.getWidth(t);
        background(c, w, 20);
        c.drawItem(new ItemStack(Items.TOTEM_OF_UNDYING), 2, 2);
        c.drawText(mc.textRenderer, t, 21, 6, n <= get("warn") ? 0xFFEF4444 : color(), true);
        return new int[]{w, 20};
    }
}
