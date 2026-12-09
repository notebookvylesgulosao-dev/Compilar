package dev.nyan.bot;

import java.util.Set;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.World;

/** Estimativa de dano de explosão (fórmula vanilla; exposição amostrada em grade 2x3x2). */
public final class Blast {
    private Blast() {}

    public static final double ANCHOR_POWER = 5.0, CRYSTAL_POWER = 6.0;

    public static double exposure(World w, Vec3d src, Box box, BlockPos srcBlock, Set<BlockPos> virtual) {
        int seen = 0, total = 0;
        double[] fx = {0.2, 0.8}, fy = {0.1, 0.5, 0.9}, fz = {0.2, 0.8};
        for (double ax : fx) for (double ay : fy) for (double az : fz) {
            Vec3d p = new Vec3d(box.minX + box.getLengthX() * ax, box.minY + box.getLengthY() * ay, box.minZ + box.getLengthZ() * az);
            total++;
            if (!Geo.blocked(w, p, src, srcBlock, virtual)) seen++;
        }
        return total == 0 ? 0 : (double) seen / total;
    }

    /** Dano bruto (antes da armadura) de uma explosão de 'power' para uma entidade em 'entityPos'. */
    public static double raw(double power, Vec3d src, Vec3d entityPos, double exposure, Difficulty diff) {
        double q = power * 2, dist = Math.sqrt(entityPos.squaredDistanceTo(src));
        if (dist > q) return 0;
        double impact = (1 - dist / q) * exposure;
        double dmg = Math.floor((impact * impact + impact) / 2 * 7 * q + 1);
        if (diff == Difficulty.PEACEFUL) return 0;
        if (diff == Difficulty.EASY) dmg = Math.min(dmg / 2 + 1, dmg);
        else if (diff == Difficulty.HARD) dmg = dmg * 3 / 2;
        return dmg;
    }

    /** Aplica a redução de armadura vanilla (sem encantamentos). */
    public static double afterArmor(LivingEntity e, double dmg) {
        double armor = e.getAttributeValue(EntityAttributes.ARMOR);
        double tough = e.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
        double f = 2 + tough / 4;
        double g = Math.max(armor * 0.2, Math.min(20, armor - dmg / f));
        return dmg * (1 - g / 25);
    }

    /** Estimativa completa para 'e' (usa a posição e a caixa atuais). */
    public static double estimate(World w, double power, Vec3d src, BlockPos srcBlock, LivingEntity e, Set<BlockPos> virtual) {
        double ex = exposure(w, src, e.getBoundingBox(), srcBlock, virtual);
        return afterArmor(e, raw(power, src, e.getEntityPos(), ex, w.getDifficulty()));
    }
}
