package dev.nyan.mixin;

import dev.nyan.bot.CpvpBot;
import dev.nyan.module.AttackHooks;
import dev.nyan.spearmace.SpearMaceBot;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Aplica o movimento do CPvP Bot ou do Spear Mace Bot (só um ligado por vez) no fim de cada Input.tick, sincronizado com o yaw atual. */
@Mixin(KeyboardInput.class)
public class KeyboardInputMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void nyan$bot(CallbackInfo ci) {
        var mc = MinecraftClient.getInstance();
        Input self = (Input) (Object) this;
        boolean mine = mc.player != null && mc.player.input == self;
        if (mine && CpvpBot.controlling()) CpvpBot.MOVEMENT.apply(self, mc.player, CpvpBot.STATE);
        else if (mine && SpearMaceBot.controlling()) SpearMaceBot.MOVEMENT.apply(self, mc.player, SpearMaceBot.STATE);
        else { CpvpBot.MOVEMENT.release(); SpearMaceBot.MOVEMENT.release(); }
        // W-Tap / S-Tap: só sobre a entrada do próprio jogador, nunca por cima de um bot
        if (mine && !CpvpBot.controlling() && !SpearMaceBot.controlling()) {
            AttackHooks.applyTaps(self);
            AttackHooks.applyJump(self);
        } else if (mine) AttackHooks.cancelTaps();
    }
}
