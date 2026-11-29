package dev.gravador.mixin;

import dev.gravador.Recorder;
import net.minecraft.server.integrated.IntegratedServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(IntegratedServer.class)
abstract class IntegratedServerMixin {
    // Um jogador: o primeiro Math.max de tick() define a distância de visão do servidor
    @Redirect(method = "tick", at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(II)I", ordinal = 0))
    private int screenrecorder$viewDistance(int minimum, int configured) {
        Recorder recorder = Recorder.get();
        return Math.max(minimum, recorder.isRecording() ? recorder.renderDistance() : configured);
    }
}
