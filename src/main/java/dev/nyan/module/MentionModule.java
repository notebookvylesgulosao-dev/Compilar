package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import java.util.regex.Pattern;

/** Destaca mensagens que citam seu nick (ignora as que começam com o seu próprio nome). */
public class MentionModule extends PlayerModule {
    public MentionModule() {
        super("mention", "Chat Mention Highlight");
        choice("color", "Cor do destaque", "Highlight color", 0, "Yellow", "Red", "Green", "Cyan", "Purple");
        onOff("bold", "Negrito", "Bold", false);
        onOff("sound", "Som", "Sound", true);
    }
    Text apply(Text message) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!enabled()) return message;
        String name = mc.getSession().getUsername(), raw = message.getString();
        String word = "(?<![A-Za-z0-9_])" + Pattern.quote(name) + "(?![A-Za-z0-9_])";
        if (!Pattern.compile(word, Pattern.CASE_INSENSITIVE).matcher(raw).find()
                || raw.startsWith("<" + name + ">") || raw.startsWith(name + ":")) return message;
        if (is("sound")) mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1.6f, 0.7f));
        var color = new Formatting[]{Formatting.YELLOW, Formatting.RED, Formatting.GREEN, Formatting.AQUA, Formatting.LIGHT_PURPLE}[get("color")];
        var out = Text.literal(raw).formatted(color);
        return Text.literal("» ").formatted(color).append(is("bold") ? out.formatted(Formatting.BOLD) : out);
    }
}
