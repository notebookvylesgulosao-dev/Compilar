package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public class ArmorHudModule extends StyledHud {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    public ArmorHudModule() {
        super("armor", "Armor HUD", 400, 780);
        choice("layout", "Layout", "Layout", 0, "Horizontal", "Vertical");
        choice("info", "Durabilidade", "Durability", 0, "Bar", "Percent", "Off");
    }

    @Override protected int[] content(DrawContext c, MinecraftClient mc, boolean preview) {
        ItemStack[] sample = {new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE),
                new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS)};
        boolean vertical = get("layout") == 1;
        int info = get("info"), cellW = info == 1 ? (vertical ? 50 : 28) : 20, cellH = info == 1 && !vertical ? 28 : 21;
        int w = vertical ? cellW : cellW * 4, h = vertical ? cellH * 4 : cellH;
        if (mc.player == null && !preview) return new int[]{0, 0};
        background(c, w, h);
        for (int i = 0; i < 4; i++) {
            ItemStack s = preview ? sample[i] : mc.player.getEquippedStack(SLOTS[i]);
            if (s.isEmpty()) continue;
            int x = vertical ? 2 : i * cellW + (cellW - 16) / 2, y = vertical ? i * cellH + 2 : 2;
            c.drawItem(s, x, y);
            if (!s.isDamageable() || info == 2) continue;
            float left = 1f - (float) s.getDamage() / s.getMaxDamage();
            if (info == 0) {
                c.fill(x, y + 17, x + 16, y + 19, 0xFF201830);
                c.fill(x, y + 17, x + Math.round(16 * left), y + 19, left > 0.25f ? color() : 0xFFEF4444);
            } else {
                String t = Math.round(left * 100) + "%";
                c.drawText(mc.textRenderer, t, vertical ? x + 20 : x + 8 - mc.textRenderer.getWidth(t) / 2,
                        vertical ? y + 4 : y + 17, left > 0.25f ? color() : 0xFFEF4444, true);
            }
        }
        return new int[]{w, h};
    }
}
