package dev.nyan.render;

import dev.nyan.mixin.HandledScreenAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.util.collection.DefaultedList;

/** Grade 9x3 do conteúdo de um item com inventário (ex.: shulker) ao passar o mouse sobre ele. */
public class ContainerPreview extends RenderModule {
    ContainerPreview() {
        super("containerpreview", "Container Preview");
        number("scale", "Tamanho (%)", "Size (%)", 100, 50, 150, 10);
        number("bg", "Fundo (%)", "Background (%)", 90, 20, 100, 10);
        color("color", "Cor da borda", "Border color", 0);
    }

    public void draw(Screen screen, DrawContext c, int mx, int my) {
        if (!enabled() || !(screen instanceof HandledScreenAccessor accessor)) return;
        var slot = accessor.nyan$getFocusedSlot();
        if (slot == null || !slot.hasStack()) return;
        var container = slot.getStack().get(DataComponentTypes.CONTAINER);
        if (container == null) return;
        var items = DefaultedList.ofSize(27, ItemStack.EMPTY);
        container.copyTo(items);
        float scale = value("scale") / 100f;
        int w = 9 * 18 + 6, h = 3 * 18 + 6;
        // à esquerda do cursor, para não ficar embaixo do tooltip
        float x = Math.max(2, mx - w * scale - 8);
        float y = Math.max(2, Math.min(my - 12, c.getScaledWindowHeight() - h * scale - 2));
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        c.getMatrices().scale(scale, scale);
        c.fill(0, 0, w, h, argb("color"));
        c.fill(1, 1, w - 1, h - 1, (value("bg") * 255 / 100) << 24 | 0x201830);
        var text = MinecraftClient.getInstance().textRenderer;
        for (int i = 0; i < 27; i++) {
            ItemStack s = items.get(i);
            if (s.isEmpty()) continue;
            int px = 4 + i % 9 * 18, py = 4 + i / 9 * 18;
            c.drawItem(s, px, py);
            c.drawStackOverlay(text, s, px, py);
        }
        c.getMatrices().popMatrix();
    }
}
