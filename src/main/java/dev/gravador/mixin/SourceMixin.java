package dev.gravador.mixin;

import dev.gravador.audio.SoundRegistry;
import net.minecraft.client.sound.Source;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Source.class)
abstract class SourceMixin {
    @Shadow @Final private int pointer;

    @Inject(method = "play", at = @At("HEAD"))
    private void screenrecorder$play(CallbackInfo ci) {
        SoundRegistry.played(pointer);
    }

    @Inject(method = "stop", at = @At("HEAD"))
    private void screenrecorder$stop(CallbackInfo ci) {
        SoundRegistry.stopped(pointer);
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void screenrecorder$close(CallbackInfo ci) {
        SoundRegistry.closed(pointer);
    }

    @Inject(method = "read", at = @At("HEAD"))
    private void screenrecorder$readStart(int count, CallbackInfo ci) {
        SoundRegistry.reading(pointer);
    }

    @Inject(method = "read", at = @At("RETURN"))
    private void screenrecorder$readEnd(int count, CallbackInfo ci) {
        SoundRegistry.reading(null);
    }

    @Inject(method = "removeProcessedBuffers", at = @At("RETURN"))
    private void screenrecorder$unqueue(CallbackInfoReturnable<Integer> cir) {
        SoundRegistry.unqueued(pointer, cir.getReturnValue());
    }
}
