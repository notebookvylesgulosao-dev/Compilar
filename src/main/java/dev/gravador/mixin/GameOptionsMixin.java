package dev.gravador.mixin;

import dev.gravador.Recorder;
import net.minecraft.client.option.GameOptions;
import net.minecraft.network.packet.c2s.common.SyncedClientOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameOptions.class)
abstract class GameOptionsMixin {
    // Distância desenhada. O limite imposto pelo servidor, se menor, continua valendo.
    @Inject(method = "getClampedViewDistance", at = @At("HEAD"), cancellable = true)
    private void screenrecorder$viewDistance(CallbackInfoReturnable<Integer> cir) {
        Recorder recorder = Recorder.get();
        if (!recorder.isRecording()) return;
        int server = ((GameOptionsAccessor) this).screenrecorder$serverViewDistance();
        int wanted = recorder.renderDistance();
        cir.setReturnValue(server > 0 ? Math.min(wanted, server) : wanted);
    }

    // Distância pedida ao servidor
    @Inject(method = "getSyncedOptions", at = @At("RETURN"), cancellable = true)
    private void screenrecorder$synced(CallbackInfoReturnable<SyncedClientOptions> cir) {
        Recorder recorder = Recorder.get();
        if (!recorder.isRecording()) return;
        SyncedClientOptions o = cir.getReturnValue();
        cir.setReturnValue(new SyncedClientOptions(o.language(), recorder.renderDistance(), o.chatVisibility(),
                o.chatColorsEnabled(), o.playerModelParts(), o.mainArm(), o.filtersText(), o.allowsServerListing()));
    }
}
