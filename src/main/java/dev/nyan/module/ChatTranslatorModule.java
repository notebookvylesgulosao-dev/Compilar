package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import com.google.gson.JsonParser;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Traduz mensagens recebidas pelo serviço público MyMemory. ATENÇÃO: o texto é enviado a esse serviço
 * externo. Limite anônimo diário baixo; uma requisição por vez.
 */
public class ChatTranslatorModule extends PlayerModule {
    private static final String[] LANGS = {"pt", "en", "es", "fr", "de"};
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private volatile boolean busy;
    private long last;

    public ChatTranslatorModule() {
        super("translator", "Chat Translator");
        choice("from", "De", "From", 1, "pt", "en", "es", "fr", "de", "auto");
        choice("to", "Para", "To", 0, LANGS);
        choice("source", "Mensagens", "Messages", 0, "Players", "All");
        number("cooldown", "Intervalo (s)", "Cooldown (s)", 3, 1, 15, 1);
    }

    public void receive(Text message, boolean player) {
        String text = message.getString();
        long now = System.currentTimeMillis();
        if (!enabled() || !player && get("source") == 0 || busy || now - last < get("cooldown") * 1000L) return;
        String me = MinecraftClient.getInstance().getSession().getUsername();
        if (text.startsWith("<" + me + ">")) return;
        // não envia o nome do jogador "<nick>"
        String body = text.replaceFirst("^<[^>]{1,32}> ", "");
        if (body.isBlank() || body.startsWith("/") || body.getBytes(StandardCharsets.UTF_8).length > 500) return;
        String from = get("from") == 5 ? "Autodetect" : LANGS[get("from")], to = LANGS[get("to")];
        if (from.equals(to)) return;
        busy = true;
        last = now;
        var uri = URI.create("https://api.mymemory.translated.net/get?q=" + URLEncoder.encode(body, StandardCharsets.UTF_8)
                + "&langpair=" + from + "%7C" + to);
        http.sendAsync(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(8)).build(), HttpResponse.BodyHandlers.ofString())
                .whenComplete((response, error) -> {
                    busy = false;
                    if (error != null || response.statusCode() != 200) return;
                    try {
                        var json = JsonParser.parseString(response.body()).getAsJsonObject();
                        if (json.get("responseStatus").getAsInt() != 200) return;
                        String result = json.getAsJsonObject("responseData").get("translatedText").getAsString();
                        if (result.equalsIgnoreCase(body)) return;
                        MinecraftClient mc = MinecraftClient.getInstance();
                        mc.execute(() -> mc.inGameHud.getChatHud().addMessage(
                                Text.literal("[" + to.toUpperCase() + "] " + result).formatted(Formatting.GRAY, Formatting.ITALIC)));
                    } catch (RuntimeException ignored) {
                        // resposta inesperada do serviço: ignora
                    }
                });
    }
}
