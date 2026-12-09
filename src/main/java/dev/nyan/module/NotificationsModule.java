package dev.nyan.module;
import java.util.ArrayList;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class NotificationsModule extends Module {
    private record Note(String text, long time) {}
    private final ArrayList<Note> notes = new ArrayList<>();
    public NotificationsModule() { super("notifications", "Notificações", "Notifications", 4); }
    public void push(String text) {
        if (!enabled()) return;
        notes.removeIf(n -> n.text.equals(text));
        notes.add(new Note(text, System.currentTimeMillis()));
        if (notes.size() > 4) notes.remove(0);
    }
    public void draw(DrawContext c, MinecraftClient mc) {
        notes.removeIf(n -> System.currentTimeMillis() - n.time > 2500);
        if (!enabled()) return;
        for (int i = 0; i < notes.size(); i++) {
            String t = notes.get(i).text;
            int x = c.getScaledWindowWidth() - mc.textRenderer.getWidth(t) - 18, y = 6 + i * 22;
            c.fill(x, y, c.getScaledWindowWidth() - 6, y + 19, 0xE0251C35);
            c.fill(x, y, x + 2, y + 19, 0xFFA855F7);
            c.drawText(mc.textRenderer, t, x + 7, y + 6, 0xFFF1EAFE, false);
        }
    }
}
