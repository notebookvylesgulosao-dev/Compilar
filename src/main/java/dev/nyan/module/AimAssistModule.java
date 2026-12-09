package dev.nyan.module;

import dev.nyan.bot.CpvpBot;
import dev.nyan.bot.Geo;
import dev.nyan.spearmace.SpearMaceBot;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.Util;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Assistência de mira. A escolha do alvo acontece no tick (FOV, distância e linha de visão); o giro é aplicado a
 * cada frame com suavização exponencial em ms, limite de velocidade em °/s e cedência ao mouse do jogador.
 * Não existe modo instantâneo: o giro é sempre suave (suavização mín. 40 ms, velocidade mín. 20°/s).
 */
public class AimAssistModule extends Module {
    private Entity target;
    private long lastFrame;
    private float appliedYaw, appliedPitch;
    private boolean haveApplied;

    public AimAssistModule() {
        super("aimassist", "Aim Assist", "Aim Assist", 1);
        keybind = true;
        choice("targets", "Alvos", "Targets", 0, "Players", "Players+Hostile", "All");
        number("fov", "FOV (°)", "FOV (°)", 60, 10, 180, 5);
        number("strength", "Intensidade", "Strength", 35, 1, 100, 1);
        number("distance", "Distância máx.", "Max distance", 4, 2, 8, 1);
        number("speed", "Vel. máx. (°/s)", "Max speed (°/s)", 90, 20, 360, 10);
        choice("click", "Só ao atacar", "Only while attacking", 1, "Off", "On");
        choice("vertical", "Mira vertical", "Vertical aim", 1, "Off", "On");
    }

    private boolean active(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        return enabled() && p != null && mc.world != null && mc.currentScreen == null && p.isAlive() && !p.isSpectator()
                && !CpvpBot.controlling() && !SpearMaceBot.controlling();
    }

    private static Vec3d aimPoint(Entity e) {
        Box b = e.getBoundingBox();
        Vec3d c = b.getCenter();
        return new Vec3d(c.x, b.minY + (b.maxY - b.minY) * 0.65, c.z);   // tronco alto
    }

    /** Escolhe o alvo mais próximo da mira dentro do FOV, da distância e com linha de visão livre. */
    @Override
    public void tick(MinecraftClient mc) {
        target = null;
        if (!active(mc)) return;
        if (get("click") == 1 && !mc.options.attackKey.isPressed()) return;
        ClientPlayerEntity p = mc.player;
        Vec3d eye = p.getEyePos(), look = p.getRotationVec(1.0f);
        double maxDist = get("distance"), half = get("fov") / 2.0, best = half;
        for (Entity e : mc.world.getEntities()) {
            if (!CombatTargets.valid(p, e, get("targets")) || Geo.distToBox(eye, e.getBoundingBox()) > maxDist) continue;
            Vec3d pt = aimPoint(e), dir = pt.subtract(eye);
            if (dir.lengthSquared() < 1.0E-6) continue;
            double ang = Math.toDegrees(Math.acos(MathHelper.clamp(look.dotProduct(dir.normalize()), -1.0, 1.0)));
            if (ang > best || Geo.blocked(mc.world, eye, pt, null, null)) continue;
            best = ang;
            target = e;
        }
    }

    /** Chamado a cada frame (WorldRenderEvents.START_MAIN). */
    public void frame(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (target == null || !target.isAlive() || !active(mc)) { lastFrame = 0; haveApplied = false; return; }
        long now = Util.getMeasuringTimeMs();
        long dt = lastFrame == 0 ? 16 : Math.min(100, Math.max(1, now - lastFrame));
        lastFrame = now;

        float yaw = p.getYaw(), pitch = p.getPitch();
        // quanto o jogador mexeu o mouse desde o nosso último ajuste: quanto mais, menos a assistência atua
        double user = haveApplied ? Math.hypot(MathHelper.wrapDegrees(yaw - appliedYaw), pitch - appliedPitch) * 1000.0 / dt : 0;
        double yield = MathHelper.clamp(1.0 - user / 300.0, 0.2, 1.0);

        Vec3d eye = p.getEyePos(), pt = aimPoint(target);
        float[] a = Geo.angles(eye, pt);
        float ey = MathHelper.wrapDegrees(a[0] - yaw);
        float ep = get("vertical") == 1 ? a[1] - pitch : 0;
        // mira já passando pela hitbox: só mantém o acompanhamento (puxão fraco)
        boolean onTarget = target.getBoundingBox().expand(0.05).raycast(eye, eye.add(p.getRotationVec(1.0f).multiply(get("distance") + 1))).isPresent();
        double weight = onTarget ? 0.35 : 1.0;

        double tau = Math.max(40, 480 - 4.4 * get("strength"));          // ms
        double k = (1 - Math.exp(-dt / tau)) * yield * weight;
        double maxStep = get("speed") * dt / 1000.0;
        float dyaw = (float) MathHelper.clamp(ey * k, -maxStep, maxStep);
        float dpitch = (float) MathHelper.clamp(ep * k, -maxStep, maxStep);

        // como o mouse vanilla: altera yaw/pitch e os valores "last" juntos
        p.setYaw(yaw + dyaw);
        p.setPitch(MathHelper.clamp(pitch + dpitch, -90f, 90f));
        p.lastYaw += dyaw;
        p.lastPitch = MathHelper.clamp(p.lastPitch + dpitch, -90f, 90f);
        appliedYaw = p.getYaw();
        appliedPitch = p.getPitch();
        haveApplied = true;
    }
}
