package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class ChatTimestampsModule extends PlayerModule {
    public ChatTimestampsModule() {
        super("timestamps", "Chat Timestamps");
        choice("format", "Formato", "Format", 0, "24h", "12h");
        onOff("seconds", "Segundos", "Seconds", false);
        choice("color", "Cor", "Color", 0, "Gray", "Dark gray", "Purple");
    }
    Text apply(Text message) {
        if (!enabled()) return message;
        String pattern = (get("format") == 0 ? "HH:mm" : "hh:mm") + (is("seconds") ? ":ss" : "") + (get("format") == 1 ? " a" : "");
        var color = new Formatting[]{Formatting.GRAY, Formatting.DARK_GRAY, Formatting.LIGHT_PURPLE}[get("color")];
        return Text.empty().append(Text.literal("[" + LocalTime.now().format(DateTimeFormatter.ofPattern(pattern, Locale.US)) + "] ").formatted(color)).append(message);
    }
}
