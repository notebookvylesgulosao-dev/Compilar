package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import dev.nyan.mixin.ChatHudAccessor;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.text.Text;
import java.util.LinkedHashMap;
import java.util.Map;

/** Ordem única: destaque de menção, agrupamento e horário. */
public final class ChatPipeline {
    private record Entry(Text shown, int count, long time) {}
    /** Última linha de cada texto recente, para agrupar mesmo com outras mensagens no meio. */
    private static final Map<String, Entry> RECENT = new LinkedHashMap<>(32, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Entry> eldest) { return size() > 50; }
    };

    public static Text process(ChatHud hud, Text message) {
        String raw = message.getString();
        Text shown = Modules.MENTION.apply(message);
        long now = System.currentTimeMillis();
        int count = 1;
        if (Modules.BETTER_CHAT.enabled()) {
            Entry old = RECENT.get(raw);
            if (old != null && now - old.time() <= Modules.BETTER_CHAT.window()) {
                var access = (ChatHudAccessor) hud;
                var lines = access.nyan$messages();
                for (int i = 0; i < Math.min(lines.size(), Modules.BETTER_CHAT.depth()); i++)
                    if (lines.get(i).content() == old.shown()) {
                        lines.remove(i);
                        access.nyan$refresh();
                        count = old.count() + 1;
                        break;
                    }
            }
        } else RECENT.clear();
        shown = Modules.TIMESTAMPS.apply(shown);
        if (count > 1) shown = Text.empty().append(shown).append(Modules.BETTER_CHAT.counter(count));
        if (Modules.BETTER_CHAT.enabled()) RECENT.put(raw, new Entry(shown, count, now));
        return shown;
    }
}
