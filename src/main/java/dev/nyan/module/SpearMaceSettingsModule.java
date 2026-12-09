package dev.nyan.module;

import dev.nyan.Config;
import dev.nyan.spearmace.SpearMaceBot;

/**
 * Configurações do Spear Mace Bot (aba Bots). Três páginas, como no CPvP Bot, mas totalmente separadas dele:
 * chaves próprias (sm_height.*, sm_time.*, sm_tactic.*) e interruptor próprio (Config.Profile.smBot).
 * O pipeline do bot roda no END_CLIENT_TICK a partir de NyanClient.
 */
public class SpearMaceSettingsModule extends Module {
    private SpearMaceSettingsModule(String id, String pt, String en) {
        super(id, pt, en, 0);
    }

    /** Altura, Spear Swap, aproximação, Sky Pearl e recuperação. */
    public static SpearMaceSettingsModule height() {
        var m = new SpearMaceSettingsModule("sm_height", "SM Altura/Swap", "SM Height/Swap");
        m.number("want_above", "Altura desejada (bl.)", "Wanted height (bl.)", 7, 3, 24, 1);
        m.number("min_above", "Mín. acima p/ atacar", "Min. above to hit", 2, 0, 10, 1);
        m.number("boost_below", "Impulsionar abaixo de", "Boost when below", 5, 1, 20, 1);
        m.number("max_chain", "Swaps seguidos (ar)", "Chained swaps (air)", 4, 1, 8, 1);
        m.number("approach_dist", "Aproximar a partir de", "Approach from", 9, 4, 40, 1);
        m.number("approach_back", "Recuo swap aprox. (x0.1)", "Approach offset (x0.1)", 13, 5, 25, 1);
        m.number("sky_min_gain", "Sky Pearl: ganho mín.", "Sky Pearl: min. gain", 6, 3, 30, 1);
        m.number("sky_horiz", "Sky Pearl: dist. do alvo", "Sky Pearl: target dist.", 14, 6, 40, 1);
        m.number("recover_fall", "Recuperar após queda", "Recover after fall", 9, 4, 40, 1);
        m.number("pearl_min_hp", "HP mín. p/ pearl", "Min. HP for pearl", 9, 6, 20, 1);
        return m;
    }

    /** Tempos em milissegundos (a ação mais rápida possível é um tick = 50 ms). */
    public static SpearMaceSettingsModule timing() {
        var m = new SpearMaceSettingsModule("sm_time", "SM Tempos (ms)", "SM Timing (ms)");
        m.number("swap_ms", "Trocar item (ms)", "Swap delay (ms)", 50, 0, 500, 10);
        m.number("spear_hold_ms", "Segurar Spear (ms)", "Spear hold (ms)", 100, 0, 500, 10);
        m.number("jump_wait_ms", "Wind após pulo (ms)", "Wind after jump (ms)", 120, 0, 500, 10);
        m.number("wind_gap_ms", "Intervalo Wind (ms)", "Wind interval (ms)", 520, 500, 2000, 20);
        m.number("mace_hold_ms", "Segurar Mace (ms)", "Mace hold (ms)", 250, 50, 1500, 50);
        m.number("attack_gap_ms", "Intervalo ataque (ms)", "Attack interval (ms)", 500, 100, 2000, 50);
        m.number("pearl_gap_ms", "Intervalo pearl (ms)", "Pearl interval (ms)", 1050, 1000, 4000, 50);
        m.number("sky_wind_delay_ms", "Sky: Wind após Pearl (ms)", "Sky: Wind after Pearl (ms)", 150, 0, 2000, 10);
        m.number("sky_gap_ms", "Intervalo Sky (ms)", "Sky interval (ms)", 6000, 1000, 30000, 500);
        m.number("step_timeout_ms", "Timeout da etapa (ms)", "Step timeout (ms)", 1200, 300, 4000, 100);
        m.number("shield_hold_ms", "Segurar escudo (ms)", "Shield hold (ms)", 600, 100, 3000, 100);
        m.number("retarget_ms", "Novo alvo após (ms)", "Retarget after (ms)", 800, 0, 5000, 100);
        return m;
    }

    /** Câmera (Tracking Aim), movimento e opções táticas. */
    public static SpearMaceSettingsModule tactics() {
        var m = new SpearMaceSettingsModule("sm_tactic", "SM Mira/Tática", "SM Aim/Tactics");
        m.number("cam_smooth_ms", "Suavização mira (ms)", "Aim smoothing (ms)", 40, 10, 400, 10);
        m.number("cam_speed", "Vel. máx. mira (°/s)", "Max aim speed (°/s)", 1080, 180, 2160, 60);
        m.number("lead_ticks", "Antecipação (ticks)", "Aim lead (ticks)", 2, 0, 6, 1);
        m.number("strafe_ms", "Troca de strafe (ms)", "Strafe switch (ms)", 450, 150, 2500, 50);
        m.number("max_target_dist", "Alcance do alvo (bl.)", "Target range (bl.)", 64, 16, 128, 8);
        m.number("boost_gap_x10", "Altura máx. swap ar (x0.1)", "Max air swap gap (x0.1)", 26, 15, 40, 1);
        m.choice("backstab", "Backstab (escudo)", "Backstab (shield)", 1, "Off", "On");
        m.choice("defense", "Defesa (escudo)", "Defense (shield)", 1, "Off", "On");
        m.choice("sky_pearl", "Sky Pearl", "Sky Pearl", 1, "Off", "On");
        m.choice("recovery", "Recuperação (pearl)", "Recovery (pearl)", 1, "Off", "On");
        return m;
    }

    /** Sobrevivência: totem, vida baixa (fuga + Golden Apple), fome e poções antes da luta. */
    public static SpearMaceSettingsModule survival() {
        var m = new SpearMaceSettingsModule("sm_survival", "SM Sobrev.", "SM Survival");
        m.choice("survival", "Sobrevivência", "Survival", 1, "Off", "On");
        m.number("low_hp", "Vida baixa (HP)", "Low HP", 10, 4, 18, 1);
        m.number("safe_hp", "Vida segura (HP)", "Safe HP", 14, 8, 20, 1);
        m.number("food_missing", "Comer faltando", "Eat when missing", 3, 1, 10, 1);
        m.number("safe_dist", "Dist. segura (bl.)", "Safe dist. (bl.)", 14, 6, 40, 1);
        m.number("abort_dist", "Cancelar se < (bl.)", "Cancel if closer (bl.)", 7, 3, 20, 1);
        m.number("retreat_s", "Tempo de fuga (s)", "Retreat time (s)", 5, 1, 15, 1);
        m.choice("potions", "Poções pré-luta", "Pre-fight potions", 1, "Off", "On");
        return m;
    }

    @Override public boolean enabled() { return Config.get().smBot; }

    /** Liga/desliga. Os dois bots disputam câmera e movimento, então ligar um desliga o outro. */
    @Override public void toggle() { SpearMaceBot.setEnabled(!Config.get().smBot); }

    /** Valor numérico (ou índice da opção) de qualquer configuração do Spear Mace Bot. */
    public static int i(String key) {
        for (var m : Modules.SM) for (var s : m.settings) if (s.key().equals(key)) return m.get(s);
        throw new IllegalArgumentException(key);
    }
}
