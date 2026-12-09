package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.util.ArrayList;
import java.util.List;

/** Alerta para itens nas mãos (a armadura é do Armor Status). */
public class DurabilityAlertModule extends AlertHud {
    public DurabilityAlertModule() {
        super("durabilityalert", "Durability Alert", 440, 550);
        number("warn", "Alerta abaixo (%)", "Warn below (%)", 10, 5, 50, 5);
        choice("offhand", "Mão secundária", "Offhand", 1, "Off", "On");
    }
    private List<String> low(MinecraftClient mc) {
        var out = new ArrayList<String>();
        if (mc.player == null) return out;
        var stacks = get("offhand") == 1 ? List.of(mc.player.getMainHandStack(), mc.player.getOffHandStack()) : List.of(mc.player.getMainHandStack());
        for (var s : stacks) if (s.isDamageable()) {
            int percent = (s.getMaxDamage() - s.getDamage()) * 100 / s.getMaxDamage();
            if (percent <= get("warn")) out.add(s.getName().getString() + " quase quebrando: " + percent + "%");
        }
        return out;
    }
    @Override public void tick(MinecraftClient mc) { alert(mc, !low(mc).isEmpty()); }
    @Override protected int[] content(DrawContext c, MinecraftClient mc, boolean preview) {
        return lines(c, mc, preview ? List.of("Durability Alert") : low(mc));
    }
}
