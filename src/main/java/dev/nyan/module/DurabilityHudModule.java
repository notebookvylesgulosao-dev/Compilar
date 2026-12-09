package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import java.util.ArrayList;

/** Durabilidade dos itens nas mãos (a armadura fica no Armor HUD). */
public class DurabilityHudModule extends StyledHud {
    public DurabilityHudModule() {
        super("durability", "Durability HUD", 560, 700);
        choice("offhand", "Mão secundária", "Offhand", 1, "Off", "On");
        choice("format", "Formato", "Format", 0, "Number", "Percent");
        number("warn", "Alerta abaixo (%)", "Warn below (%)", 20, 5, 50, 5);
    }

    @Override protected int[] content(DrawContext c, MinecraftClient mc, boolean preview) {
        var stacks = new ArrayList<ItemStack>();
        if (preview) stacks.add(new ItemStack(Items.DIAMOND_SWORD));
        else if (mc.player != null) {
            if (mc.player.getMainHandStack().isDamageable()) stacks.add(mc.player.getMainHandStack());
            if (get("offhand") == 1 && mc.player.getOffHandStack().isDamageable()) stacks.add(mc.player.getOffHandStack());
        }
        if (stacks.isEmpty()) return new int[]{0, 0};
        background(c, 70, stacks.size() * 18 + 2);
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack s = stacks.get(i);
            int left = s.getMaxDamage() - s.getDamage(), percent = left * 100 / s.getMaxDamage();
            c.drawItem(s, 2, 2 + i * 18);
            c.drawText(mc.textRenderer, get("format") == 0 ? String.valueOf(left) : percent + "%", 23, 6 + i * 18,
                    percent <= get("warn") ? 0xFFEF4444 : color(), true);
        }
        return new int[]{70, stacks.size() * 18 + 2};
    }
}
