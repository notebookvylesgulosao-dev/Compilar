package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import java.util.HashSet;
import java.util.Set;

/** Um som por pressionamento; a repetição de tecla segurada é ignorada. */
public class CreamKeysModule extends PlayerModule {
    private final Set<Integer> held = new HashSet<>();

    public CreamKeysModule() {
        super("creamkeys", "Cream Keys");
        choice("sound", "Som", "Sound", 0, "Creamy", "Thock", "Click");
        number("volume", "Volume (%)", "Volume (%)", 60, 10, 100, 10);
        number("pitch", "Tom (%)", "Pitch (%)", 100, 70, 130, 5);
        onOff("random", "Variar o tom", "Random pitch", true);
        choice("where", "Onde", "Where", 0, "All", "Game", "Screens");
        onOff("mouse", "Botões do mouse", "Mouse buttons", false);
    }

    /** code: tecla GLFW, ou -100 - botão para o mouse. action: 0 soltar, 1 pressionar, 2 repetir. */
    public void input(int code, int action) {
        if (action == 0) { held.remove(code); return; }
        if (action != 1 || !held.add(code) || !enabled() || code <= -100 && !is("mouse")) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (get("where") == 1 && mc.currentScreen != null || get("where") == 2 && mc.currentScreen == null) return;
        String name = new String[]{"creamy", "thock", "click"}[get("sound")];
        float pitch = get("pitch") / 100f + (is("random") ? (float) (Math.random() * 0.1 - 0.05) : 0);
        mc.getSoundManager().play(PositionedSoundInstance.ui(
                SoundEvent.of(Identifier.of("nyanclient", "key." + name)), pitch, get("volume") / 100f));
    }
}
