package dev.nyan.module;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;

/** Validação de alvos compartilhada pelo Trigger Bot e pelo Aim Assist (modo: 0 = jogadores, 1 = jogadores + hostis, 2 = todos). */
final class CombatTargets {
    private CombatTargets() {}

    static boolean valid(ClientPlayerEntity self, Entity e, int mode) {
        if (e == null || e == self || !(e instanceof LivingEntity) || !e.isAlive() || e.isSpectator()) return false;
        if (e instanceof ArmorStandEntity || self.isTeammate(e)) return false;
        return switch (mode) {
            case 0 -> e instanceof PlayerEntity;
            case 1 -> e instanceof PlayerEntity || e instanceof Monster;
            default -> true;
        };
    }
}
