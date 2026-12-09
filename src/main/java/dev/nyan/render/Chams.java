package dev.nyan.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import dev.nyan.mixin.RenderLayerInvoker;
import dev.nyan.mixin.RenderPipelinesAccessor;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.util.Identifier;
import java.util.HashMap;
import java.util.Map;

/** Camada de entidade sem teste de profundidade, uma por textura. */
public final class Chams {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelinesAccessor.nyan$entity())
            .withLocation(Identifier.of("nyanclient", "pipeline/chams"))
            .withShaderDefine("ALPHA_CUTOUT", 0.1F).withSampler("Sampler1")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).build();
    private static final Map<Identifier, RenderLayer> CACHE = new HashMap<>();

    public static RenderLayer layer(Identifier texture) {
        return CACHE.computeIfAbsent(texture, t -> RenderLayerInvoker.nyan$of("nyan_chams",
                RenderSetup.builder(PIPELINE).texture("Sampler0", t).useLightmap().useOverlay().build()));
    }
}
