package dev.nyan.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nyan.render.AlphaConsumer;
import dev.nyan.render.Render;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.block.FluidRenderer;
import net.minecraft.fluid.FluidState;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.BlockRenderView;

@Mixin(FluidRenderer.class)
public class FluidRendererMixin {
    @ModifyVariable(method = "render", at = @At("HEAD"), argsOnly = true)
    private VertexConsumer nyan$water(VertexConsumer consumer, BlockRenderView world, BlockPos pos, VertexConsumer original,
                                      BlockState block, FluidState fluid) {
        int alpha = Render.CLEAR_WATER.alpha;
        return alpha < 100 && fluid.isIn(FluidTags.WATER) ? new AlphaConsumer(consumer, alpha / 100f) : consumer;
    }
}
