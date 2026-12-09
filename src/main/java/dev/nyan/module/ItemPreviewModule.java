package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import dev.nyan.mixin.HandledScreenAccessor;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.component.DataComponentTypes;

/** Item ampliado ao lado do inventário, com durabilidade e total. (Conteúdo de shulker: Container Preview.) */
public class ItemPreviewModule extends PlayerModule {
    public ItemPreviewModule() {
        super("itempreview", "Item Preview");
        number("zoom", "Ampliação", "Zoom", 3, 2, 6, 1);
        choice("side", "Lado", "Side", 0, "Left", "Right");
        onOff("durability", "Durabilidade", "Durability", true);
        onOff("count", "Total no inventário", "Inventory total", true);
        number("bg", "Fundo (%)", "Background (%)", 80, 0, 100, 10);
    }

    public void draw(Screen screen, DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!enabled() || mc.player == null || !(screen instanceof HandledScreenAccessor access)) return;
        var slot = access.nyan$getFocusedSlot();
        if (slot == null || !slot.hasStack()) return;
        var s = slot.getStack();
        if (s.get(DataComponentTypes.CONTAINER) != null && dev.nyan.render.Render.CONTAINER_PREVIEW.enabled()) return;
        int zoom = get("zoom"), size = 16 * zoom, w = Math.max(size + 8, 76);
        int x = get("side") == 0 ? 4 : c.getScaledWindowWidth() - w - 4, y = c.getScaledWindowHeight() / 2 - size / 2;
        c.fill(x, y - 4, x + w, y + size + 28, (get("bg") * 255 / 100) << 24 | 0x201830);
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x + (w - size) / 2f, y);
        c.getMatrices().scale(zoom, zoom);
        c.drawItem(s, 0, 0);
        c.getMatrices().popMatrix();
        int line = y + size + 4;
        if (is("durability") && s.isDamageable()) {
            c.drawText(mc.textRenderer, (s.getMaxDamage() - s.getDamage()) + "/" + s.getMaxDamage(), x + 4, line, 0xFFE9D5FF, true);
            line += 11;
        }
        if (is("count")) {
            int total = 0;
            var inv = mc.player.getInventory();
            for (int i = 0; i < inv.size(); i++) if (inv.getStack(i).isOf(s.getItem())) total += inv.getStack(i).getCount();
            c.drawText(mc.textRenderer, "Total: " + total, x + 4, line, 0xFFE9D5FF, true);
        }
    }
}
