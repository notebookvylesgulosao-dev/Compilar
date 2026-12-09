package dev.nyan.module;

import dev.nyan.Config;
import dev.nyan.bot.CpvpBot;
import dev.nyan.bot.SkillTier;
import dev.nyan.spearmace.SpearMaceBot;

/**
 * Configurações do CPvP Bot (aba Bots). Três páginas dividem as opções para caber na GUI; não fazem parte da
 * aba Combat nem da lista de módulos. O interruptor ON/OFF de todas é o da aba Bots (Config.Profile.bot) e o
 * pipeline do bot roda a partir do END_CLIENT_TICK em NyanClient. Os valores continuam salvos com as mesmas
 * chaves (cpvp_time.*, cpvp_cam.*, cpvp_tactic.*), então perfis antigos mantêm suas configurações.
 */
public class BotSettingsModule extends Module {
    private BotSettingsModule(String id, String pt, String en) {
        super(id, pt, en, 0);
    }

    /** Tempos em milissegundos. */
    public static BotSettingsModule timing() {
        var m = new BotSettingsModule("cpvp_time", "CPvP Tempos (ms)", "CPvP Timing (ms)");
        m.number("reaction_ms", "Reação (ms)", "Reaction (ms)", 120, 0, 1000, 10);
        m.number("place_ms", "Colocar bloco (ms)", "Place delay (ms)", 90, 0, 1000, 10);
        m.number("charge_ms", "Carregar anchor (ms)", "Charge delay (ms)", 100, 0, 1000, 10);
        m.number("detonate_ms", "Detonar (ms)", "Detonate delay (ms)", 110, 0, 1000, 10);
        m.number("swap_ms", "Trocar item (ms)", "Swap delay (ms)", 60, 0, 1000, 10);
        m.number("attack_ms", "Intervalo ataque (ms)", "Attack interval (ms)", 560, 100, 1500, 10);
        m.number("crystal_ms", "Crystal -> bater (ms)", "Crystal -> hit (ms)", 70, 0, 1000, 10);
        m.number("dtap_ms", "DTap 2o golpe (ms)", "DTap 2nd hit (ms)", 350, 0, 1500, 10);
        m.number("step_timeout_ms", "Timeout da etapa (ms)", "Step timeout (ms)", 1500, 200, 5000, 100);
        return m;
    }

    /** Câmera, movimento e totem. */
    public static BotSettingsModule motion() {
        var m = new BotSettingsModule("cpvp_cam", "CPvP Câmera/Mov.", "CPvP Camera/Move");
        m.number("cam_smooth_ms", "Suavização câmera (ms)", "Camera smoothing (ms)", 90, 10, 500, 10);
        m.number("cam_speed", "Vel. máx. câmera (°/s)", "Max camera speed (°/s)", 540, 90, 1440, 30);
        m.number("aim_tol", "Tolerância mira (°)", "Aim tolerance (°)", 6, 1, 30, 1);
        m.number("move_ramp_ms", "Rampa movimento (ms)", "Move ramp (ms)", 160, 0, 600, 10);
        m.number("strafe_ms", "Troca de strafe (ms)", "Strafe switch (ms)", 650, 100, 3000, 50);
        m.number("strafe_jitter", "Variação strafe (%)", "Strafe jitter (%)", 30, 0, 80, 5);
        m.number("target_lost_ms", "Alvo perdido (ms)", "Target lost (ms)", 3000, 500, 10000, 250);
        m.number("retarget_ms", "Novo alvo após (ms)", "Retarget after (ms)", 800, 0, 5000, 100);
        m.number("totem_refill_ms", "Repor totem (ms)", "Totem refill (ms)", 150, 0, 1000, 10);
        return m;
    }

    /** Estratégia. */
    public static BotSettingsModule tactics() {
        var m = new BotSettingsModule("cpvp_tactic", "CPvP Estratégia", "CPvP Tactics");
        m.choice("mode", "Modo", "Mode", 0, "Auto", "Anchor", "Safe Anchor", "DTap");
        m.number("max_self_dmg", "Dano máx. em mim (HP)", "Max self damage (HP)", 8, 1, 19, 1);
        m.number("min_target_dmg", "Dano mín. no alvo (HP)", "Min target damage (HP)", 6, 1, 20, 1);
        m.number("air_ms", "No ar p/ DTap (ms)", "Airborne for DTap (ms)", 150, 0, 1500, 50);
        m.number("pop_window_ms", "Janela pós-totem (ms)", "Post-pop window (ms)", 1500, 200, 6000, 100);
        m.number("assumed_totems", "Totens do alvo (est.)", "Target totems (est.)", 2, 0, 6, 1);
        m.number("range_x10", "Distância pref. (x0.1)", "Preferred range (x0.1)", 30, 20, 45, 1);
        m.number("max_target_dist", "Alcance do alvo (blocos)", "Target range (blocks)", 40, 8, 96, 4);
        m.choice("pearl_hold", "Pausar c/ pearl", "Hold on pearl", 1, "Off", "On");
        return m;
    }

    public int val(String key) { return get(key); }

    @Override public boolean enabled() { return Config.get().bot; }

    @Override public void toggle() {
        Config.get().bot = !Config.get().bot;
        if (Config.get().bot && Config.get().smBot) SpearMaceBot.setEnabled(false);   // um bot por vez
        CpvpBot.reset();
    }

    // ---- acesso estático (usado pelos módulos do bot) ----

    public static int i(String key) {
        for (var m : Modules.BOT) for (var s : m.settings) if (s.key().equals(key)) return m.get(s);
        throw new IllegalArgumentException(key);
    }

    /** Tempo configurado em ms, ajustado pelo Skill Tier (escala, variação natural e hesitação). */
    public static long ms(String key) { return SkillTier.current().delay(i(key), 1.0); }

    /** Igual a {@link #ms(String)}, com um multiplicador extra específico da ação (ex.: reposição de totem). */
    public static long ms(String key, double extra) { return SkillTier.current().delay(i(key), extra); }
}
