package dev.nyan.mixin;

import net.minecraft.client.Mouse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Permite avisar o Mouse do jogo quando o cursor é movido por código (para hover/tooltips ficarem corretos). */
@Mixin(Mouse.class)
public interface MouseAccessor {
    @Invoker("onCursorPos") void nyan$onCursorPos(long window, double x, double y);
}
