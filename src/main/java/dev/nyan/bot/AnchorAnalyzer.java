package dev.nyan.bot;

import dev.nyan.module.BotSettingsModule;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Analisa o Respawn Anchor: planeja onde colocar (perto do alvo), estima dano no alvo e em mim
 * (sem e com proteção na frente) e reconhece anchors já existentes no mundo.
 */
public final class AnchorAnalyzer {
    public record Cell(BlockPos pos, BlockPos support, Direction face) {}

    public static final class Plan {
        public BlockPos anchor, support;
        public Direction face;
        public Vec3d center;
        public double targetDmg, selfDmg, selfDmgShielded;
        public final List<Cell> shield = new ArrayList<>();
        /** Slot da hotbar do bloco de proteção (glowstone, ou obsidian se faltar). -1 = sem proteção. */
        public int shieldSlot = -1;
    }

    public static final class Result {
        public boolean dimensionOk;          // anchor só explode fora do Nether
        public Plan plan;
        public BlockPos existing;            // anchor já existente mais perto do alvo
        public int existingCharges;
        /** Anchor carregado perto de mim que não é do meu plano: perigo. */
        public boolean chargedNearSelf;
    }

    private static final Direction[] HORIZ = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
    private long nextScan;
    private Result cache = new Result();

    public void reset() { nextScan = 0; cache = new Result(); }

    public void analyze(SimulationState s) {
        if (s.nowMs < nextScan) { s.anchor = cache; return; }   // varredura a cada 100 ms
        nextScan = s.nowMs + 100;
        Result r = new Result();
        r.dimensionOk = s.world.getRegistryKey() != net.minecraft.world.World.NETHER;
        if (r.dimensionOk) {
            scanExisting(s, r);
            if (s.target != null && s.loadout.anchor >= 0) r.plan = plan(s);
        }
        cache = r;
        s.anchor = r;
    }

    private void scanExisting(SimulationState s, Result r) {
        BlockPos c = s.target != null ? BlockPos.ofFloored(s.targetPos) : BlockPos.ofFloored(s.selfPos);
        double best = 1e9;
        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int dx = -5; dx <= 5; dx++) for (int dy = -3; dy <= 4; dy++) for (int dz = -5; dz <= 5; dz++) {
            m.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
            BlockState st = s.world.getBlockState(m);
            if (!st.isOf(Blocks.RESPAWN_ANCHOR)) continue;
            double d = dx * dx + dy * dy + dz * dz;
            if (d < best) { best = d; r.existing = m.toImmutable(); r.existingCharges = st.get(RespawnAnchorBlock.CHARGES); }
            if (st.get(RespawnAnchorBlock.CHARGES) > 0 && Vec3d.ofCenter(m).squaredDistanceTo(s.selfPos) < 36) r.chargedNearSelf = true;
        }
    }

    /** Melhor posição de anchor adjacente ao alvo (ao nível dos pés), dentro do meu alcance de colocação. */
    private Plan plan(SimulationState s) {
        if (s.targetGroundGap > 1.0) return null;                   // alvo no ar: anchor no chão não adianta
        BlockPos tb = BlockPos.ofFloored(s.targetPos), sb = BlockPos.ofFloored(s.selfPos);
        Box tBox = s.target.getBoundingBox(), sBox = s.self.getBoundingBox();
        Plan best = null;
        double bestScore = -1e9;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            BlockPos pos = tb.add(dx, 0, dz);
            if ((dx == 0 && dz == 0) || !s.world.getBlockState(pos).isReplaceable()) continue;
            Box b = new Box(pos);
            if (b.intersects(tBox) || b.intersects(sBox)) continue;
            // apoio: chão primeiro, depois paredes laterais
            BlockPos support = null; Direction face = null;
            if (Geo.solid(s.world, pos.down())) { support = pos.down(); face = Direction.UP; }
            else for (Direction d : HORIZ) if (Geo.solid(s.world, pos.offset(d))) { support = pos.offset(d); face = d.getOpposite(); break; }
            if (support == null) continue;
            if (s.selfEye.distanceTo(Actions.faceCenter(support, face)) > Actions.PLACE_REACH) continue;

            Plan p = new Plan();
            p.anchor = pos; p.support = support; p.face = face; p.center = Vec3d.ofCenter(pos);
            p.targetDmg = Blast.estimate(s.world, Blast.ANCHOR_POWER, p.center, pos, s.target, null);
            p.selfDmg = Blast.estimate(s.world, Blast.ANCHOR_POWER, p.center, pos, s.self, null);
            buildShield(s, p, sb);
            double score = p.targetDmg - 0.7 * Math.min(p.selfDmg, p.selfDmgShielded);
            if (score > bestScore) { bestScore = score; best = p; }
        }
        return best;
    }

    /** Proteção "na frente": 1-2 blocos entre mim e o anchor (pés e cabeça), usando glowstone (ou obsidian). */
    private void buildShield(SimulationState s, Plan p, BlockPos selfBlock) {
        Loadout L = s.loadout;
        int spareGlow = L.glowstoneCount - 1;   // 1 glowstone fica reservado para carregar
        if (spareGlow >= 1 && L.glowstone >= 0) p.shieldSlot = L.glowstone;
        else if (L.obsidianCount >= 1 && L.obsidian >= 0) p.shieldSlot = L.obsidian;
        int avail = p.shieldSlot == L.glowstone ? spareGlow : L.obsidianCount;
        p.selfDmgShielded = p.selfDmg;
        if (p.shieldSlot < 0 || avail < 1) { p.shieldSlot = -1; return; }

        Vec3d d = p.center.subtract(s.selfPos);
        Direction dir = Direction.getFacing(d.x, 0, d.z);
        if (dir.getAxis().isVertical()) return;
        BlockPos feet = selfBlock.offset(dir), head = feet.up();
        if (feet.equals(p.anchor) || !s.world.getBlockState(feet).isReplaceable() || !Geo.solid(s.world, feet.down())) return;
        if (new Box(feet).intersects(s.target.getBoundingBox())) return;
        Set<BlockPos> virtual = new HashSet<>();
        p.shield.add(new Cell(feet, feet.down(), Direction.UP));
        virtual.add(feet);
        if (avail >= 2 && !head.equals(p.anchor) && s.world.getBlockState(head).isReplaceable()
                && !new Box(head).intersects(s.target.getBoundingBox())) {
            p.shield.add(new Cell(head, feet, Direction.UP));
            virtual.add(head);
        }
        p.selfDmgShielded = Blast.estimate(s.world, Blast.ANCHOR_POWER, p.center, p.anchor, s.self, virtual);
    }

    /** Dano estimado AGORA (com o mundo real) no alvo/em mim para um anchor em 'pos'. */
    public static double dmgTarget(SimulationState s, BlockPos pos) {
        return Blast.estimate(s.world, Blast.ANCHOR_POWER, Vec3d.ofCenter(pos), pos, s.target, null);
    }

    public static double dmgSelf(SimulationState s, BlockPos pos) {
        return Blast.estimate(s.world, Blast.ANCHOR_POWER, Vec3d.ofCenter(pos), pos, s.self, null);
    }
}
