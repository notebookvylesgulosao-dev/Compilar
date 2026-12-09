package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Items;
import java.util.List;

/** Aviso de mão secundária sem totem (a contagem é do Totem Counter). */
public class TotemWarningModule extends AlertHud {
    public TotemWarningModule() {
        super("totemwarning", "Totem Warning", 450, 360);
        choice("when", "Avisar", "Warn", 0, "Has spare", "Always");
    }
    private boolean missing(MinecraftClient mc) {
        if (mc.player == null || mc.player.isCreative() || mc.player.isSpectator()
                || mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) return false;
        if (get("when") == 1) return true;
        var inv = mc.player.getInventory();
        for (int i = 0; i < inv.size(); i++) if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) return true;
        return false;
    }
    @Override public void tick(MinecraftClient mc) { alert(mc, missing(mc)); }
    @Override protected int[] content(DrawContext c, MinecraftClient mc, boolean preview) {
        return lines(c, mc, preview || missing(mc) ? List.of("SEM TOTEM NA MÃO!") : List.of());
    }
}
