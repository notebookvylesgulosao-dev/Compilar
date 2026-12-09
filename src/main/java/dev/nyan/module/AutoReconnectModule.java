package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DisconnectedScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;

/** Reconecta ao último servidor quando a tela de desconexão aparece. Sair pelo menu não reconecta. */
public class AutoReconnectModule extends PlayerModule {
    private ServerInfo last;
    private int wait = -1, attempts, stable;

    public AutoReconnectModule() {
        super("autoreconnect", "Auto Reconnect");
        number("delay", "Espera (s)", "Delay (s)", 10, 5, 60, 5);
        number("max", "Tentativas", "Max attempts", 3, 1, 10, 1);
    }

    @Override public void always(MinecraftClient mc) {
        if (mc.world != null) {
            if (mc.getCurrentServerEntry() != null) last = mc.getCurrentServerEntry();
            else last = null;   // mundo local
            if (++stable > 600) attempts = 0;
            wait = -1;
            return;
        }
        stable = 0;
        if (!enabled() || last == null || !(mc.currentScreen instanceof DisconnectedScreen) || attempts >= get("max")) { wait = -1; return; }
        if (wait < 0) wait = get("delay") * 20;
        else if (wait-- == 0) {
            attempts++;
            ConnectScreen.connect(new TitleScreen(), mc, ServerAddress.parse(last.address), last, false, null);
        }
    }
}
