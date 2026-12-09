package dev.nyan.mixin;

import dev.nyan.bot.CpvpBot;
import dev.nyan.spearmace.SpearMaceBot;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Detecta a ativação de Totem of Undying (status 35) de qualquer jogador. */
@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {
    private static final byte USE_TOTEM_OF_UNDYING = 35;

    @Inject(method = "onEntityStatus", at = @At("HEAD"))
    private void nyan$totem(EntityStatusS2CPacket packet, CallbackInfo ci) {
        var mc = MinecraftClient.getInstance();
        if (packet.getStatus() == USE_TOTEM_OF_UNDYING && mc.isOnThread() && mc.world != null) {
            CpvpBot.onTotemPop(packet.getEntity(mc.world));
            SpearMaceBot.onTotemPop(packet.getEntity(mc.world));
        }
    }
}
