package dev.gravador.mixin;

import dev.gravador.Recorder;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftClient.class)
abstract class MinecraftClientMixin {
    // Depois de tudo desenhado (inclusive notificações), antes de apresentar o quadro
    @Inject(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/util/Window;swapBuffers()V"))
    private void screenrecorder$capture(boolean tick, CallbackInfo ci) {
        Recorder.get().onFrame();
    }
}
