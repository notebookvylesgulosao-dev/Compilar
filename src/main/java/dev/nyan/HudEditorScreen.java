package dev.nyan;

import dev.nyan.module.HudModule;
import dev.nyan.module.Modules;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class HudEditorScreen extends Screen {
    private final Screen parent;
    private HudModule dragging;
    private double dx, dy;
    private boolean grid;

    public HudEditorScreen(Screen parent) { super(Text.literal("HUD Editor")); this.parent = parent; }

    private Text gridText() { return Text.literal((Config.get().english ? "Grid: " : "Grade: ") + (grid ? "ON" : "OFF")); }

    @Override protected void init() {
        addDrawableChild(ButtonWidget.builder(gridText(), b -> { grid = !grid; b.setMessage(gridText()); })
                .dimensions(width / 2 - 50, height / 2 - 10, 100, 20).build());
    }
    @Override public void renderBackground(DrawContext c, int mx, int my, float d) { c.fill(0, 0, width, height, 0x60100820); }

    @Override public void render(DrawContext c, int mx, int my, float delta) {
        super.render(c, mx, my, delta);
        if (grid) {
            for (int x = 0; x < width; x += 10) c.fill(x, 0, x + 1, height, 0x30A855F7);
            for (int y = 0; y < height; y += 10) c.fill(0, y, width, y + 1, 0x30A855F7);
        }
        for (var m : Modules.ALL) if (m instanceof HudModule h && h.enabled()) {
            int x = h.x(width), y = h.y(height);
            h.render(c, client, x, y, true);
            c.drawStrokedRectangle(x - 1, y - 1, h.width + 2, h.height + 2, 0xFFA855F7);
        }
        c.drawCenteredTextWithShadow(textRenderer, Config.get().english ? "Drag enabled HUD elements. Esc to return."
                : "Arraste os elementos ativos. Esc para voltar.", width / 2, height / 2 - 24, 0xFFFFFFFF);
    }
    @Override public boolean mouseClicked(Click click, boolean doubled) {
        if (super.mouseClicked(click, doubled)) return true;
        double mx = Mouses.x(client), my = Mouses.y(client);
        for (var m : Modules.ALL) if (m instanceof HudModule h && h.enabled()) {
            int x = h.x(width), y = h.y(height);
            if (mx >= x && mx < x + h.width && my >= y && my < y + h.height) { dragging = h; dx = mx - x; dy = my - y; return true; }
        }
        return false;
    }
    @Override public boolean mouseDragged(Click click, double ox, double oy) {
        if (dragging == null) return false;
        double mx = Mouses.x(client), my = Mouses.y(client);
        int x = (int) (mx - dx), y = (int) (my - dy);
        if (grid) { x = Math.round(x / 10f) * 10; y = Math.round(y / 10f) * 10; }
        dragging.move(Math.max(0, x), Math.max(0, y), width, height);
        return true;
    }
    @Override public boolean mouseReleased(Click click) {
        dragging = null;
        Config.save();
        return super.mouseReleased(click);
    }
    @Override public void close() { Config.save(); client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}
