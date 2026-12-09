package dev.nyan.bot;

import dev.nyan.module.BotSettingsModule;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/** Reconhece End Crystals (danos para mim e para o alvo) e planeja o DTap contra alvo no ar. */
public final class CrystalAnalyzer {
    public static final class Dtap {
        public BlockPos obsidian, support;
        public boolean obsidianExists;
        public Vec3d crystalCenter;      // onde o cristal fica (acima do obsidian)
        public double targetDmg, selfDmg;
    }

    public static final class Result {
        public final List<EndCrystalEntity> crystals = new ArrayList<>();
        /** Cristal que me mataria/feriria demais (inimigo ou meu). */
        public EndCrystalEntity threat;
        public double threatSelfDmg;
        /** Melhor cristal para quebrar agora (dano bom no alvo, aceitável em mim, ao alcance). */
        public EndCrystalEntity bestBreak;
        public Dtap dtap;
    }

    private long nextScan;
    private Result cache = new Result();
    private final Set<Integer> noticed = new HashSet<>();   // cristais que o bot já percebeu (atenção depende do tier)

    public void reset() { nextScan = 0; cache = new Result(); noticed.clear(); }

    private boolean notices(int id, SkillTier t) {
        if (noticed.contains(id)) return true;
        if (SkillTier.roll(t.notice)) { noticed.add(id); return true; }
        return false;
    }

    public void analyze(SimulationState s) {
        if (s.nowMs < nextScan) { s.crystal = cache; return; }
        nextScan = s.nowMs + 60;
        Result r = new Result();
        double maxSelf = BotSettingsModule.i("max_self_dmg"), minTarget = BotSettingsModule.i("min_target_dmg");
        double bestScore = -1e9;
        SkillTier tier = SkillTier.current();
        if (noticed.size() > 128) noticed.clear();
        for (EndCrystalEntity c : s.world.getEntitiesByClass(EndCrystalEntity.class, s.self.getBoundingBox().expand(14), e -> e.isAlive())) {
            r.crystals.add(c);
            if (!notices(c.getId(), tier)) continue;     // tiers menores demoram a perceber um cristal novo
            Vec3d src = c.getEntityPos();
            BlockPos sb = BlockPos.ofFloored(src);
            double self = Blast.estimate(s.world, Blast.CRYSTAL_POWER, src, sb, s.self, null);
            double tgt = s.target == null ? 0 : Blast.estimate(s.world, Blast.CRYSTAL_POWER, src, sb, s.target, null);
            if (self >= Math.min(maxSelf, s.selfEffHealth - 1) && (r.threat == null || self > r.threatSelfDmg)) {
                r.threat = c; r.threatSelfDmg = self;
            }
            boolean reach = s.selfEye.distanceTo(c.getBoundingBox().getCenter()) <= Actions.ATTACK_REACH + 0.3;
            double score = tgt - 0.7 * self;
            if (reach && tgt >= minTarget && self <= maxSelf && score > bestScore) { bestScore = score; r.bestBreak = c; }
        }
        if (s.target != null) r.dtap = planDtap(s);
        cache = r;
        s.crystal = r;
    }

    /**
     * DTap: obsidian no chão sob (ou ao lado de) um alvo no ar + cristal em cima. Depois: bater no cristal
     * e dar o segundo golpe com a espada. Só considera posições dentro do alcance de colocação.
     */
    private Dtap planDtap(SimulationState s) {
        if (s.loadout.obsidian < 0 && !hasObsidianNear(s)) return null;
        Dtap best = null;
        double bestScore = -1e9;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos support = Geo.groundBelow(s.world, s.targetPos.x + dx, s.targetPos.y - 0.01, s.targetPos.z + dz, 12);
            if (support == null) continue;
            BlockPos obs = support.up();
            BlockState st = s.world.getBlockState(obs);
            boolean exists = st.isOf(Blocks.OBSIDIAN) || st.isOf(Blocks.BEDROCK);
            BlockPos above = obs.up(), above2 = obs.up(2);          // o cristal fica em 'above' (sobre o obsidian)
            if (!exists && !st.isReplaceable()) continue;
            if (!s.world.getBlockState(above).isAir() || !s.world.getBlockState(above2).isAir()) continue;
            if (exists && !s.world.getEntitiesByClass(net.minecraft.entity.Entity.class,
                    new net.minecraft.util.math.Box(above), e -> !e.isSpectator() && e != s.target).isEmpty()) continue;
            if (s.selfEye.distanceTo(Actions.faceCenter(obs, Direction.UP)) > Actions.PLACE_REACH) continue;
            Vec3d center = new Vec3d(obs.getX() + 0.5, obs.getY() + 1, obs.getZ() + 0.5);
            Dtap d = new Dtap();
            d.obsidian = obs; d.support = support; d.obsidianExists = exists; d.crystalCenter = center;
            d.targetDmg = Blast.estimate(s.world, Blast.CRYSTAL_POWER, center, above, s.target, null);
            d.selfDmg = Blast.estimate(s.world, Blast.CRYSTAL_POWER, center, above, s.self, null);
            double score = d.targetDmg - 0.7 * d.selfDmg;
            if (score > bestScore) { bestScore = score; best = d; }
        }
        return best;
    }

    private boolean hasObsidianNear(SimulationState s) {
        BlockPos c = BlockPos.ofFloored(s.targetPos);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = -12; dy <= 0; dy++) {
            BlockState st = s.world.getBlockState(c.add(dx, dy, dz));
            if (st.isOf(Blocks.OBSIDIAN) || st.isOf(Blocks.BEDROCK)) return true;
        }
        return false;
    }

    public static boolean viable(Dtap d) {
        return d != null && d.targetDmg >= BotSettingsModule.i("min_target_dmg")
                && d.selfDmg <= BotSettingsModule.i("max_self_dmg");
    }
}
