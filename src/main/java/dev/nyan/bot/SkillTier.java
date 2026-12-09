package dev.nyan.bot;

import dev.nyan.Config;
import java.util.Random;

/**
 * Skill Tiers do CPvP Bot: HT1 = melhor nível, HT5 = pior. Cada tier é um perfil completo que afeta tempos de
 * reação, escolha de estratégias (Anchor, Safe Anchor, DTap, Melee), mira, movimentação, totens, cristais e pearls.
 * Os valores de "CPvP Tempos/Câmera/Estratégia" (aba Bots) são a BASE; o tier multiplica/limita essa base.
 *
 * Nada aqui é perfeito de propósito: todo atraso tem variação triangular, uma "forma" que oscila devagar
 * (fases de mais e menos foco), hesitações ocasionais e a mira tem um desvio lento. HT1 só tem isso bem menor.
 */
public final class SkillTier {
    private static final Random RNG = new Random();
    private static final double PH1 = RNG.nextDouble() * Math.PI * 2, PH2 = RNG.nextDouble() * Math.PI * 2;

    public final int level;
    public final String pt, en, descPt, descEn;

    // ---- tempo (multiplicador de todos os atrasos em ms) ----
    public double time = 1, jitter = 0.18, hesitation = 0.06, hesitationMs = 140, mood = 0.08;
    // ---- mira ----
    public double aimNoise = 1.4;   // desvio lento da mira, em graus
    public double aimTol = 1, camSmooth = 1, camSpeed = 1, lead = 1;
    // ---- movimentação ----
    public double strafe = 1, strafeJitter = 1, ramp = 1;
    public double deadzone = 0.35;  // erro de distância tolerado antes de ajustar o espaçamento (blocos)
    public double height = 1;       // peso de buscar posição abaixo do alvo (0 = ignora)
    public double evade = 1;        // peso de desviar de cristais/pearls
    // ---- estratégias ----
    public boolean dtap = true, anchor = true, safeAnchor = true;
    public double safeBias = 0.5;   // Auto: usa Safe Anchor quando o dano em mim passa dessa fração do limite
    public double air = 1;          // multiplicador do tempo no ar exigido para o DTap
    public double dmgNoise = 0.15;  // erro na estimativa de dano ao decidir (a checagem final de segurança é exata)
    public double notice = 0.6;     // chance por varredura (60 ms) de notar um cristal novo
    // ---- melee ----
    public double cooldown = 0.92;  // cooldown mínimo da arma para bater
    public double reach = 0.2;      // margem tirada do alcance de ataque (maior = chega mais perto)
    // ---- totens / pearls ----
    public double totem = 1;        // multiplicador do atraso para repor o totem
    public double popWindow = 1;    // quanto da janela pós-totem o bot aproveita (0 = nem rastreia)
    public double pearlNotice = 0.7;
    public double pearlRadius = 7;
    public boolean pearlHold = true;

    private SkillTier(int level, String pt, String en, String descPt, String descEn) {
        this.level = level; this.pt = pt; this.en = en; this.descPt = descPt; this.descEn = descEn;
    }

    private SkillTier timing(double time, double jitter, double hesitation, double hesitationMs, double mood) {
        this.time = time; this.jitter = jitter; this.hesitation = hesitation; this.hesitationMs = hesitationMs; this.mood = mood;
        return this;
    }
    private SkillTier aim(double noise, double tol, double smooth, double speed, double lead) {
        aimNoise = noise; aimTol = tol; camSmooth = smooth; camSpeed = speed; this.lead = lead;
        return this;
    }
    private SkillTier move(double strafe, double strafeJitter, double ramp, double deadzone, double height, double evade) {
        this.strafe = strafe; this.strafeJitter = strafeJitter; this.ramp = ramp; this.deadzone = deadzone;
        this.height = height; this.evade = evade;
        return this;
    }
    private SkillTier strategy(boolean dtap, boolean anchor, boolean safe, double safeBias, double air, double dmgNoise, double notice) {
        this.dtap = dtap; this.anchor = anchor; this.safeAnchor = safe; this.safeBias = safeBias;
        this.air = air; this.dmgNoise = dmgNoise; this.notice = notice;
        return this;
    }
    private SkillTier melee(double cooldown, double reach) { this.cooldown = cooldown; this.reach = reach; return this; }
    private SkillTier support(double totem, double popWindow, double pearlNotice, double pearlRadius, boolean pearlHold) {
        this.totem = totem; this.popWindow = popWindow; this.pearlNotice = pearlNotice;
        this.pearlRadius = pearlRadius; this.pearlHold = pearlHold;
        return this;
    }

    /** Índice 0 = HT1 (melhor) ... índice 4 = HT5 (pior). */
    public static final SkillTier[] ALL = {
        new SkillTier(1, "Especialista", "Expert", "máxima precisão, velocidade e eficiência", "maximum precision, speed and efficiency")
            .timing(0.55, 0.12, 0.01, 80, 0.04)
            .aim(0.25, 0.70, 0.60, 1.30, 1.00)
            .move(0.70, 1.30, 0.60, 0.25, 1.00, 1.00)
            .strategy(true, true, true, 0.40, 0.70, 0.03, 1.00)
            .melee(0.96, 0.08)
            .support(0.80, 1.00, 1.00, 9, true),
        new SkillTier(2, "Avançado", "Advanced", "ótimas decisões e execução", "great decisions and execution")
            .timing(0.78, 0.15, 0.03, 100, 0.06)
            .aim(0.70, 0.85, 0.80, 1.10, 0.90)
            .move(0.85, 1.15, 0.80, 0.30, 0.90, 0.90)
            .strategy(true, true, true, 0.50, 0.90, 0.08, 0.90)
            .melee(0.94, 0.10)
            .support(0.90, 0.90, 0.90, 8, true),
        new SkillTier(3, "Intermediário", "Intermediate", "desempenho equilibrado", "balanced performance")
            .timing(1.00, 0.18, 0.06, 140, 0.08)
            .aim(1.40, 1.00, 1.00, 1.00, 0.75)
            .move(1.00, 1.00, 1.00, 0.35, 0.60, 0.70)
            .strategy(true, true, true, 0.60, 1.20, 0.15, 0.60)
            .melee(0.92, 0.20)
            .support(1.00, 0.70, 0.70, 7, true),
        new SkillTier(4, "Básico", "Basic", "estratégias simples e reações mais lentas", "simple strategies and slower reactions")
            .timing(1.35, 0.25, 0.12, 200, 0.12)
            .aim(2.40, 1.35, 1.40, 0.75, 0.50)
            .move(1.30, 0.70, 1.40, 0.50, 0.00, 0.40)
            .strategy(false, true, true, 0.80, 1.60, 0.25, 0.35)
            .melee(0.85, 0.35)
            .support(1.30, 0.40, 0.40, 5, true),
        new SkillTier(5, "Iniciante", "Beginner", "decisões limitadas e menor eficiência", "limited decisions and lower efficiency")
            .timing(1.80, 0.32, 0.20, 300, 0.16)
            .aim(3.80, 1.80, 1.90, 0.55, 0.25)
            .move(1.70, 0.40, 1.90, 0.70, 0.00, 0.15)
            .strategy(false, true, false, 1.00, 2.00, 0.35, 0.20)
            .melee(0.72, 0.50)
            .support(1.70, 0.00, 0.15, 3, false),
    };

    /** Tier do perfil ativo (HT1..HT5). */
    public static SkillTier current() {
        return ALL[Math.max(1, Math.min(5, Config.get().tier)) - 1];
    }

    private static double triangular() { return RNG.nextDouble() + RNG.nextDouble() - 1; }

    /**
     * Atraso em ms: base x tempo do tier x multiplicador extra x forma do momento x variação triangular,
     * com chance de hesitação. Atrasos de base 0 continuam 0.
     */
    public long delay(double baseMs, double extra) {
        if (baseMs <= 0) return 0;
        double t = System.nanoTime() / 1e9;
        double form = 1 + mood * (0.6 * Math.sin(t / 7.3 + PH1) + 0.4 * Math.sin(t / 2.9 + PH2));
        double v = baseMs * time * extra * form * (1 + jitter * triangular());
        if (RNG.nextDouble() < hesitation) v += hesitationMs * (0.5 + RNG.nextDouble());
        return Math.max(0, Math.round(v));
    }

    /** Desvio lento da mira em graus (eixo 0 = yaw, 1 = pitch); suave no tempo, sem tremor. */
    public double aimWander(int axis, long nowMs) {
        double t = nowMs / 1000.0, k = axis == 0 ? 1.0 : 1.7, a = axis == 0 ? 1.0 : 0.6;
        return a * aimNoise * (0.6 * Math.sin(t * 1.3 * k + PH1 * (axis + 1)) + 0.4 * Math.sin(t * 3.1 * k + PH2 * (axis + 1)));
    }

    /** Estimativa de dano como o bot "enxerga" ao decidir (com erro proporcional ao tier). */
    public double perceive(double dmg) { return dmg * (1 + dmgNoise * triangular()); }

    /** Sorteio de atenção: true com a probabilidade dada. */
    public static boolean roll(double chance) { return RNG.nextDouble() < chance; }
}
