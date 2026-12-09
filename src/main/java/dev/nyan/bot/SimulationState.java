package dev.nyan.bot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Util;
import net.minecraft.util.math.Vec3d;

/**
 * Fonte única de informação do bot. É atualizada uma vez por END_CLIENT_TICK (CpvpBot.tick) e lida por todos
 * os módulos; cada módulo escreve aqui o resultado da sua análise.
 */
public final class SimulationState {
    // ---- tempo (ms) ----
    public long nowMs, tick;
    public int dtMs = 50;
    private long lastMs;

    // ---- mundo / eu ----
    public MinecraftClient mc;
    public ClientPlayerEntity self;
    public ClientWorld world;
    public Vec3d selfPos = Vec3d.ZERO, selfEye = Vec3d.ZERO, selfVel = Vec3d.ZERO;
    public double selfHealth, selfEffHealth;
    public boolean selfOnGround;
    public final Loadout loadout = new Loadout();

    // ---- alvo ----
    public PlayerEntity target;
    public Vec3d targetPos = Vec3d.ZERO, targetEye = Vec3d.ZERO, targetVel = Vec3d.ZERO;
    public double targetHealth, targetGroundGap;
    public boolean targetOnGround, targetAirborne;
    public long targetAirSinceMs = -1;
    private Vec3d prevTargetPos;
    private PlayerEntity prevTarget;

    // ---- resultados das análises ----
    public PositionAnalyzer.Metrics position = new PositionAnalyzer.Metrics();
    public AnchorAnalyzer.Result anchor = new AnchorAnalyzer.Result();
    public CrystalAnalyzer.Result crystal = new CrystalAnalyzer.Result();
    public PearlAnalyzer.Result pearl = new PearlAnalyzer.Result();
    public TotemManager.Status totem = new TotemManager.Status();

    // ---- saídas (consumidas por câmera e movimento) ----
    public final MoveIntent move = new MoveIntent();

    /** No máximo uma ação de interação por tick (como um cliente humano). */
    public boolean actionDone;

    /** Intenção de movimento: direção horizontal no MUNDO (tamanho 0..1). Convertida em teclas no tick do input. */
    public static final class MoveIntent {
        public Vec3d dir = Vec3d.ZERO;
        public boolean sprint;
    }

    /** Inicia o tick. false = sem jogador/mundo. */
    public boolean begin(MinecraftClient mc) {
        this.mc = mc; self = mc.player; world = mc.world;
        if (self == null || world == null || mc.interactionManager == null) return false;
        long n = Util.getMeasuringTimeMs();
        dtMs = lastMs == 0 ? 50 : (int) Math.max(1, Math.min(250, n - lastMs));
        lastMs = n; nowMs = n; tick++;
        selfPos = self.getEntityPos(); selfEye = self.getEyePos(); selfVel = self.getVelocity();
        selfHealth = self.getHealth(); selfEffHealth = selfHealth + self.getAbsorptionAmount();
        selfOnGround = self.isOnGround();
        loadout.scan(self);
        actionDone = false;
        return true;
    }

    /** Atualiza posição, velocidade estimada e estado aéreo do alvo (depois do TargetManager). */
    public void refreshTarget() {
        if (target == null) { prevTarget = null; prevTargetPos = null; targetAirSinceMs = -1; targetAirborne = false; return; }
        targetPos = target.getEntityPos(); targetEye = target.getEyePos();
        targetHealth = target.getHealth() + target.getAbsorptionAmount();
        if (target == prevTarget && prevTargetPos != null) {
            // blocos por tick, suavizado (jogadores remotos não expõem velocidade confiável)
            Vec3d v = targetPos.subtract(prevTargetPos).multiply(50.0 / Math.max(1, dtMs));
            targetVel = targetVel.multiply(0.5).add(v.multiply(0.5));
        } else targetVel = Vec3d.ZERO;
        prevTarget = target; prevTargetPos = targetPos;
        targetOnGround = target.isOnGround();
        var ground = Geo.groundBelow(world, targetPos.x, targetPos.y - 0.01, targetPos.z, 24);
        targetGroundGap = ground == null ? 99 : targetPos.y - (ground.getY() + 1);
        targetAirborne = !targetOnGround && !target.isTouchingWater() && !target.isClimbing() && !target.isGliding()
                && targetGroundGap > 0.6;
        if (targetAirborne) { if (targetAirSinceMs < 0) targetAirSinceMs = nowMs; } else targetAirSinceMs = -1;
    }

    public long airMs() { return targetAirSinceMs < 0 ? 0 : nowMs - targetAirSinceMs; }

    /** Centro do corpo do alvo com antecipação de velocidade (lead em ticks). */
    public Vec3d targetBody(double leadTicks) {
        if (target == null) return selfEye;
        return targetPos.add(0, target.getHeight() * 0.6, 0).add(targetVel.multiply(leadTicks));
    }
}
