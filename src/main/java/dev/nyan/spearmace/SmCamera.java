package dev.nyan.spearmace;

import dev.nyan.bot.Geo;
import dev.nyan.module.SpearMaceSettingsModule;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Tracking Aim: a mira acompanha o alvo (com antecipação) o tempo todo, interpolada a cada frame.
 * Lançamentos (Wind Charge para baixo, Pearl) usam {@link #snap}: giro imediato no tick, para o servidor
 * receber a rotação certa no pacote de uso; nos frames seguintes a mira volta a seguir o alvo.
 */
public final class SmCamera {
    private Vec3d goal;
    private long lastFrameMs;

    public void tick(SmState s) {
        if (s.target == null) { goal = null; return; }
        if (SpearMaceBot.BRAIN.retreat) {
            // Fugindo: olha para longe do alvo, para correr de frente (sprint só funciona para a frente).
            double dx = s.pos.x - s.tPos.x, dz = s.pos.z - s.tPos.z, len = Math.hypot(dx, dz);
            Vec3d away = len < 1e-3 ? Vec3d.fromPolar(0, s.self.getYaw()) : new Vec3d(dx / len, 0, dz / len);
            goal = s.eye.add(away.multiply(10));
        } else goal = s.trackPoint(SpearMaceSettingsModule.i("lead_ticks"));
    }

    public void release() { goal = null; lastFrameMs = 0; }

    /** Gira na hora até olhar para 'point' (mantém o yaw quando o ponto está quase na vertical). */
    public void snap(ClientPlayerEntity p, Vec3d point) {
        float[] a = Geo.angles(p.getEyePos(), point);
        double h = Math.hypot(point.x - p.getEyePos().x, point.z - p.getEyePos().z);
        float dyaw = h < 0.05 ? 0 : MathHelper.wrapDegrees(a[0] - p.getYaw());
        float pitch = MathHelper.clamp(a[1], -90f, 90f);
        float dpitch = pitch - p.getPitch();
        p.setYaw(p.getYaw() + dyaw);
        p.setPitch(pitch);
        p.lastYaw += dyaw;
        p.lastPitch += dpitch;
    }

    /** Erro angular {yaw, pitch} até o ponto; sem giro de yaw quando o alvo está quase em cima/embaixo. */
    private float[] error(ClientPlayerEntity p, Vec3d g) {
        float[] a = Geo.angles(p.getEyePos(), g);
        double h = Math.hypot(g.x - p.getEyePos().x, g.z - p.getEyePos().z);
        return new float[]{h < 0.3 ? 0 : MathHelper.wrapDegrees(a[0] - p.getYaw()), a[1] - p.getPitch()};
    }

    public void frame(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || goal == null || !SpearMaceBot.controlling()) { lastFrameMs = 0; return; }
        long now = Util.getMeasuringTimeMs();
        long dt = lastFrameMs == 0 ? 16 : Math.min(100, Math.max(1, now - lastFrameMs));
        lastFrameMs = now;

        float[] e = error(p, goal);
        double smooth = Math.max(1, SpearMaceSettingsModule.i("cam_smooth_ms"));
        double k = 1 - Math.exp(-dt / smooth);
        double maxStep = SpearMaceSettingsModule.i("cam_speed") * dt / 1000.0;
        float dyaw = (float) MathHelper.clamp(e[0] * k, -maxStep, maxStep);
        float dpitch = (float) MathHelper.clamp(e[1] * k, -maxStep, maxStep);
        p.setYaw(p.getYaw() + dyaw);
        p.setPitch(MathHelper.clamp(p.getPitch() + dpitch, -90f, 90f));
        p.lastYaw += dyaw;
        p.lastPitch = MathHelper.clamp(p.lastPitch + dpitch, -90f, 90f);
    }
}
