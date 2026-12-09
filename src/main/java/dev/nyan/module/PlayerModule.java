package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import dev.nyan.Config;

/** Base da aba Player. */
public abstract class PlayerModule extends Module {
    protected PlayerModule(String id, String name) { super(id, name, name, 8); keybind = true; }
    protected void onOff(String key, String pt, String en, boolean def) { choice(key, pt, en, def ? 1 : 0, "Off", "On"); }
    protected boolean is(String key) { return get(key) == 1; }
    /** Em jogo, sem tela aberta e sem um bot controlando a hotbar. */
    protected static boolean free(MinecraftClient mc) {
        return mc.player != null && mc.world != null && mc.interactionManager != null && mc.currentScreen == null
                && mc.player.isAlive() && !mc.player.isSpectator() && !Config.get().bot && !Config.get().smBot;
    }
}
