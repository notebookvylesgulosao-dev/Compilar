package dev.nyan.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nyan.render.Render;
import net.minecraft.client.render.fog.FogRenderer;

@Mixin(FogRenderer.class)
public class FogRendererMixin {
    @ModifyVariable(method = "getFogBuffer", at = @At("HEAD"), argsOnly = true)
    private FogRenderer.FogType nyan$noFog(FogRenderer.FogType type) {
        return Render.removeFog() ? FogRenderer.FogType.NONE : type;
    }
}
