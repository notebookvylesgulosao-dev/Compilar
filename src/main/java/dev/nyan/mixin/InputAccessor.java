package dev.nyan.mixin;

import net.minecraft.client.input.Input;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Acesso de escrita à entrada do jogador (1.21.11: PlayerInput + vetor de movimento). */
@Mixin(Input.class)
public interface InputAccessor {
    @Accessor("playerInput") void nyan$setPlayerInput(PlayerInput value);
    @Accessor("movementVector") void nyan$setMovementVector(Vec2f value);
}
