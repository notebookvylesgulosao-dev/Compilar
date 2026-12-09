package dev.nyan.spearmace;

import dev.nyan.bot.Geo;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Util;
import net.minecraft.util.math.Vec3d;

/** Dados do tick do Spear Mace Bot: eu, o alvo, alturas e saídas de movimento. Atualizado uma vez por END_CLIENT_TICK. */
public final class SmState {
    public long nowMs, tick;
    public int dtMs = 50;
    private long lastMs;

    public MinecraftClient mc;
    public ClientPlayerEntity self;
    public ClientWorld world;
    public Vec3d pos = Vec3d.ZERO, eye = Vec3d.ZERO, vel = Vec3d.ZERO;
    public double fall, groundGap = 99, hp;
    public boolean onGround, falling;
    public final SmLoadout loadout = new SmLoadout();

    public PlayerEntity target;
    public Vec3d tPos = Vec3d.ZERO, tVel = Vec3d.ZERO;
    public double above, horiz, dist3, frontDot;
    public boolean tBlocking, tShield, behind;
    private Vec3d prevT;
    private PlayerEntity prevTarget;

    /** No máximo uma interação (item/ataque) por tick. */
    public boolean actionDone;
    public final Move move = new Move();

    public static final class Move {
        public Vec3d dir = Vec3d.ZERO;
        public boolean jump, sprint = true;
        void reset() { dir = Vec3d.ZERO; jump = false; sprint = true; }
    }

    public boolean begin(MinecraftClient mc) {
        this.mc = mc; self = mc.player; world = mc.world;
        if (self == null || world == null || mc.interactionManager == null) return false;
        long n = Util.getMeasuringTimeMs();
        dtMs = lastMs == 0 ? 50 : (int) Math.max(1, Math.min(250, n - lastMs));
        lastMs = n; nowMs = n; tick++;
        pos = self.getEntityPos(); eye = self.getEyePos(); vel = self.getVelocity();
        hp = self.getHealth() + self.getAbsorptionAmount();
        onGround = self.isOnGround();
        fall = (double) self.fallDistance;
        falling = !onGround && vel.y < -0.08 && !self.isTouchingWater() && !self.isClimbing() && !self.isGliding();
        var g = Geo.groundBelow(world, pos.x, pos.y - 0.01, pos.z, 90);
        groundGap = g == null ? 99 : Math.max(0, pos.y - (g.getY() + 1));
        loadout.scan(self);
        actionDone = false;
        return true;
    }

    /** Posição/velocidade do alvo e métricas relativas (depois do SmTarget). */
    public void refreshTarget() {
        if (target == null) { prevTarget = null; prevT = null; return; }
        tPos = target.getEntityPos();
        if (target == prevTarget && prevT != null) {
            Vec3d v = tPos.subtract(prevT).multiply(50.0 / Math.max(1, dtMs));   // blocos por tick
            tVel = tVel.multiply(0.5).add(v.multiply(0.5));
        } else tVel = Vec3d.ZERO;
        prevTarget = target; prevT = tPos;

        above = pos.y - tPos.y;
        horiz = Math.hypot(tPos.x - pos.x, tPos.z - pos.z);
        dist3 = Geo.distToBox(eye, target.getBoundingBox());
        tBlocking = target.isBlocking();
        tShield = target.getOffHandStack().isOf(Items.SHIELD) || target.getMainHandStack().isOf(Items.SHIELD);

        // O escudo só protege contra quem está na frente (plano horizontal). Atrás, ou bem por cima, não bloqueia.
        Vec3d v = new Vec3d(pos.x - tPos.x, 0, pos.z - tPos.z);
        double len = v.length();
        if (len < 0.35) { frontDot = 0; behind = true; }
        else {
            frontDot = v.multiply(1 / len).dotProduct(Vec3d.fromPolar(0, target.getYaw()));
            behind = frontDot < -0.2;
        }
    }

    /** Centro do corpo do alvo com antecipação (lead em ticks; vertical limitado). */
    public Vec3d trackPoint(double leadTicks) {
        if (target == null) return eye;
        double vy = Math.max(-0.8, Math.min(0.8, tVel.y));
        return tPos.add(0, target.getHeight() * 0.5, 0).add(tVel.x * leadTicks, vy * leadTicks, tVel.z * leadTicks);
    }
}
