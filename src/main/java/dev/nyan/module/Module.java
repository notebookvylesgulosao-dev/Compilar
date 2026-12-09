package dev.nyan.module;

import dev.nyan.Config;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;

/** Base de todos os módulos. Valores ficam no perfil ativo como inteiros. */
public abstract class Module {
    /** options vazio = número entre min e max; senão, índice da opção. */
    public record Setting(String key, String pt, String en, int def, int min, int max, int step, String... options) {}

    public final String id, pt, en;
    public final int tab;
    public final List<Setting> settings = new ArrayList<>();
    /** Marcado na GUI como BLATANT (comportamento obviamente automatizado). */
    public boolean blatant;
    /** Módulo com tecla própria (sistema de keybinds do cliente); a tecla é criada em NyanClient e começa sem atalho. */
    public boolean keybind;
    public KeyBinding key;

    protected Module(String id, String pt, String en, int tab) { this.id = id; this.pt = pt; this.en = en; this.tab = tab; }

    protected void number(String key, String pt, String en, int def, int min, int max, int step) {
        settings.add(new Setting(key, pt, en, def, min, max, step));
    }
    protected void choice(String key, String pt, String en, int def, String... options) {
        settings.add(new Setting(key, pt, en, def, 0, options.length - 1, 1, options));
    }
    public int get(Setting s) { return Math.max(s.min(), Math.min(s.max(), Config.get().values.getOrDefault(id + "." + s.key(), s.def()))); }
    protected int get(String key) {
        for (Setting s : settings) if (s.key().equals(key)) return get(s);
        throw new IllegalArgumentException(key);
    }
    public void change(Setting s, int direction) {
        int v = get(s) + direction * s.step();
        if (s.options().length > 0) v = Math.floorMod(v, s.options().length);
        Config.get().values.put(id + "." + s.key(), Math.max(s.min(), Math.min(s.max(), v)));
    }
    public boolean enabled() { return Config.get().values.getOrDefault(id + ".on", 0) == 1; }
    public void toggle() { Config.get().values.put(id + ".on", enabled() ? 0 : 1); }
    public void tick(MinecraftClient mc) {}
    /** Chamado todo tick, mesmo desligado (para desfazer efeitos). */
    public void always(MinecraftClient mc) {}
    /** Texto do valor de uma configuração na GUI. */
    public String display(Setting s) { return s.options().length > 0 ? s.options()[get(s)] : String.valueOf(get(s)); }
}
