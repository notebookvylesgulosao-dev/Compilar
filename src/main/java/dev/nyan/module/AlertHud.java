package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;

public abstract class AlertHud extends StyledHud {
    private boolean alerted;

    protected AlertHud(String id, String name, int x, int y) {
        super(id, name, x, y, 8);
        choice("sound", "Som de alerta", "Alert sound", 1, "Off", "On");
    }

    /** Toca uma vez quando o alerta começa. */
    protected void alert(MinecraftClient mc, boolean active) {
        if (active && !alerted && get("sound") == 1)
            mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.2f, 0.6f));
        alerted = active;
    }
}
