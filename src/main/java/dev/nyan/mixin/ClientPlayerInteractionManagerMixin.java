package dev.nyan.mixin;

import dev.nyan.module.AttackHooks;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Antes e depois do ataque corpo a corpo comum. */
@Mixin(ClientPlayerInteractionManager.class)
public class ClientPlayerInteractionManagerMixin {
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void nyan$beforeAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        AttackHooks.beforeAttack(target);
    }

    @Inject(method = "attackEntity", at = @At("RETURN"))
    private void nyan$afterAttack(PlayerEntity player, Entity target, CallbackInfo ci) {
        AttackHooks.afterAttack(target);
    }
}
