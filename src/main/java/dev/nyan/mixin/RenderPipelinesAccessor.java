package dev.nyan.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import net.minecraft.client.gl.RenderPipelines;
import com.mojang.blaze3d.pipeline.RenderPipeline;

@Mixin(RenderPipelines.class)
public interface RenderPipelinesAccessor {
    @Accessor("RENDERTYPE_LINES_SNIPPET")
    static RenderPipeline.Snippet nyan$lines() { throw new AssertionError(); }
    @Accessor("ENTITY_SNIPPET")
    static RenderPipeline.Snippet nyan$entity() { throw new AssertionError(); }
}
