package dev.nyan.mixin;

import dev.nyan.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Dano confirmado pelo servidor (onDamaged no cliente), usado pelo Hit Sounds e pelo Combo Counter. */
@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    @Inject(method = "onDamaged", at = @At("HEAD"))
    private void nyan$hitSound(DamageSource source, CallbackInfo ci) {
        if (!MinecraftClient.getInstance().isOnThread()) return;
        Modules.HIT_SOUNDS.onDamaged((Entity) (Object) this, source);
        Modules.COMBO.onDamaged((Entity) (Object) this, source);
    }
}
