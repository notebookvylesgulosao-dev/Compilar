package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public class BetterChatModule extends PlayerModule {
    public BetterChatModule() {
        super("betterchat", "Better Chat");
        number("window", "Agrupar por (s)", "Group window (s)", 60, 10, 300, 10);
        choice("depth", "Procurar nas linhas", "Search lines", 1, "Last", "Last 5", "Last 20");
        choice("color", "Cor do contador", "Counter color", 0, "Gray", "Yellow", "Purple");
    }
    long window() { return get("window") * 1000L; }
    int depth() { return new int[]{1, 5, 20}[get("depth")]; }
    Text counter(int n) {
        return Text.literal(" (" + n + ")").formatted(new Formatting[]{Formatting.GRAY, Formatting.YELLOW, Formatting.LIGHT_PURPLE}[get("color")]);
    }
}
