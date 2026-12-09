package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import java.util.ArrayList;
import java.util.List;

/** Aparece só quando alguma peça está com pouca durabilidade. */
public class ArmorStatusModule extends AlertHud {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public ArmorStatusModule() {
        super("armorstatus", "Armor Status", 440, 650);
        number("warn", "Alerta abaixo (%)", "Warn below (%)", 20, 5, 50, 5);
        choice("missing", "Avisar peça faltando", "Warn missing", 0, "Off", "On");
    }

    private List<String> problems(MinecraftClient mc) {
        var out = new ArrayList<String>();
        if (mc.player == null) return out;
        for (var slot : SLOTS) {
            var s = mc.player.getEquippedStack(slot);
            if (s.isEmpty()) {
                if (get("missing") == 1) out.add("Sem peça: " + slot.getName());
            } else if (s.isDamageable()) {
                int percent = (s.getMaxDamage() - s.getDamage()) * 100 / s.getMaxDamage();
                if (percent <= get("warn")) out.add(s.getName().getString() + " " + percent + "%");
            }
        }
        return out;
    }

    @Override public void tick(MinecraftClient mc) { alert(mc, !problems(mc).isEmpty()); }

    @Override protected int[] content(DrawContext c, MinecraftClient mc, boolean preview) {
        return lines(c, mc, preview ? List.of("Armor Status") : problems(mc));
    }
}
