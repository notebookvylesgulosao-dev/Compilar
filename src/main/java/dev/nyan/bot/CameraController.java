package dev.nyan.bot;

import dev.nyan.module.BotSettingsModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Câmera suave: as decisões (para onde olhar) são tomadas no END_CLIENT_TICK; o giro em si é interpolado a
 * cada frame de render, com tempo em ms (suavização exponencial + limite de velocidade em graus/s).
 */
public final class CameraController {
    public static final int PRIO_DEFAULT = 0, PRIO_THREAT = 5, PRIO_ACTION = 10;
    private Vec3d goal, pending;
    private int pendingPrio = -1;
    private long lastFrameMs;

    /** Início do tick: limpa os pedidos de mira. */
    public void beginTick() { pending = null; pendingPrio = -1; }

    /** Pede mira num ponto do mundo; vence o pedido de maior prioridade. */
    public void aim(Vec3d point, int priority) {
        if (priority >= pendingPrio) { pending = point; pendingPrio = priority; }
    }

    /** Fim do tick: fixa o alvo da câmera (padrão = corpo do alvo). */
    public void tick(SimulationState s) {
        if (pending == null && s.target != null) pending = s.targetBody(2 * SkillTier.current().lead);
        goal = pending;
    }

    public void release() { goal = null; lastFrameMs = 0; }

    public boolean hasGoal() { return goal != null; }

    /** Diferença angular atual até o ponto de mira {yaw, pitch}. */
    private float[] error(ClientPlayerEntity p, Vec3d g) {
        float[] a = Geo.angles(p.getEyePos(), g);
        return new float[]{MathHelper.wrapDegrees(a[0] - p.getYaw()), a[1] - p.getPitch()};
    }

    /** Erro usado para girar a câmera: inclui o desvio lento de mira do Skill Tier (HT1 quase nenhum, HT5 bem visível). */
    private float[] steerError(ClientPlayerEntity p, Vec3d g, long nowMs) {
        float[] e = error(p, g);
        SkillTier t = SkillTier.current();
        e[0] += (float) t.aimWander(0, nowMs);
        e[1] += (float) t.aimWander(1, nowMs);
        return e;
    }

    /** Já olhando (dentro da tolerância, em graus) para o ponto pedido neste tick (ou o último alvo fixado)? */
    public boolean aligned(SimulationState s, double tolerance) {
        Vec3d g = pending != null ? pending : goal;
        if (g == null) return false;
        float[] e = error(s.self, g);
        return Math.abs(e[0]) <= tolerance && Math.abs(e[1]) <= tolerance;
    }

    /** Chamado a cada frame (WorldRenderEvents.START). */
    public void frame(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || goal == null || !CpvpBot.controlling()) { lastFrameMs = 0; return; }
        long now = Util.getMeasuringTimeMs();
        long dt = lastFrameMs == 0 ? 16 : Math.min(100, Math.max(1, now - lastFrameMs));
        lastFrameMs = now;

        SkillTier t = SkillTier.current();
        float[] e = steerError(p, goal, now);
        double smooth = Math.max(1, BotSettingsModule.i("cam_smooth_ms") * t.camSmooth);
        double k = 1 - Math.exp(-dt / smooth);
        double maxStep = BotSettingsModule.i("cam_speed") * t.camSpeed * dt / 1000.0;
        float dyaw = (float) MathHelper.clamp(e[0] * k, -maxStep, maxStep);
        float dpitch = (float) MathHelper.clamp(e[1] * k, -maxStep, maxStep);

        // como o mouse vanilla: altera yaw/pitch e os valores "prev" juntos (sem tremor de interpolação)
        p.setYaw(p.getYaw() + dyaw);
        p.setPitch(MathHelper.clamp(p.getPitch() + dpitch, -90f, 90f));
        p.lastYaw += dyaw;
        p.lastPitch = MathHelper.clamp(p.lastPitch + dpitch, -90f, 90f);
    }
}
