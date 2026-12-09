package dev.nyan.mixin;

import dev.nyan.module.Modules;
import net.minecraft.client.Mouse;
import net.minecraft.client.input.MouseInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public class MouseButtonMixin {
    @Inject(method = "onMouseButton", at = @At("HEAD"))
    private void nyan$creamKeys(long window, MouseInput input, int action, CallbackInfo ci) {
        Modules.CREAM_KEYS.input(-100 - input.button(), action);
    }
}
