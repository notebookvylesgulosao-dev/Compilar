package dev.nyan.nav;

import dev.nyan.bot.Geo;
import java.util.Random;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Navegação compartilhada pelos bots (CPvP Bot e Spear Mace Bot). Recebe a direção que o bot QUER seguir (mundo, plano
 * horizontal) e devolve a direção que ele PODE seguir: desvia de paredes, sobe degraus pulando, evita bordas/lava e,
 * se mesmo assim ficar preso, executa uma sequência de recuperação (pular, lateral, recuar, direção aleatória).
 *
 * Tudo usa as colisões reais do mundo ({@code isSpaceEmpty} com a caixa do jogador); nenhuma colisão é desligada.
 * Deve ser chamado uma vez por tick do jogador (KeyboardInput.tick), porque os contadores são em ticks.
 *
 * Detector de travamento: conta ticks SEM avanço horizontal (deslocamento do tick &lt; 0,035 bloco). Pular contra uma
 * parede não zera o contador, porque o que é medido é o deslocamento horizontal, não a posição de referência.
 */
public final class Navigator {
    public static final class Out {
        /** Direção no mundo (módulo 0..1). */
        public Vec3d dir = Vec3d.ZERO;
        public boolean jump, sprint;
    }

    private enum Probe { OPEN, STEP, WALL, DROP }
    private enum Rec { NONE, JUMP, SIDE, BACK, WANDER }

    private static final int STUCK_TICKS = 8;          // 0,4 s sem avançar
    private static final double MIN_ADVANCE = 0.035;   // blocos por tick (andar normal = ~0,2)
    private static final int[] OFFSETS = {0, 25, 50, 75, 100, 135, 180};

    private final boolean allowJump;
    private final int maxDrop;
    private final Random rng = new Random();
    public final Out out = new Out();

    private Vec3d last, recStart, wander = Vec3d.ZERO;
    private int idleTicks, freeTicks, recTicks, escalation, prefSign = 1, prefTicks;
    private Rec rec = Rec.NONE;

    /** @param allowJump pode pular degraus/obstáculos  @param maxDrop queda máxima aceita ao andar no chão (blocos) */
    public Navigator(boolean allowJump, int maxDrop) {
        this.allowJump = allowJump;
        this.maxDrop = maxDrop;
    }

    public void reset() {
        last = null; recStart = null; rec = Rec.NONE;
        idleTicks = freeTicks = recTicks = escalation = prefTicks = 0;
        out.dir = Vec3d.ZERO; out.jump = out.sprint = false;
    }

    public boolean recovering() { return rec != Rec.NONE; }

    public Out steer(ClientPlayerEntity p, World w, Vec3d want, boolean sprintWanted) {
        out.dir = Vec3d.ZERO; out.jump = false; out.sprint = false;
        Vec3d pos = p.getEntityPos();
        double adv = last == null ? 1 : Math.hypot(pos.x - last.x, pos.z - last.z);
        last = pos;

        double len = Math.hypot(want.x, want.z);
        if (len < 0.05) { idleTicks = 0; endRecovery(); return out; }          // não quer andar
        Vec3d wd = new Vec3d(want.x / len, 0, want.z / len);
        double mag = Math.min(1.0, len);

        // Água, lava e escadas: movimento livre (sobe empurrando contra a parede)
        if (p.isTouchingWater() || p.isInLava() || p.isClimbing()) {
            out.dir = wd.multiply(mag); out.jump = p.horizontalCollision; idleTicks = 0; endRecovery();
            return out;
        }
        // No ar não há atrito nem degrau: o controle aéreo vai direto
        if (!p.isOnGround()) {
            out.dir = wd.multiply(mag); out.sprint = sprintWanted; idleTicks = 0;
            return out;
        }

        if (adv > 0.1) { if (++freeTicks > 40) escalation = 0; } else freeTicks = 0;
        if (prefTicks > 0) prefTicks--;

        if (rec == Rec.NONE) {
            if (adv < MIN_ADVANCE) idleTicks++; else idleTicks = Math.max(0, idleTicks - 3);
            if (idleTicks >= STUCK_TICKS) startRecovery(p, w, wd, pos);
        }
        if (rec != Rec.NONE) { recover(p, w, wd, pos, mag); return out; }

        // Escolhe o rumo mais próximo do desejado que seja andável (lado preferido estável, sem oscilar)
        for (int o : OFFSETS) {
            for (int k = 0; k < (o == 0 || o == 180 ? 1 : 2); k++) {
                int sign = o == 0 || o == 180 ? 1 : (k == 0 ? prefSign : -prefSign);
                Vec3d dir = rotate(wd, o * sign);
                Probe pr = probe(p, w, dir);
                if (pr == Probe.OPEN || (pr == Probe.STEP && allowJump)) {
                    if (o != 0 && o != 180 && sign != prefSign) { prefSign = sign; prefTicks = 30; }
                    out.dir = dir.multiply(mag * (o == 0 ? 1.0 : 0.9));
                    out.jump = pr == Probe.STEP;
                    out.sprint = sprintWanted && o <= 50 && !out.jump;
                    return out;
                }
                if (o == 0 && prefTicks <= 0) prefSign = clearance(p, w, rotate(wd, 60)) >= clearance(p, w, rotate(wd, -60)) ? 1 : -1;
            }
        }
        // Cercado: em vez de parar, segue o rumo seguro (sem borda/lava) com mais espaço livre; o detector de
        // travamento e a recuperação (pular, lateral, recuar) assumem se ainda assim não sair do lugar.
        Vec3d best = null;
        double bestClear = -1;
        for (int o : OFFSETS) {
            for (int sg = -1; sg <= 1; sg += 2) {
                Vec3d d = rotate(wd, o * sg);
                if (probe(p, w, d) == Probe.DROP) continue;
                double c = clearance(p, w, d);
                if (c > bestClear) { bestClear = c; best = d; }
            }
        }
        if (best != null) {
            out.dir = best.multiply(Math.max(0.6, mag));
            out.jump = allowJump && bestClear < 1.0;
        }
        return out;
    }

    // ------------------------------------------------------------------ recuperação

    private void startRecovery(ClientPlayerEntity p, World w, Vec3d wd, Vec3d pos) {
        rec = escalation == 0 ? Rec.JUMP : escalation == 1 ? Rec.SIDE : escalation == 2 ? Rec.BACK : Rec.WANDER;
        recTicks = rec == Rec.JUMP ? 8 : rec == Rec.SIDE ? 14 : rec == Rec.BACK ? 12 : 20;
        recStart = pos;
        escalation++;
        if (rec == Rec.SIDE) prefSign = clearance(p, w, rotate(wd, 90)) >= clearance(p, w, rotate(wd, -90)) ? 1 : -1;
        if (rec == Rec.WANDER) wander = rotate(wd, 90 + rng.nextInt(180) * (rng.nextBoolean() ? 1 : -1));
        idleTicks = 0;
    }

    private void endRecovery() { rec = Rec.NONE; recTicks = 0; }

    private void recover(ClientPlayerEntity p, World w, Vec3d wd, Vec3d pos, double mag) {
        if (--recTicks <= 0 || (recStart != null && pos.squaredDistanceTo(recStart) > 2.25)) { endRecovery(); idleTicks = 0; return; }
        Vec3d dir = switch (rec) {
            case JUMP -> wd;
            case SIDE -> { Vec3d d = rotate(wd, 90 * prefSign); yield probe(p, w, d) == Probe.WALL ? rotate(wd, -90 * prefSign) : d; }
            case BACK -> wd.negate();
            default -> wander;
        };
        // recuperação nunca anda para uma borda/lava
        if (probe(p, w, dir) == Probe.DROP) dir = dir.negate();
        out.dir = dir.multiply(mag);
        out.jump = allowJump;
    }

    // ------------------------------------------------------------------ sondagem do mundo

    private static Vec3d rotate(Vec3d d, double deg) {
        double a = Math.toRadians(deg), c = Math.cos(a), s = Math.sin(a);
        return new Vec3d(d.x * c - d.z * s, 0, d.x * s + d.z * c);
    }

    /** Até onde (blocos, máx. 4) dá para andar em linha reta na altura atual. */
    private double clearance(ClientPlayerEntity p, World w, Vec3d dir) {
        Box b = p.getBoundingBox();
        for (double d = 0.5; d <= 4.0; d += 0.5)
            if (!w.isSpaceEmpty(p, b.offset(dir.x * d, 0, dir.z * d))) return d - 0.5;
        return 4.0;
    }

    private Probe probe(ClientPlayerEntity p, World w, Vec3d dir) {
        Box b = p.getBoundingBox();
        Probe near = probeAt(p, w, b, dir, 0.7);
        if (near != Probe.OPEN && near != Probe.STEP) return near;
        Probe far = probeAt(p, w, b, dir, 1.4);
        if (far == Probe.WALL || far == Probe.DROP) return far;
        return near;
    }

    private Probe probeAt(ClientPlayerEntity p, World w, Box b, Vec3d dir, double dist) {
        Box s = b.offset(dir.x * dist, 0, dir.z * dist);
        if (!w.isSpaceEmpty(p, s)) {
            // degrau automático do jogo (até 0,6): não precisa pular
            if (w.isSpaceEmpty(p, s.offset(0, 0.6, 0)) && w.isSpaceEmpty(p, b.offset(0, 0.6, 0))) return Probe.OPEN;
            if (allowJump && w.isSpaceEmpty(p, s.offset(0, 1.0, 0)) && w.isSpaceEmpty(p, b.offset(0, 1.0, 0))) return Probe.STEP;
            return Probe.WALL;
        }
        if (maxDrop >= 0) {
            double cx = (s.minX + s.maxX) / 2, cz = (s.minZ + s.maxZ) / 2;
            BlockPos g = Geo.groundBelow(w, cx, s.minY - 0.01, cz, maxDrop);
            if (g == null || Geo.dangerous(w, g) || Geo.dangerous(w, BlockPos.ofFloored(cx, s.minY, cz))) return Probe.DROP;
        }
        return Probe.OPEN;
    }
}
