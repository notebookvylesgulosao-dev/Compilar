package dev.nyan.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nyan.render.Render;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameOverlayRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.Sprite;
import net.minecraft.client.util.math.MatrixStack;

@Mixin(InGameOverlayRenderer.class)
public class InGameOverlayRendererMixin {
    @Inject(method = "renderFireOverlay", at = @At("HEAD"))
    private static void nyan$lowerFire(MatrixStack matrices, VertexConsumerProvider consumers, Sprite sprite, CallbackInfo ci) {
        matrices.push();
        if (Render.LOW_FIRE.enabled()) matrices.translate(0, -0.5f * Render.LOW_FIRE.value("lower") / 100f, 0);
    }

    @Inject(method = "renderFireOverlay", at = @At("TAIL"))
    private static void nyan$restoreFire(MatrixStack matrices, VertexConsumerProvider consumers, Sprite sprite, CallbackInfo ci) {
        matrices.pop();
    }

    @Inject(method = "renderUnderwaterOverlay", at = @At("HEAD"), cancellable = true)
    private static void nyan$clear(MinecraftClient mc, MatrixStack matrices, VertexConsumerProvider consumers, CallbackInfo ci) {
        if (Render.CLEAR_WATER.enabled() && Render.CLEAR_WATER.is("overlay")) ci.cancel();
    }
}
