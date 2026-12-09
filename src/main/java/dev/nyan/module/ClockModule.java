package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Relógio do dispositivo (não é o horário do mundo). */
public class ClockModule extends StyledHud {
    public ClockModule() {
        super("clock", "Clock", 880, 10);
        choice("format", "Formato", "Format", 0, "24h", "12h");
        choice("seconds", "Segundos", "Seconds", 1, "Off", "On");
    }

    @Override protected int[] content(DrawContext c, MinecraftClient mc, boolean preview) {
        String pattern = (get("format") == 0 ? "HH:mm" : "hh:mm") + (get("seconds") == 1 ? ":ss" : "") + (get("format") == 1 ? " a" : "");
        return lines(c, mc, List.of(LocalTime.now().format(DateTimeFormatter.ofPattern(pattern, Locale.US))));
    }
}
