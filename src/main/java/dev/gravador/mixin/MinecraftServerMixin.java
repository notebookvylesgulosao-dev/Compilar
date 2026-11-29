package dev.gravador.mixin;

import dev.gravador.Clock;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * O servidor integrado (mundo de um jogador) segue o mesmo relógio do jogo: assim os 20 ticks
 * por segundo do mundo acompanham os quadros gravados, e mobs e blocos não correm à frente do vídeo.
 */
@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
    @Redirect(method = {"runServer", "shouldKeepTicking", "tick", "runTasksTillTickEnd",
            "startTickMetrics", "endTickMetrics"},
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Util;getMeasuringTimeNano()J"),
            require = 0)
    private long screenrecorder$clock() {
        return Clock.serverNanos(((MinecraftServer) (Object) this).isRunning());
    }
}
