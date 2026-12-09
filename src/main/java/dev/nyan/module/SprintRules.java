package dev.nyan.module;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffects;

/** Condições para (re)ativar o sprint, compartilhadas por Keep Sprint, W-Tap e S-Tap. */
final class SprintRules {
    private SprintRules() {}

    static boolean canSprint(ClientPlayerEntity p) {
        return p.input.hasForwardMovement() && !p.isSneaking() && !p.isUsingItem() && !p.horizontalCollision
                && !p.hasStatusEffect(StatusEffects.BLINDNESS) && !(p.isTouchingWater() && !p.isSubmergedInWater())
                && (p.getHungerManager().getFoodLevel() > 6 || p.getAbilities().allowFlying);
    }
}
