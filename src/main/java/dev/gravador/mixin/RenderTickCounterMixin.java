package dev.gravador.mixin;

import dev.gravador.Clock;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * O tempo que o jogo usa para calcular ticks e interpolação passa a vir do relógio do gravador.
 * O valor não depende do argumento recebido, então é seguro que os dois métodos sejam alterados.
 */
@Mixin(RenderTickCounter.Dynamic.class)
abstract class RenderTickCounterMixin {
    @ModifyVariable(method = "beginRenderTick(JZ)I", at = @At("HEAD"), argsOnly = true)
    private long screenrecorder$clockTick(long timeMillis) {
        return Clock.millis(timeMillis);
    }

    @ModifyVariable(method = "beginRenderTick(J)I", at = @At("HEAD"), argsOnly = true)
    private long screenrecorder$clock(long timeMillis) {
        return Clock.millis(timeMillis);
    }

    @ModifyVariable(method = "setTimeMillis(J)V", at = @At("HEAD"), argsOnly = true)
    private long screenrecorder$clockSet(long timeMillis) {
        return Clock.millis(timeMillis);
    }
}
