package dev.nyan;

import dev.nyan.bot.SkillTier;
import dev.nyan.module.Module;
import dev.nyan.module.Modules;
import dev.nyan.spearmace.SpearMaceBot;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.InputUtil;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

/**
 * Nova GUI do Nyan Client (referência: mockup do Canva). Coordenadas lógicas de 512x262.
 * Barra lateral (Movement, Utility, Combat, Visual, Bots / Settings, Exit), busca, grade de cards 3x3 com toggle e seta.
 * A seta (ou o corpo do card) abre as configurações do módulo num painel colado ao lado do próprio card, sem outra tela.
 * Todos os módulos e configurações continuam vindo de {@link Modules}; nada de lógica de módulo mora aqui.
 */
public class NyanScreen extends Screen {
    private static final int W = 512, H = 262, PURPLE = 0xFFA855F7, DEEP = 0xFF6D28D9, WHITE = 0xFFF1EAFE, MUTED = 0xFF9D7BD0;
    private static final int CW = 120, CH = 46, GAP = 8, GX = 106, GY = 74, COLS = 3, PER_PAGE = 9, PW = 150;

    private static final String[] CATS = {"Movement", "Utility", "Combat", "Visual", "Bots"};
    private static final int SETTINGS = 5;
    /** Abas internas dos módulos (campo Module.tab) que compõem cada categoria da barra lateral. */
    private static final int[][] CAT_TABS = {{3}, {4, 8}, {1}, {2, 7}, {}};

    /** Descrições curtas dos cards: id do módulo -> {pt, en}. Módulos sem entrada mostram a contagem de configurações. */
    private static final Map<String, String[]> DESC = new HashMap<>();
    static {
        d("sprint", "Mantém o sprint ligado", "Keeps sprint toggled on");
        d("zoom", "Aproxima a visão com uma tecla", "Zooms your view with a key");
        d("antiafk", "Evita ser expulso por inatividade", "Avoids idle kicks");
        d("autotool", "Troca para a melhor ferramenta", "Swaps to the best tool");
        d("autoeat", "Come sozinho quando a fome baixa", "Eats automatically when hungry");
        d("autoreconnect", "Reconecta ao cair do servidor", "Reconnects after a disconnect");
        d("autodrop", "Larga itens indesejados", "Drops unwanted items");
        d("invcleaner", "Organiza e limpa o inventário", "Sorts and cleans the inventory");
        d("itempreview", "Mostra o conteúdo dos itens", "Previews item contents");
        d("containerpreview", "Mostra o conteúdo de containers", "Previews container contents");
        d("creamkeys", "Sons de teclado ao digitar", "Keyboard sounds while typing");
        d("betterchat", "Melhora a aparência do chat", "Improves the chat look");
        d("timestamps", "Horário nas mensagens do chat", "Adds timestamps to chat");
        d("mention", "Destaca menções ao seu nome", "Highlights mentions of your name");
        d("translator", "Traduz mensagens do chat", "Translates chat messages");
        d("notifications", "Avisos na tela do cliente", "On-screen client notices");
        d("clearwater", "Água mais transparente", "Clearer water");
        d("lowhealth", "Alerta de vida baixa", "Low health alert");
        d("totemwarning", "Avisa quando faltar totem", "Warns when you lack a totem");
        d("durabilityalert", "Avisa de itens quase quebrando", "Warns about nearly broken items");
        d("triggerbot", "Ataca ao mirar em um alvo", "Attacks when aiming at a target");
        d("aimassist", "Ajuda suave de mira", "Smooth aim assistance");
        d("hitbox", "Mostra as hitboxes das entidades", "Shows entity hitboxes");
        d("invtotem", "Repõe o totem pelo inventário", "Refills totems from the inventory");
        d("autoarmor", "Equipa a melhor armadura", "Equips the best armor");
        d("criticals", "Golpes críticos", "Critical hits");
        d("keepsprint", "Mantém o sprint após atacar", "Keeps sprint after attacking");
        d("wtap", "W-Tap automático", "Automatic W-Tap");
        d("stap", "S-Tap automático", "Automatic S-Tap");
        d("hitsounds", "Som ao acertar um golpe", "Sound on every hit");
        d("combo", "Contador de combo", "Combo counter");
        d("attackindicator", "Indicador de ataque", "Attack indicator");
        d("spearswap", "Pula, ataca com a Spear e troca de item", "Jumps, hits with the Spear and swaps");
        d("crosshair", "Mira personalizada", "Custom crosshair");
        d("armor", "HUD da armadura", "Armor HUD");
        d("fps", "Mostra os FPS", "Shows your FPS");
        d("ping", "Mostra o ping", "Shows your ping");
        d("indicators", "Indicador de sprint", "Sprint indicator");
        d("coords", "Mostra suas coordenadas", "Shows your coordinates");
        d("effects", "HUD dos efeitos de poção", "Potion effects HUD");
        d("durability", "HUD de durabilidade", "Durability HUD");
        d("itemcounter", "Conta itens do inventário", "Counts inventory items");
        d("clock", "Relógio na tela", "On-screen clock");
        d("totemcounter", "Conta totens", "Totem counter");
        d("armorstatus", "Status da armadura", "Armor status");
        d("potionstatus", "Status das poções", "Potion status");
        d("fullbright", "Brilho máximo", "Maximum brightness");
        d("timechanger", "Muda a hora do mundo", "Changes the world time");
        d("storageesp", "Destaca baús e containers", "Highlights chests and containers");
        d("nametags", "Nomes sobre os jogadores", "Name tags over players");
    }

    private static void d(String id, String pt, String en) { DESC.put(id, new String[]{pt, en}); }

    private record Hit(int x, int y, int w, int h, Runnable run) {}
    /** kind: 0 = módulo comum, 1 = CPvP Bot, 2 = Spear Mace Bot. */
    private record Card(String key, String pt, String en, String dpt, String den, boolean blatant, Module mod, int kind) {}

    private final List<Hit> hits = new ArrayList<>();
    private final Map<String, Float> knobs = new HashMap<>();
    private int tab = 2;                       // abre em Combat
    private int page, profPage;
    private String query = "";
    private boolean searchFocus, minimized, confirmReset;
    private String openKey;                    // card cujo painel de configurações está aberto
    private int popPage, popScroll;
    private int[] popRect = null;
    private KeyBinding binding;
    private float scale, left, top;
    private long opened, last;

    public NyanScreen() { super(Text.literal("Nyan Client")); }

    @Override
    protected void init() {
        if (opened == 0) opened = last = Util.getMeasuringTimeMs();
    }

    // ------------------------------------------------------------------ utilidades

    private static String tr(String pt, String en) { return Config.get().english ? en : pt; }

    private static int glass(int rgb) { return (Config.get().opacity * 255 / 100) << 24 | rgb; }

    private void hit(int x, int y, int w, int h, Runnable r) { hits.add(new Hit(x, y, w, h, r)); }

    private void note(String text) { Modules.NOTIFICATIONS.push(text); }

    private void button(DrawContext c, String label, int x, int y, int w, int h, boolean on, int mx, int my, Runnable r) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
        Draw.box(c, x, y, w, h, 5, on ? 0xE0502090 : glass(hover ? 0x453A55 : 0x35303F), on ? PURPLE : 0x60A090C0);
        fitText(c, label, x + Math.max(2, (w - Math.min(w - 4, textRenderer.getWidth(label))) / 2f), y + (h - 8) / 2f, w - 4, 1, WHITE);
        hit(x, y, w, h, r);
    }

    /** Texto que encolhe para caber em 'max' pixels lógicos (nunca passa de 'scale'). */
    private void fitText(DrawContext c, String text, float x, float y, float max, float scale, int color) {
        float w = textRenderer.getWidth(text) * scale;
        if (w > max) scale *= max / w;
        Draw.text(c, text, x, y, scale, color);
    }

    /** Quebra em até 'lines' linhas que cabem em 'max' pixels lógicos na escala dada; a última recebe reticências. */
    private List<String> wrap(String text, float max, float scale, int lines) {
        List<String> out = new ArrayList<>();
        String cur = "";
        String[] words = text.split(" ");
        for (int i = 0; i < words.length; i++) {
            String next = cur.isEmpty() ? words[i] : cur + " " + words[i];
            if (textRenderer.getWidth(next) * scale <= max) { cur = next; continue; }
            if (out.size() == lines - 1) {
                String rest = cur.isEmpty() ? words[i] : cur + " " + words[i];
                for (int k = i + 1; k < words.length; k++) rest += " " + words[k];
                while (rest.length() > 1 && textRenderer.getWidth(rest + "…") * scale > max) rest = rest.substring(0, rest.length() - 1);
                out.add(rest.length() < text.length() && !rest.equals(cur) ? rest + "…" : rest);
                return out;
            }
            if (!cur.isEmpty()) out.add(cur);
            cur = words[i];
        }
        if (!cur.isEmpty()) out.add(cur);
        return out;
    }

    // ------------------------------------------------------------------ cards

    private static Card cardOf(Module m) {
        String[] ds = DESC.get(m.id);
        int n = m.settings.size();
        String pt = ds != null ? ds[0] : n + (n == 1 ? " configuração" : " configurações");
        String en = ds != null ? ds[1] : n + (n == 1 ? " setting" : " settings");
        return new Card(m.id, m.pt, m.en, pt, en, m.blatant, m, 0);
    }

    private List<Card> cardsOf(int category) {
        List<Card> out = new ArrayList<>();
        if (category == 4) {
            out.add(new Card("bot.cpvp", "CPvP Bot", "CPvP Bot", "Bot de combate: cristais, anchors e melee",
                    "Combat bot: crystals, anchors and melee", false, Modules.BOT.get(0), 1));
            out.add(new Card("bot.sm", "Spear Mace Bot", "Spear Mace Bot", "Bot de Mace com Spear Swap e Wind Charge",
                    "Mace bot with Spear Swap and Wind Charge", false, Modules.SM.get(0), 2));
            return out;
        }
        for (Module m : Modules.ALL) for (int t : CAT_TABS[category]) if (m.tab == t) { out.add(cardOf(m)); break; }
        return out;
    }

    private List<Card> filtered(List<Card> all) {
        String q = query.trim().toLowerCase();
        if (q.isEmpty()) return all;
        List<Card> out = new ArrayList<>();
        for (Card c : all) if (c.pt.toLowerCase().contains(q) || c.en.toLowerCase().contains(q) || c.key.toLowerCase().contains(q)) out.add(c);
        return out;
    }

    private static List<Module> pagesOf(Card c) {
        return switch (c.kind) {
            case 1 -> new ArrayList<Module>(Modules.BOT);
            case 2 -> new ArrayList<Module>(Modules.SM);
            default -> List.of(c.mod);
        };
    }

    private void toggle(Card c) {
        Module m = c.mod;
        m.toggle();
        if (c.kind == 0) note(m.pt + (m.blatant ? " (BLATANT)" : "") + ": " + (m.enabled() ? "ON" : "OFF"));
        else note((c.kind == 1 ? "CPvP Bot: " : "Spear Mace Bot: ") + (m.enabled() ? "ON" : "OFF"));
    }

    private void selectTab(int t) {
        tab = t; page = 0; profPage = 0; query = ""; searchFocus = false; openKey = null; binding = null; confirmReset = false;
    }

    private void openCard(Card c) {
        if (c.key.equals(openKey)) { openKey = null; return; }
        openKey = c.key; popPage = 0; popScroll = 0; binding = null;
    }

    // ------------------------------------------------------------------ fundo e quadro principal

    @Override
    public void renderBackground(DrawContext c, int mx, int my, float delta) {
        // Blur leve só do cenário atrás da UI, aplicado ANTES da janela. Não chamar renderBackground() dentro de render():
        // o jogo já o chama e um segundo blur no mesmo frame derruba o jogo ("Can only blur once per frame").
        if (Config.get().blur && client != null && client.world != null) c.applyBlur();
        c.fill(0, 0, width, height, 0x1A100820);
    }

    @Override
    public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        hits.clear();
        popRect = null;
        long now = Util.getMeasuringTimeMs();
        float step = Math.min(1, (now - last) / 70f);
        last = now;
        float t = Math.min(1, (now - opened) / 180f), ease = 1 - (1 - t) * (1 - t);
        float size = new float[]{0.75f, 0.87f, 1f}[Math.floorMod(Config.get().size, 3)];
        scale = Math.min((width - 12f) / W, (height - 12f) / H) * size * (0.94f + 0.06f * ease);
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
        int mx = (int) ((mouseX - left) / scale), my = (int) ((mouseY - top) / scale);

        c.getMatrices().pushMatrix();
        c.getMatrices().translate(left, top);
        c.getMatrices().scale(scale, scale);

        titleBar(c, mx, my);
        if (!minimized) {
            sidebar(c, mx, my);
            if (tab == SETTINGS) settings(c, mx, my);
            else modules(c, mx, my, step);
        }
        c.getMatrices().popMatrix();
        Modules.NOTIFICATIONS.draw(c, client);
    }

    private void titleBar(DrawContext c, int mx, int my) {
        if (minimized) Draw.box(c, 0, 0, W, 36, 16, glass(0x0A0712), 0xD0A855F7);
        else Draw.box(c, 0, 0, W, H, 18, glass(0x0A0712), 0xD07C3AED);
        Draw.box(c, 10, 6, W - 20, 24, 7, glass(0x100B1A), 0x707C3AED);
        Draw.icon(c, 11, 17, 10, 16, PURPLE);
        Draw.text(c, "Nyan", 40, 11, 1.4f, PURPLE);
        Draw.text(c, "Client", 40 + textRenderer.getWidth("Nyan ") * 1.4f, 11, 1.4f, WHITE);
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        Draw.text(c, time, W / 2f - textRenderer.getWidth(time) * 1.3f / 2f, 11, 1.3f, PURPLE);
        button(c, "—", W - 46, 9, 28, 18, false, mx, my, () -> minimized = !minimized);
    }

    private void sidebar(DrawContext c, int mx, int my) {
        // divisória entre a barra lateral e o conteúdo
        c.fill(98, 34, 99, H - 8, 0x707C3AED);
        for (int i = 0; i < CATS.length; i++) navButton(c, CATS[i], 40 + i * 25, tab == i, mx, my, () -> {});
        for (int i = 0; i < CATS.length; i++) { int t = i; hit(12, 40 + i * 25, 82, 21, () -> selectTab(t)); }
        c.fill(10, 168, 98, 169, 0x707C3AED);
        navButton(c, "Settings", 174, tab == SETTINGS, mx, my, () -> {});
        hit(12, 174, 82, 21, () -> selectTab(SETTINGS));
        navButton(c, "Exit", 199, false, mx, my, () -> {});
        hit(12, 199, 82, 21, this::close);
        c.fill(10, 224, 98, 225, 0x707C3AED);
        avatar(c, 14, 229);
        String user = client != null && client.getSession() != null ? client.getSession().getUsername() : "Player";
        fitText(c, user, 42, 232, 54, 1.1f, PURPLE);
        c.fill(42, 243, 94, 244, 0x907C3AED);
        fitText(c, "Tysm for using", 44, 246, 50, 0.62f, PURPLE);
    }

    private void navButton(DrawContext c, String label, int y, boolean on, int mx, int my, Runnable unused) {
        boolean hover = mx >= 12 && mx < 94 && my >= y && my < y + 21;
        Draw.box(c, 12, y, 82, 21, 5, on ? 0xE0482878 : glass(hover ? 0x2A2038 : 0x160F22), on ? PURPLE : 0x80693AA6);
        Draw.text(c, label, 20, y + 6, 1.05f, on ? WHITE : 0xFFD9C8F5);
    }

    /** Rosto do skin do cliente (8x8 com a camada extra), desenhado em pixels para não depender de API de textura. */
    private static final int[] FACE = {
        0x121212, 0x121312, 0x111111, 0x121212, 0x0C0C0D, 0x131312, 0x121213, 0x0F0E0F,
        0x121313, 0x131213, 0x5D5C5C, 0x121212, 0x121212, 0x7A7B7A, 0x121212, 0x121313,
        0x010001, 0x000100, 0x010101, 0x010100, 0x010001, 0x010100, 0x010100, 0x010001,
        0x000100, 0x010000, 0x010000, 0x5C5D5C, 0x5C5D5C, 0x000000, 0x010001, 0x000000,
        0x5C5C5C, 0x5C5D5C, 0x5C5D5C, 0x5C5D5C, 0x5C5C5C, 0x5D5D5C, 0x5C5D5C, 0x5C5D5C,
        0x5C5D5C, 0x5C5C5C, 0x5C5D5D, 0x5D5D5C, 0x5C5D5C, 0x5C5D5D, 0x5C5D5C, 0x5C5D5D,
        0x111110, 0x5C5D5C, 0x5C5D5D, 0x5D5C5D, 0x5C5D5D, 0x5C5D5C, 0x5D5D5C, 0x101011,
        0x1B1A1B, 0x5C5D5D, 0x5C5D5D, 0x5C5D5D, 0x5C5C5C, 0x5C5D5C, 0x5C5D5C, 0x171717};

    private void avatar(DrawContext c, int x, int y) {
        Draw.round(c, x - 1, y - 1, 26, 26, 2, 0xFF7C3AED);
        for (int i = 0; i < 64; i++) c.fill(x + (i % 8) * 3, y + (i / 8) * 3, x + (i % 8) * 3 + 3, y + (i / 8) * 3 + 3, 0xFF000000 | FACE[i]);
    }

    // ------------------------------------------------------------------ aba de módulos (grade de cards)

    private void modules(DrawContext c, int mx, int my, float step) {
        Config.Profile p = Config.get();
        List<Card> all = cardsOf(tab), list = filtered(all);
        int enabled = 0;
        for (Card k : all) if (k.mod.enabled()) enabled++;

        // cabeçalho: "<Categoria> Modules", contagem e busca
        Draw.text(c, CATS[tab], GX, 40, 1.6f, PURPLE);
        Draw.text(c, tr(" Módulos", " Modules"), GX + textRenderer.getWidth(CATS[tab]) * 1.6f, 40, 1.6f, WHITE);
        String count = all.size() + tr(" módulos · ", " modules · ") + enabled + tr(" ativos", " enabled");
        Draw.text(c, count, GX, 57, 0.8f, MUTED);
        search(c, mx, my);

        int pages = Math.max(1, (list.size() + PER_PAGE - 1) / PER_PAGE);
        page = Math.max(0, Math.min(page, pages - 1));
        if (list.isEmpty()) Draw.text(c, tr("Nenhum módulo encontrado.", "No modules found."), GX + 4, GY + 6, 1, MUTED);

        Card open = null;
        int ox = 0, oy = 0, ocol = 0;
        for (int i = 0; i < PER_PAGE; i++) {
            int idx = page * PER_PAGE + i;
            if (idx >= list.size()) break;
            Card card = list.get(idx);
            int col = i % COLS, x = GX + col * (CW + GAP), y = GY + (i / COLS) * (CH + 6);
            card(c, card, x, y, mx, my, step);
            if (card.key.equals(openKey)) { open = card; ox = x; oy = y; ocol = col; }
        }
        if (pages > 1) {
            int y = GY + 3 * (CH + 6) + 2;
            final int pg = page;
            button(c, "‹", GX, y, 24, 16, false, mx, my, () -> { page = Math.max(0, pg - 1); openKey = null; });
            String label = tr("Página ", "Page ") + (page + 1) + "/" + pages;
            Draw.text(c, label, GX + (3 * CW + 2 * GAP) / 2f - textRenderer.getWidth(label) * 0.9f / 2f, y + 4, 0.9f, MUTED);
            button(c, "›", GX + 3 * CW + 2 * GAP - 24, y, 24, 16, false, mx, my, () -> { page = Math.min(pages - 1, pg + 1); openKey = null; });
        }
        if (open != null) popover(c, mx, my, open, ox, oy, ocol);
    }

    private void search(DrawContext c, int mx, int my) {
        int x = GX + 3 * CW + 2 * GAP - 150, y = 39, w = 150, h = 20;
        Draw.box(c, x, y, w, h, 6, glass(0x140E20), searchFocus ? PURPLE : 0x80693AA6);
        // lupa
        Draw.round(c, x + 7, y + 5, 9, 9, 4, PURPLE);
        Draw.round(c, x + 8, y + 6, 7, 7, 3, glass(0x140E20));
        c.fill(x + 15, y + 13, x + 17, y + 15, PURPLE);
        boolean blink = (Util.getMeasuringTimeMs() / 500) % 2 == 0;
        if (query.isEmpty() && !searchFocus) Draw.text(c, tr("Buscar módulos", "Search modules"), x + 22, y + 6, 0.95f, MUTED);
        else {
            String shown = query + (searchFocus && blink ? "_" : "");
            while (shown.length() > 1 && textRenderer.getWidth(shown) > w - 30) shown = shown.substring(1);
            Draw.text(c, shown, x + 22, y + 6, 0.95f, WHITE);
        }
        hit(x, y, w, h, () -> searchFocus = true);
    }

    private void card(DrawContext c, Card card, int x, int y, int mx, int my, float step) {
        Config.Profile p = Config.get();
        boolean on = card.mod.enabled(), hover = mx >= x && mx < x + CW && my >= y && my < y + CH, isOpen = card.key.equals(openKey);
        Draw.box(c, x, y, CW, CH, 7, glass(hover || isOpen ? 0x22182E : 0x181220), isOpen ? PURPLE : on ? 0xB0A855F7 : 0x80693AA6);
        fitText(c, p.english ? card.en : card.pt, x + 8, y + 7, CW - 60, 1.05f, WHITE);
        int ly = y + 21;
        for (String line : wrap(p.english ? card.den : card.dpt, CW - 16, 0.7f, 2)) { Draw.text(c, line, x + 8, ly, 0.7f, MUTED); ly += 9; }
        if (card.blatant) Draw.text(c, "BLATANT", x + CW - 8 - textRenderer.getWidth("BLATANT") * 0.6f, y + CH - 9, 0.6f, 0xFFEF4444);
        // toggle animado
        float target = on ? 1 : 0, k = knobs.getOrDefault(card.key, target);
        k += (target - k) * step;
        knobs.put(card.key, k);
        int tx = x + CW - 42, ty = y + 7;
        Draw.round(c, tx, ty, 26, 13, 6, on ? DEEP : 0xFF2A2433);
        Draw.round(c, tx + 1 + (int) (k * 13), ty + 1, 11, 11, 5, WHITE);
        Draw.text(c, "›", x + CW - 11, y + 6, 1.3f, PURPLE);
        // ordem: o último registrado ganha, então o corpo do card vem primeiro
        hit(x, y, CW, CH, () -> openCard(card));
        hit(tx - 2, ty - 2, 30, 17, () -> toggle(card));
        hit(x + CW - 15, y + 2, 14, 18, () -> openCard(card));
    }

    // ------------------------------------------------------------------ painel de configurações ao lado do card

    private void popover(DrawContext c, int mx, int my, Card card, int cx, int cy, int col) {
        Config.Profile p = Config.get();
        List<Module> pages = pagesOf(card);
        popPage = Math.max(0, Math.min(popPage, pages.size() - 1));
        Module pm = pages.get(popPage);
        int total = pm.settings.size(), vis = Math.min(total, 8);
        popScroll = Math.max(0, Math.min(popScroll, total - vis));
        boolean tabs = pages.size() > 1, tier = card.kind == 1, sm = card.kind == 2, scroll = total > vis;
        boolean keyRow = card.kind == 0 && card.mod.keybind && card.mod.key != null;
        boolean zoom = card.mod == Modules.ZOOM;
        int h = 8 + 14 + (card.blatant ? 11 : 0) + (tabs ? 30 : 0) + (tier ? 28 : 0) + vis * 17 + (scroll ? 16 : 0)
                + (keyRow ? 20 : 0) + (sm ? 28 : 0) + (zoom ? 12 : 0) + 8;
        int px = col == COLS - 1 ? cx - 4 - PW : cx + CW + 4;
        int py = Math.max(36, Math.min(cy, H - 8 - h));
        popRect = new int[]{px, py, PW, h};

        Draw.box(c, px, py, PW, h, 9, 0xF0100A1A, 0xE0A855F7);
        hit(px, py, PW, h, () -> {});            // engole cliques no fundo do painel
        int y = py + 8;
        fitText(c, p.english ? card.en : card.pt, px + 9, y, PW - 34, 1.05f, PURPLE);
        Draw.text(c, "✕", px + PW - 17, y, 1, MUTED);
        hit(px + PW - 21, py + 4, 16, 14, () -> openKey = null);
        y += 14;
        if (card.blatant) { Draw.text(c, "BLATANT", px + 9, y, 0.7f, 0xFFEF4444); y += 11; }

        if (tabs) {
            int n = pages.size(), bw = (PW - 18 - (n - 1) * 3) / n;
            for (int i = 0; i < n; i++) {
                int pg = i;
                button(c, String.valueOf(i + 1), px + 9 + i * (bw + 3), y + 1, bw, 14, popPage == i, mx, my, () -> { popPage = pg; popScroll = 0; });
            }
            fitText(c, p.english ? pm.en : pm.pt, px + 9, y + 19, PW - 18, 0.75f, MUTED);
            y += 30;
        }
        if (tier) {
            SkillTier cur = SkillTier.current();
            fitText(c, "Skill Tier", px + 9, y + 4, 62, 0.8f, WHITE);
            button(c, "<", px + 74, y, 13, 15, false, mx, my, () -> p.tier = Math.max(1, p.tier - 1));
            String tv = "HT" + cur.level;
            Draw.text(c, tv, px + 108 - textRenderer.getWidth(tv) / 2f, y + 4, 1, MUTED);
            button(c, ">", px + 130, y, 13, 15, false, mx, my, () -> p.tier = Math.min(5, p.tier + 1));
            fitText(c, tr(cur.pt, cur.en) + " — " + tr(cur.descPt, cur.descEn), px + 9, y + 18, PW - 18, 0.62f, MUTED);
            y += 28;
        }
        for (int i = popScroll; i < popScroll + vis; i++) {
            var s = pm.settings.get(i);
            fitText(c, p.english ? s.en() : s.pt(), px + 9, y + 4, 62, 0.8f, WHITE);
            button(c, "<", px + 74, y, 13, 15, false, mx, my, () -> { pm.change(s, -1); note(tr("Configuração alterada", "Setting changed")); });
            String value = pm.display(s);
            float fit = Math.min(1f, 36f / Math.max(1, textRenderer.getWidth(value)));
            Draw.text(c, value, px + 108 - textRenderer.getWidth(value) * fit / 2f, y + 4, fit, MUTED);
            button(c, ">", px + 130, y, 13, 15, false, mx, my, () -> { pm.change(s, 1); note(tr("Configuração alterada", "Setting changed")); });
            y += 17;
        }
        if (scroll) {
            final int max = total - vis;
            button(c, "▲", px + 9, y + 1, 22, 14, false, mx, my, () -> popScroll = Math.max(0, popScroll - 1));
            button(c, "▼", px + 35, y + 1, 22, 14, false, mx, my, () -> popScroll = Math.min(max, popScroll + 1));
            Draw.text(c, (popScroll + 1) + "-" + (popScroll + vis) + " / " + total, px + 64, y + 5, 0.8f, MUTED);
            y += 16;
        }
        if (keyRow) {
            Module m = card.mod;
            String text = binding == m.key ? tr("Pressione uma tecla (Esc = limpar)", "Press a key (Esc = clear)")
                    : (m == Modules.SPEAR_SWAP ? tr("Tecla de ativação: ", "Trigger key: ") : tr("Tecla: ", "Key: ")) + m.key.getBoundKeyLocalizedText().getString();
            button(c, text, px + 9, y + 2, PW - 18, 16, binding == m.key, mx, my, () -> binding = m.key);
            y += 20;
        }
        if (sm) {
            fitText(c, tr("Estado: ", "State: ") + SpearMaceBot.BRAIN.status(p.english), px + 9, y + 3, PW - 18, 0.75f, PURPLE);
            fitText(c, tr("Hotbar: Mace, Wind Charge, Spear, Pearl. Totem na mão secundária.",
                    "Hotbar: Mace, Wind Charge, Spear, Pearl. Totem in offhand."), px + 9, y + 15, PW - 18, 0.6f, MUTED);
            y += 28;
        }
        if (zoom) Draw.text(c, tr("4x fixo. Tecla em Settings.", "Fixed 4x. Key in Settings."), px + 9, y + 2, 0.75f, MUTED);
    }

    // ------------------------------------------------------------------ Settings (configurações gerais)

    private void settings(DrawContext c, int mx, int my) {
        Config.Profile p = Config.get();
        Draw.text(c, "Settings", GX, 40, 1.6f, PURPLE);
        Draw.text(c, tr("Configurações gerais do Nyan Client", "General Nyan Client settings"), GX, 57, 0.8f, MUTED);

        // ---- Interface / teclas ----
        int lx = GX, ly = 70, lw = 186, lh = 184;
        Draw.box(c, lx, ly, lw, lh, 9, glass(0x181220), 0x80693AA6);
        Draw.text(c, tr("Interface", "Interface"), lx + 9, ly + 7, 1, PURPLE);
        int y = ly + 22;
        Draw.text(c, tr("Tamanho", "Size"), lx + 9, y, 0.9f, WHITE);
        String[] sizes = {tr("Pequeno", "Small"), tr("Médio", "Medium"), tr("Grande", "Large")};
        for (int i = 0; i < 3; i++) { int s = i; button(c, sizes[i], lx + 9 + i * 56, y + 11, 54, 17, p.size == i, mx, my, () -> p.size = s); }
        y += 34;
        Draw.text(c, tr("Opacidade / Blur", "Opacity / Blur"), lx + 9, y, 0.9f, WHITE);
        button(c, "-", lx + 9, y + 11, 22, 17, false, mx, my, () -> p.opacity = Math.max(30, p.opacity - 5));
        Draw.text(c, p.opacity + "%", lx + 49 - textRenderer.getWidth(p.opacity + "%") / 2f, y + 16, 1, WHITE);
        button(c, "+", lx + 68, y + 11, 22, 17, false, mx, my, () -> p.opacity = Math.min(100, p.opacity + 5));
        button(c, "Blur: " + (p.blur ? "ON" : "OFF"), lx + 98, y + 11, 78, 17, p.blur, mx, my, () -> p.blur = !p.blur);
        y += 34;
        Draw.text(c, tr("Sons", "Sounds"), lx + 9, y, 0.9f, WHITE);
        button(c, p.sounds ? tr("Ligados", "On") : tr("Desligados", "Off"), lx + 9, y + 11, 167, 17, p.sounds, mx, my, () -> p.sounds = !p.sounds);
        y += 34;
        Draw.text(c, tr("Idioma", "Language"), lx + 9, y, 0.9f, WHITE);
        button(c, p.english ? "English" : "Português", lx + 9, y + 11, 167, 17, false, mx, my, () -> p.english = !p.english);
        y += 34;
        Draw.text(c, tr("Teclas", "Keys"), lx + 9, y, 0.9f, WHITE);
        KeyBinding[] keys = {NyanClient.openKey, NyanClient.editorKey, NyanClient.zoomKey};
        String[] names = {"GUI", "HUD", "Zoom"};
        for (int i = 0; i < 3; i++) {
            KeyBinding k = keys[i];
            String text = binding == k ? "..." : names[i] + ": " + k.getBoundKeyLocalizedText().getString();
            button(c, text, lx + 9 + i * 56, y + 11, 54, 17, binding == k, mx, my, () -> binding = k);
        }

        // ---- Perfis / editor de HUD / restaurar ----
        int rx = GX + lw + 8, rw = GX + 3 * CW + 2 * GAP - rx;
        Draw.box(c, rx, ly, rw, lh, 9, glass(0x181220), 0x80693AA6);
        Draw.text(c, tr("Perfis", "Profiles"), rx + 9, ly + 7, 1, PURPLE);
        List<String> names2 = new ArrayList<>(Config.data.profiles.keySet());
        int per = 5, ppages = Math.max(1, (names2.size() + per - 1) / per);
        profPage = Math.max(0, Math.min(profPage, ppages - 1));
        int py = ly + 22;
        for (int i = profPage * per; i < Math.min(names2.size(), profPage * per + per); i++) {
            String name = names2.get(i);
            button(c, name, rx + 9, py, rw - 18, 17, name.equals(Config.data.active), mx, my, () -> Config.data.active = name);
            py += 20;
        }
        if (ppages > 1) {
            final int pg = profPage;
            int by = ly + 22 + per * 20;
            button(c, "‹", rx + 9, by, 22, 14, false, mx, my, () -> profPage = Math.max(0, pg - 1));
            Draw.text(c, (profPage + 1) + "/" + ppages, rx + rw / 2f - 8, by + 3, 0.9f, MUTED);
            button(c, "›", rx + rw - 31, by, 22, 14, false, mx, my, () -> profPage = Math.min(ppages - 1, pg + 1));
        }
        int hw = (rw - 26) / 2, by = ly + lh - 70;
        button(c, tr("Novo perfil", "New profile"), rx + 9, by, hw, 17, false, mx, my, Config::addProfile);
        button(c, tr("Excluir atual", "Delete current"), rx + 17 + hw, by, hw, 17, false, mx, my, Config::removeActive);
        button(c, "HUD Editor", rx + 9, by + 22, rw - 18, 17, false, mx, my, () -> client.setScreen(new HudEditorScreen(this)));
        button(c, confirmReset ? tr("Confirmar?", "Confirm?") : tr("Restaurar padrões", "Reset to defaults"), rx + 9, by + 44, rw - 18, 17,
                confirmReset, mx, my, () -> {
            if (confirmReset) {
                Config.reset();
                for (KeyBinding k : keys) bind(k, k.getDefaultKey());
                for (Module m : Modules.ALL) if (m.key != null) bind(m.key, m.key.getDefaultKey());
            }
            confirmReset = !confirmReset;
        });
    }

    private void bind(KeyBinding k, InputUtil.Key key) {
        k.setBoundKey(key);
        KeyBinding.updateKeysByCode();
        client.options.write();
    }

    // ------------------------------------------------------------------ entrada

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (click.button() != 0) return false;
        double mx = (Mouses.x(client) - left) / scale, my = (Mouses.y(client) - top) / scale;
        searchFocus = false;
        // o último registrado é o que está por cima
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (mx >= h.x && mx < h.x + h.w && my >= h.y && my < h.y + h.h) {
                h.run.run();
                Config.save();
                if (Config.get().sounds)
                    client.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK.value(), 1.4f, 0.25f));
                return true;
            }
        }
        // clique em área vazia fora do painel: fecha o painel de configurações
        if (openKey != null) { openKey = null; return true; }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        double mx = (mouseX - left) / scale, my = (mouseY - top) / scale;
        int dir = verticalAmount > 0 ? -1 : 1;
        if (popRect != null && mx >= popRect[0] && mx < popRect[0] + popRect[2] && my >= popRect[1] && my < popRect[1] + popRect[3]) {
            popScroll = Math.max(0, popScroll + dir);
            return true;
        }
        if (tab == SETTINGS) { profPage = Math.max(0, profPage + dir); return true; }
        page = Math.max(0, page + dir);
        openKey = null;
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        if (binding != null) {
            boolean moduleKey = Modules.ALL.stream().anyMatch(m -> m.key == binding);
            if (!input.isEscape()) { bind(binding, InputUtil.fromKeyCode(input)); note(tr("Tecla alterada", "Key changed")); }
            else if (moduleKey) { bind(binding, InputUtil.UNKNOWN_KEY); note(tr("Tecla removida", "Key cleared")); }
            binding = null;
            return true;
        }
        if (searchFocus) {
            int key = input.key();
            if (input.isEscape()) { searchFocus = false; return true; }
            if (key == GLFW.GLFW_KEY_BACKSPACE) { if (!query.isEmpty()) query = query.substring(0, query.length() - 1); page = 0; return true; }
            if (key == GLFW.GLFW_KEY_SPACE) { query += " "; page = 0; return true; }
            if ((key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z) || (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9)) {
                if (query.length() < 24) query += Character.toLowerCase((char) key);
                page = 0;
                return true;
            }
            if (key == GLFW.GLFW_KEY_MINUS) { query += "-"; page = 0; return true; }
        }
        if (NyanClient.openKey.matchesKey(input)) { close(); return true; }
        return super.keyPressed(input);
    }

    @Override
    public void removed() { Config.save(); }

    @Override
    public boolean shouldPause() { return false; }
}
