package dev.nyan.render;

import net.minecraft.client.MinecraftClient;

/** Muda só o horário visto pelo cliente (ver ClientWorldMixin). Ao desligar, o servidor ressincroniza. */
public class TimeChanger extends RenderModule {
    public TimeChanger() {
        super("timechanger", "Time Changer");
        number("hour", "Hora (0-23)", "Hour (0-23)", 12, 0, 23, 1);
        number("minute", "Minuto", "Minute", 0, 0, 50, 10);
    }
    /** No Minecraft, o tick 0 equivale a 06:00. */
    public long time() { return Math.floorMod(value("hour") - 6, 24) * 1000L + value("minute") * 1000L / 60; }
    @Override public void always(MinecraftClient mc) {
        if (enabled() && mc.world != null) mc.world.setTime(mc.world.getTime(), time(), false);
    }
}
