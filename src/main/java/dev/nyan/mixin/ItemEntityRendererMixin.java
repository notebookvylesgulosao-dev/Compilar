package dev.nyan.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nyan.render.GroundItem;
import dev.nyan.render.Render;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import net.minecraft.client.render.state.CameraRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.random.Random;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(ItemEntityRenderer.class)
public class ItemEntityRendererMixin {
    @Shadow @Final private Random random;

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/ItemEntity;Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;F)V", at = @At("TAIL"))
    private void nyan$state(ItemEntity item, ItemEntityRenderState state, float tick, CallbackInfo ci) {
        ((GroundItem) state).nyan$set(item.isOnGround(), item.getId() * 47 % 360);
    }

    /** Item deitado quando no chão; gira enquanto cai. */
    @Inject(method = "render(Lnet/minecraft/client/render/entity/state/ItemEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;Lnet/minecraft/client/render/state/CameraRenderState;)V",
            at = @At("HEAD"), cancellable = true)
    private void nyan$physics(ItemEntityRenderState state, MatrixStack matrices, OrderedRenderCommandQueue queue,
                              CameraRenderState camera, CallbackInfo ci) {
        if (!Render.ITEM_PHYSICS.enabled() || state.itemRenderState.isEmpty()) return;
        GroundItem item = (GroundItem) state;
        float scale = Render.ITEM_PHYSICS.value("scale") / 100f;
        matrices.push();
        matrices.translate(0, 0.03, 0);
        matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(item.nyan$angle()));
        float tilt = item.nyan$ground() ? 90 : state.age * Render.ITEM_PHYSICS.value("spin") * 3;
        matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(tilt));
        matrices.scale(scale, scale, scale);
        matrices.translate(0, -0.18, 0);
        ItemEntityRenderer.render(matrices, queue, state.light, state, random);
        matrices.pop();
        ci.cancel();
    }
}
