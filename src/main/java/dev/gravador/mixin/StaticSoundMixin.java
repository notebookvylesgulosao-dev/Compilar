package dev.gravador.mixin;

import dev.gravador.audio.SoundRegistry;
import net.minecraft.client.sound.StaticSound;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.util.OptionalInt;

@Mixin(StaticSound.class)
abstract class StaticSoundMixin {
    @Shadow private ByteBuffer sample;
    @Shadow @Final private AudioFormat format;
    @Unique private Object screenrecorder$pcm;

    @Inject(method = "getStreamBufferPointer", at = @At("HEAD"))
    private void screenrecorder$copy(CallbackInfoReturnable<OptionalInt> cir) {
        if (sample != null && screenrecorder$pcm == null) screenrecorder$pcm = SoundRegistry.copy(sample, format);
    }

    @Inject(method = "getStreamBufferPointer", at = @At("RETURN"))
    private void screenrecorder$register(CallbackInfoReturnable<OptionalInt> cir) {
        if (screenrecorder$pcm != null) {
            cir.getReturnValue().ifPresent(id -> SoundRegistry.buffer(id, screenrecorder$pcm));
        }
    }

    @Inject(method = "takeStreamBufferPointer", at = @At("RETURN"))
    private void screenrecorder$queued(CallbackInfoReturnable<OptionalInt> cir) {
        cir.getReturnValue().ifPresent(SoundRegistry::queued);
    }
}
