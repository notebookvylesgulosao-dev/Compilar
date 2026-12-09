package dev.nyan.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.nyan.render.Render;
import net.minecraft.client.world.ClientWorld;

@Mixin(ClientWorld.class)
public class ClientWorldMixin {
    @ModifyVariable(method = "setTime(JJZ)V", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private long nyan$time(long timeOfDay) { return Render.TIME.enabled() ? Render.TIME.time() : timeOfDay; }

    @ModifyVariable(method = "setTime(JJZ)V", at = @At("HEAD"), argsOnly = true)
    private boolean nyan$freeze(boolean tickDayTime) { return !Render.TIME.enabled() && tickDayTime; }
}
