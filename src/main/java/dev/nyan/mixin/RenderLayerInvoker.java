package dev.nyan.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;

@Mixin(RenderLayer.class)
public interface RenderLayerInvoker {
    @Invoker("of")
    static RenderLayer nyan$of(String name, RenderSetup setup) { throw new AssertionError(); }
}
