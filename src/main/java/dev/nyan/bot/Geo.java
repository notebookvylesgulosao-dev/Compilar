package dev.nyan.bot;

import java.util.Set;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/** Utilitários de geometria e leitura do mundo (sem estado). */
public final class Geo {
    private Geo() {}

    public static boolean solid(World w, BlockPos p) {
        BlockState s = w.getBlockState(p);
        return !s.getCollisionShape(w, p).isEmpty();
    }

    public static boolean passable(World w, BlockPos p) {
        BlockState s = w.getBlockState(p);
        return s.getCollisionShape(w, p).isEmpty() && s.getFluidState().isEmpty();
    }

    public static boolean dangerous(World w, BlockPos p) {
        BlockState s = w.getBlockState(p);
        return s.getFluidState().isIn(FluidTags.LAVA) || s.isOf(Blocks.FIRE) || s.isOf(Blocks.SOUL_FIRE)
                || s.isOf(Blocks.MAGMA_BLOCK) || s.isOf(Blocks.CACTUS) || s.isOf(Blocks.CAMPFIRE) || s.isOf(Blocks.SWEET_BERRY_BUSH);
    }

    /** Célula onde dá para ficar de pé (dois blocos livres, chão sólido, sem perigo). */
    public static boolean standable(World w, BlockPos feet) {
        return passable(w, feet) && passable(w, feet.up()) && solid(w, feet.down())
                && !dangerous(w, feet) && !dangerous(w, feet.down());
    }

    /** Bloco sólido mais alto abaixo de (x,y,z) dentro de maxDown blocos; null se não houver. */
    public static BlockPos groundBelow(World w, double x, double y, double z, int maxDown) {
        BlockPos.Mutable m = new BlockPos.Mutable(MathHelper.floor(x), MathHelper.floor(y), MathHelper.floor(z));
        for (int i = 0; i <= maxDown; i++) {
            if (solid(w, m)) return m.toImmutable();
            m.move(0, -1, 0);
        }
        return null;
    }

    /** Distância de um ponto até a caixa (0 se estiver dentro). */
    public static double distToBox(Vec3d p, Box b) {
        double dx = Math.max(Math.max(b.minX - p.x, 0), p.x - b.maxX);
        double dy = Math.max(Math.max(b.minY - p.y, 0), p.y - b.maxY);
        double dz = Math.max(Math.max(b.minZ - p.z, 0), p.z - b.maxZ);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /** Há bloco com colisão (ou bloco virtual) entre a e b? 'skip' é ignorado (ex.: o próprio anchor). */
    public static boolean blocked(World w, Vec3d a, Vec3d b, BlockPos skip, Set<BlockPos> virtual) {
        double dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z;
        int x = MathHelper.floor(a.x), y = MathHelper.floor(a.y), z = MathHelper.floor(a.z);
        int ex = MathHelper.floor(b.x), ey = MathHelper.floor(b.y), ez = MathHelper.floor(b.z);
        int sx = Double.compare(dx, 0), sy = Double.compare(dy, 0), sz = Double.compare(dz, 0);
        double tdx = dx == 0 ? Double.POSITIVE_INFINITY : 1 / Math.abs(dx);
        double tdy = dy == 0 ? Double.POSITIVE_INFINITY : 1 / Math.abs(dy);
        double tdz = dz == 0 ? Double.POSITIVE_INFINITY : 1 / Math.abs(dz);
        double tx = dx == 0 ? Double.POSITIVE_INFINITY : (sx > 0 ? x + 1 - a.x : a.x - x) * tdx;
        double ty = dy == 0 ? Double.POSITIVE_INFINITY : (sy > 0 ? y + 1 - a.y : a.y - y) * tdy;
        double tz = dz == 0 ? Double.POSITIVE_INFINITY : (sz > 0 ? z + 1 - a.z : a.z - z) * tdz;
        for (int i = 0; i < 96; i++) {
            BlockPos p = new BlockPos(x, y, z);
            if (skip == null || !p.equals(skip)) {
                if (virtual != null && virtual.contains(p)) return true;
                if (solid(w, p)) return true;
            }
            if (x == ex && y == ey && z == ez) return false;
            if (tx <= ty && tx <= tz) { x += sx; tx += tdx; }
            else if (ty <= tz) { y += sy; ty += tdy; }
            else { z += sz; tz += tdz; }
        }
        return false;
    }

    /** {yaw, pitch} em graus para olhar de 'from' até 'to' (convenção do Minecraft). */
    public static float[] angles(Vec3d from, Vec3d to) {
        double dx = to.x - from.x, dy = to.y - from.y, dz = to.z - from.z;
        double h = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) (Math.toDegrees(Math.atan2(-dx, dz)));
        float pitch = (float) (-Math.toDegrees(Math.atan2(dy, h)));
        return new float[]{yaw, pitch};
    }
}
