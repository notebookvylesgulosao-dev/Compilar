package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.util.ArrayList;
import java.util.List;

/** Aparece só quando um efeito está para acabar. */
public class PotionStatusModule extends AlertHud {
    public PotionStatusModule() {
        super("potionstatus", "Potion Status", 440, 600);
        number("warn", "Avisar faltando (s)", "Warn at (s)", 10, 5, 60, 5);
        choice("filter", "Efeitos", "Effects", 0, "Beneficial", "All");
    }

    private List<String> ending(MinecraftClient mc) {
        var out = new ArrayList<String>();
        if (mc.player != null) for (var e : mc.player.getStatusEffects()) {
            if (e.isInfinite() || e.getDuration() > get("warn") * 20) continue;
            if (get("filter") == 0 && !e.getEffectType().value().isBeneficial()) continue;
            out.add(e.getEffectType().value().getName().getString() + " acaba em " + e.getDuration() / 20 + "s");
        }
        return out;
    }

    @Override public void tick(MinecraftClient mc) { alert(mc, !ending(mc).isEmpty()); }

    @Override protected int[] content(DrawContext c, MinecraftClient mc, boolean preview) {
        return lines(c, mc, preview ? List.of("Potion Status") : ending(mc));
    }
}
