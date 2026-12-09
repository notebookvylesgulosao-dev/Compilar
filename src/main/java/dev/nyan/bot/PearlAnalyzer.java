package dev.nyan.bot;

import dev.nyan.module.BotSettingsModule;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.util.math.Vec3d;

/** Reconhece Ender Pearls em voo, simula a trajetória e avisa onde (e quando) o dono vai aparecer. */
public final class PearlAnalyzer {
    public record Flight(EnderPearlEntity pearl, Vec3d landing, int ticks, boolean byTarget) {}

    public static final class Result {
        public final List<Flight> flights = new ArrayList<>();
        /** Pearl do alvo que cai perto de mim (ameaça). */
        public Flight threat;
        /** Pearl do alvo em voo: não iniciar novas sequências até ela pousar. */
        public boolean holdOff;
        public int targetThrows;
        public long lastThrowMs;
    }

    private final Set<Integer> seen = new HashSet<>();
    private final Set<Integer> noticed = new HashSet<>();   // pearls que o bot já percebeu (atenção depende do tier)
    private int throwsByTarget;
    private long lastThrowMs;

    public void reset() { seen.clear(); noticed.clear(); throwsByTarget = 0; lastThrowMs = 0; }

    private boolean notices(int id, SkillTier t) {
        if (noticed.contains(id)) return true;
        if (SkillTier.roll(t.pearlNotice)) { noticed.add(id); return true; }
        return false;
    }

    public void analyze(SimulationState s) {
        Result r = new Result();
        SkillTier t = SkillTier.current();
        double radius = t.pearlRadius;
        var box = s.self.getBoundingBox().expand(64);
        for (EnderPearlEntity e : s.world.getEntitiesByClass(EnderPearlEntity.class, box, x -> x.isAlive())) {
            Entity owner = e.getOwner();
            boolean byTarget = owner != null && s.target != null && owner.getUuid().equals(s.target.getUuid());
            if (byTarget && seen.add(e.getId())) { throwsByTarget++; lastThrowMs = s.nowMs; }
            Flight f = simulate(s, e, byTarget);
            r.flights.add(f);
            if (byTarget && notices(e.getId(), t)) {
                if (f.landing().squaredDistanceTo(s.selfPos) < radius * radius && (r.threat == null || f.ticks() < r.threat.ticks())) r.threat = f;
                if (t.pearlHold && BotSettingsModule.i("pearl_hold") == 1) r.holdOff = true;
            }
        }
        if (seen.size() > 256) seen.clear();
        if (noticed.size() > 256) noticed.clear();
        r.targetThrows = throwsByTarget;
        r.lastThrowMs = lastThrowMs;
        s.pearl = r;
    }

    /** ThrownEntity: move pela velocidade, depois v *= 0.99 e v.y -= 0.03 por tick. */
    private Flight simulate(SimulationState s, EnderPearlEntity e, boolean byTarget) {
        Vec3d p = e.getEntityPos(), v = e.getVelocity();
        int t = 0;
        for (; t < 120; t++) {
            Vec3d next = p.add(v);
            if (Geo.blocked(s.world, p, next, null, null) || next.y < s.world.getBottomY()) break;
            p = next;
            v = new Vec3d(v.x * 0.99, v.y * 0.99 - 0.03, v.z * 0.99);
        }
        return new Flight(e, p, t, byTarget);
    }
}
