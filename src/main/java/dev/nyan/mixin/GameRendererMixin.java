package dev.nyan.mixin;

import dev.nyan.NyanClient;
import dev.nyan.module.Modules;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    @org.spongepowered.asm.mixin.injection.Redirect(method = "tiltViewWhenHurt",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/option/SimpleOption;getValue()Ljava/lang/Object;"))
    private Object nyan$hurtCam(net.minecraft.client.option.SimpleOption<?> option) {
        Object value = option.getValue();
        var hurt = dev.nyan.render.Render.HURT_CAM;
        return hurt.enabled() ? (Object) ((Double) value * hurt.value("strength") / 100.0) : value;
    }

    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
    private void nyan$zoom(Camera camera, float delta, boolean changing, CallbackInfoReturnable<Float> cir) {
        if (changing) dev.nyan.render.Render.NAME_TAGS.fov = Modules.ZOOM.enabled() && NyanClient.zoomKey.isPressed()
                ? cir.getReturnValue() / 4.0f : cir.getReturnValue();
        if (changing && Modules.ZOOM.enabled() && NyanClient.zoomKey.isPressed()) cir.setReturnValue(cir.getReturnValue() / 4.0f);
    }
}
