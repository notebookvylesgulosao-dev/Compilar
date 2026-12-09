package dev.nyan.mixin;

import net.minecraft.client.gui.screen.ingame.HandledScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Origem (x, y) da janela do inventário na tela, para converter a posição de um slot em posição de cursor. */
@Mixin(HandledScreen.class)
public interface HandledScreenAccessor {
    @Accessor("focusedSlot") net.minecraft.screen.slot.Slot nyan$getFocusedSlot();
    @Accessor("x") int nyan$getX();
    @Accessor("y") int nyan$getY();
}
