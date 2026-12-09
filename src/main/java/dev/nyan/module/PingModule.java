package dev.nyan.module;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class PingModule extends HudModule {
    public PingModule() { super("ping", "Ping", "Ping", 2, 10, 70); }
    @Override public void render(DrawContext c, MinecraftClient mc, int x, int y, boolean preview) {
        var entry = mc.getNetworkHandler() == null || mc.player == null ? null : mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
        label(c, mc, (entry == null ? "--" : entry.getLatency()) + " ms", x, y);
    }
}
