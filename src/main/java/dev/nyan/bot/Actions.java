package dev.nyan.bot;

import net.minecraft.entity.Entity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/** Interações com o servidor (uma por tick, marcadas em SimulationState.actionDone). */
public final class Actions {
    private Actions() {}

    public static final double PLACE_REACH = 4.4, ATTACK_REACH = 3.0;

    public static void select(SimulationState s, int hotbarSlot) {
        if (hotbarSlot >= 0 && hotbarSlot < 9) s.self.getInventory().setSelectedSlot(hotbarSlot);
    }

    public static Vec3d faceCenter(BlockPos p, Direction face) {
        return Vec3d.ofCenter(p).add(face.getOffsetX() * 0.5, face.getOffsetY() * 0.5, face.getOffsetZ() * 0.5);
    }

    /** Usa o item da mão principal no bloco 'target' pela face 'face' (colocar bloco / carregar / detonar). */
    public static ActionResult useOnBlock(SimulationState s, BlockPos target, Direction face) {
        BlockHitResult hit = new BlockHitResult(faceCenter(target, face), face, target, false);
        ActionResult r = s.mc.interactionManager.interactBlock(s.self, Hand.MAIN_HAND, hit);
        if (r.isAccepted()) s.self.swingHand(Hand.MAIN_HAND);
        s.actionDone = true;
        return r;
    }

    /** Face do bloco voltada para mim (para interagir com um bloco já colocado). */
    public static Direction faceToward(SimulationState s, BlockPos p) {
        Vec3d d = s.selfEye.subtract(Vec3d.ofCenter(p));
        return Direction.getFacing(d.x, d.y, d.z);
    }

    public static void attack(SimulationState s, Entity e) {
        if (Spears.isSpear(s.self.getMainHandStack())) dev.nyan.nav.AttackKey.press(s.mc);   // Spear: botão Attack/Destroy
        else Spears.attack(s.mc, s.self, e);
        s.self.swingHand(Hand.MAIN_HAND);
        s.actionDone = true;
    }
}
