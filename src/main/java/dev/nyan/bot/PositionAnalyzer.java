package dev.nyan.bot;

import dev.nyan.module.BotSettingsModule;
import java.util.Random;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Analisa distância, altura e posição relativa ao alvo (analyze) e planeja o movimento (plan):
 * prefere ficar ABAIXO do alvo e faz strafe lateral; obstáculos, degraus e bordas são resolvidos pelo Navigator.
 */
public final class PositionAnalyzer {
    public static final class Metrics {
        public double hDist, dist, dy;        // dy = alvo.y - eu.y (positivo = estou abaixo)
        public boolean below, above, airborne;
        public Vec3d radial = Vec3d.ZERO;     // unitário horizontal eu -> alvo
    }

    private final Random rng = new Random();
    private int strafeSign = 1;
    private long nextFlip, nextLowerScan, stuckSince, dodgeUntil, nextDodgeAt;
    private boolean swingSeen;
    private Vec3d lowerPoint, lastPos = Vec3d.ZERO;

    public void reset() { lowerPoint = null; nextFlip = 0; stuckSince = 0; dodgeUntil = nextDodgeAt = 0; swingSeen = false; }

    public void analyze(SimulationState s) {
        Metrics m = new Metrics();
        if (s.target != null) {
            Vec3d t = s.targetPos.subtract(s.selfPos);
            m.hDist = Math.sqrt(t.x * t.x + t.z * t.z);
            m.dist = t.length();
            m.dy = t.y;
            m.below = m.dy >= 0.5;
            m.above = m.dy <= -0.5;
            m.airborne = s.targetAirborne;
            m.radial = m.hDist > 1e-4 ? new Vec3d(t.x / m.hDist, 0, t.z / m.hDist) : Vec3d.ZERO;
        }
        s.position = m;
    }

    /** Define s.move (direção no mundo + sprint) para a distância preferida 'range'. */
    public void plan(SimulationState s, double range) {
        Vec3d out = Vec3d.ZERO;
        boolean sprint = false;
        if (s.target != null) {
            SkillTier t = SkillTier.current();
            Metrics m = s.position;
            // alternância de strafe com tempo em ms (+ variação) e também ao ficar preso
            if (s.nowMs >= nextFlip) {
                if (nextFlip != 0) strafeSign = -strafeSign;
                double base = BotSettingsModule.i("strafe_ms") * t.strafe;
                double j = Math.min(0.9, BotSettingsModule.i("strafe_jitter") / 100.0 * t.strafeJitter);
                nextFlip = s.nowMs + Math.round(base * (1 + (rng.nextDouble() * 2 - 1) * j));
            }
            if (s.selfPos.squaredDistanceTo(lastPos) < 0.0004) {
                if (stuckSince == 0) stuckSince = s.nowMs;
                if (s.nowMs - stuckSince > Math.round(350 * t.time)) { strafeSign = -strafeSign; stuckSince = 0; nextFlip = s.nowMs + 400; }
            } else stuckSince = 0;
            lastPos = s.selfPos;

            // esquiva: o alvo acabou de balançar a arma perto de mim -> inverte o strafe e dá um passo para trás
            // (não interfere nas sequências de Anchor/DTap, que precisam de posição estável)
            boolean swing = s.target.handSwinging && s.target.handSwingTicks <= 1;
            if (swing && !swingSeen && m.hDist <= 4.2 && s.nowMs >= nextDodgeAt) {
                var cm = CpvpBot.COMBAT.mode;
                boolean sequence = cm == CombatState.Mode.ANCHOR || cm == CombatState.Mode.SAFE_ANCHOR || cm == CombatState.Mode.DTAP;
                if (!sequence && SkillTier.roll(Math.min(0.95, 0.8 * t.evade))) {
                    strafeSign = -strafeSign;
                    nextFlip = s.nowMs + 400;
                    dodgeUntil = s.nowMs + Math.round(260 * t.time);
                }
                nextDodgeAt = s.nowMs + Math.round(700 * t.time);
            }
            swingSeen = swing;

            Vec3d radial = m.radial;
            Vec3d tangent = new Vec3d(-radial.z, 0, radial.x).multiply(strafeSign);
            double err = m.hDist - range;
            double radialK = Math.abs(err) < t.deadzone ? 0 : MathHelper.clamp(err, -1, 1);
            double strafeK = m.hDist > range + 4 ? 0.3 : 1.0;
            Vec3d desired = radial.multiply(radialK).add(tangent.multiply(strafeK));
            if (s.nowMs < dodgeUntil) desired = desired.add(radial.multiply(-0.9));

            // prioridade: ficar abaixo do alvo
            Vec3d low = t.height > 0 ? lowerStand(s, range) : null;
            if (low != null) {
                Vec3d to = new Vec3d(low.x - s.selfPos.x, 0, low.z - s.selfPos.z);
                if (to.length() > 0.6)
                    desired = desired.multiply(1 - 0.6 * t.height).add(to.normalize().multiply(0.9 * t.height));
            }

            // afastar de cristal perigoso e do ponto de pouso da pearl
            var threat = s.crystal.threat;
            if (threat != null) desired = desired.add(awayFrom(s.selfPos, threat.getEntityPos(), 1.2 * t.evade));
            if (s.pearl.threat != null) desired = desired.add(awayFrom(s.selfPos, s.pearl.threat.landing(), 0.8 * t.evade));

            if (desired.length() > 1) desired = desired.normalize();
            out = steer(s, desired);
            sprint = radialK > 0.4 && out.dotProduct(radial) > 0.3;
        }
        s.move.dir = out;
        s.move.sprint = sprint;
    }

    private static Vec3d awayFrom(Vec3d me, Vec3d from, double weight) {
        Vec3d d = new Vec3d(me.x - from.x, 0, me.z - from.z);
        double l = d.length();
        if (l > 6 || l < 1e-4) return Vec3d.ZERO;
        return d.multiply(weight / l * (1 - l / 6));
    }

    /** Ponto de apoio mais baixo que o meu perto do alvo (sem precisar pular), ou null. Cache de 400 ms. */
    private Vec3d lowerStand(SimulationState s, double range) {
        if (s.nowMs >= nextLowerScan) {
            nextLowerScan = s.nowMs + 400;
            lowerPoint = null;
            World w = s.world;
            double bestY = Math.min(s.selfPos.y - 0.6, s.targetPos.y - 0.4), bestD = 1e9;
            for (int i = 0; i < 12; i++) {
                double a = i * Math.PI / 6;
                double x = s.targetPos.x + Math.cos(a) * range, z = s.targetPos.z + Math.sin(a) * range;
                for (int dy = 2; dy >= -3; dy--) {
                    BlockPos feet = BlockPos.ofFloored(x, s.targetPos.y + dy, z);
                    if (!Geo.standable(w, feet)) continue;
                    double y = feet.getY();
                    double d = s.selfPos.squaredDistanceTo(x, y, z);
                    if (y <= bestY && d < 64 && (y < bestY - 0.01 || d < bestD) && s.selfPos.y - y <= 3) {
                        bestY = y; bestD = d; lowerPoint = new Vec3d(x, y, z);
                    }
                    break;
                }
            }
        }
        return lowerPoint;
    }

    /** Só limita o módulo: desvio de obstáculos, degraus e bordas ficam com {@link dev.nyan.nav.Navigator}. */
    private Vec3d steer(SimulationState s, Vec3d desired) {
        return desired.length() < 0.05 ? Vec3d.ZERO : desired;
    }
}
