package dev.nyan.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nyan.render.Chams;
import dev.nyan.render.Render;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin {
    @Shadow public abstract Identifier getTexture(LivingEntityRenderState state);

    @Inject(method = "getRenderLayer", at = @At("HEAD"), cancellable = true)
    private void nyan$chams(LivingEntityRenderState state, boolean body, boolean translucent, boolean outline,
                            CallbackInfoReturnable<RenderLayer> cir) {
        if (body && Render.chams(state.entityType)) cir.setReturnValue(Chams.layer(getTexture(state)));
    }

    @Inject(method = "getMixColor", at = @At("HEAD"), cancellable = true)
    private void nyan$tint(LivingEntityRenderState state, CallbackInfoReturnable<Integer> cir) {
        if (Render.CHAMS.is("tint") && Render.chams(state.entityType)) cir.setReturnValue(Render.CHAMS.argb("color"));
    }
}
