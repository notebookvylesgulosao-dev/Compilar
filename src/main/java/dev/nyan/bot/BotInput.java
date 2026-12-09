package dev.nyan.bot;

import dev.nyan.mixin.InputAccessor;
import net.minecraft.client.input.Input;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;

/** Escreve a entrada analógica dos bots no Input da 1.21.11. */
public final class BotInput {
    private BotInput() {}

    /** @param forward  + para frente  @param sideways + para a esquerda (mesma convenção do vanilla) */
    public static void set(Input in, float forward, float sideways, boolean jump, boolean sprint) {
        float len = (float) Math.hypot(forward, sideways);
        if (len > 1f) { forward /= len; sideways /= len; }      // diagonal nunca passa de 1 (sem velocidade extra)
        var acc = (InputAccessor) in;
        acc.nyan$setPlayerInput(new PlayerInput(forward > 0.1f, forward < -0.1f, sideways > 0.1f, sideways < -0.1f, jump, false, sprint));
        acc.nyan$setMovementVector(new Vec2f(sideways, forward));
    }
}
