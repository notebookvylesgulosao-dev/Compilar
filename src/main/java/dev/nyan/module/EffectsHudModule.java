package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.util.ArrayList;

public class EffectsHudModule extends StyledHud {
    public EffectsHudModule() {
        super("effects", "Effects HUD", 10, 300);
        choice("level", "Mostrar nível", "Show level", 1, "Off", "On");
        choice("time", "Mostrar tempo", "Show time", 1, "Off", "On");
    }

    @Override protected int[] content(DrawContext c, MinecraftClient mc, boolean preview) {
        var out = new ArrayList<String>();
        if (mc.player != null) for (var e : mc.player.getStatusEffects()) {
            String s = e.getEffectType().value().getName().getString();
            if (get("level") == 1) s += " " + (e.getAmplifier() + 1);
            int sec = e.getDuration() / 20;
            if (get("time") == 1) s += "  " + (e.isInfinite() ? "∞" : sec / 60 + ":" + String.format("%02d", sec % 60));
            out.add(s);
        }
        if (preview && out.isEmpty()) out.add("Speed 2  1:30");
        return lines(c, mc, out);
    }
}
