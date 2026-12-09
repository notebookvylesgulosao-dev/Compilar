package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import java.util.ArrayList;

/** Total no inventário (incluindo a mão secundária). */
public class ItemCounterModule extends StyledHud {
    public ItemCounterModule() {
        super("itemcounter", "Item Counter", 620, 850);
        choice("crystal", "Cristais", "Crystals", 1, "Off", "On");
        choice("pearl", "Pérolas", "Pearls", 1, "Off", "On");
        choice("gapple", "Maçãs douradas", "Golden apples", 1, "Off", "On");
        choice("held", "Item na mão", "Held item", 0, "Off", "On");
    }

    @Override protected int[] content(DrawContext c, MinecraftClient mc, boolean preview) {
        var items = new ArrayList<Item>();
        if (get("crystal") == 1) items.add(Items.END_CRYSTAL);
        if (get("pearl") == 1) items.add(Items.ENDER_PEARL);
        if (get("gapple") == 1) { items.add(Items.GOLDEN_APPLE); items.add(Items.ENCHANTED_GOLDEN_APPLE); }
        if (get("held") == 1 && mc.player != null) {
            Item held = mc.player.getMainHandStack().getItem();
            if (held != Items.AIR && !items.contains(held)) items.add(held);
        }
        int x = 0;
        for (Item item : items) {
            int count = preview ? 8 : 0;
            if (!preview && mc.player != null) {
                var inv = mc.player.getInventory();
                for (int i = 0; i < inv.size(); i++) if (inv.getStack(i).isOf(item)) count += inv.getStack(i).getCount();
            }
            if (count == 0) continue;
            String t = String.valueOf(count);
            int w = 22 + mc.textRenderer.getWidth(t);
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(x, 0);
            background(c, w, 20);
            c.drawItem(new ItemStack(item), 2, 2);
            c.drawText(mc.textRenderer, t, 20, 6, color(), true);
            c.getMatrices().popMatrix();
            x += w + 2;
        }
        return new int[]{Math.max(0, x - 2), x == 0 ? 0 : 20};
    }
}
