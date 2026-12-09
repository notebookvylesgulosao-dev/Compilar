package dev.nyan.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import dev.nyan.mixin.RenderLayerInvoker;
import dev.nyan.mixin.RenderPipelinesAccessor;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShapes;

/** Linhas sem teste de profundidade (visíveis através de paredes) para os ESPs. */
public final class Lines {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder(RenderPipelinesAccessor.nyan$lines())
            .withLocation(Identifier.of("nyanclient", "pipeline/esp_lines"))
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).build();
    private static final RenderLayer LAYER = RenderLayerInvoker.nyan$of("nyan_esp_lines", RenderSetup.builder(PIPELINE).build());

    public static void render(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.world == null || mc.player == null) return;
        if (!RenderCtx.ready(ctx)) return;   // contexto ainda nao preparado neste frame (ex.: primeiro frame no mundo)
        Vec3d cam = ctx.worldState().cameraRenderState.pos;
        Render.NAME_TAGS.camera = cam;
        if (!Render.PLAYER_ESP.enabled() && !Render.MOB_ESP.enabled() && !Render.STORAGE_ESP.enabled()) return;
        VertexConsumer buffer = ctx.consumers().getBuffer(LAYER);
        Lines out = new Lines(ctx, buffer, cam);
        Render.PLAYER_ESP.draw(mc, out);
        Render.MOB_ESP.draw(mc, out);
        Render.STORAGE_ESP.draw(mc, out);
        if (ctx.consumers() instanceof VertexConsumerProvider.Immediate immediate) immediate.draw(LAYER);
    }

    private final WorldRenderContext ctx;
    private final VertexConsumer buffer;
    public final Vec3d cam;
    private final Vec3d start;

    private Lines(WorldRenderContext ctx, VertexConsumer buffer, Vec3d cam) {
        this.ctx = ctx; this.buffer = buffer; this.cam = cam;
        var camera = MinecraftClient.getInstance().gameRenderer.getCamera();
        start = Vec3d.fromPolar(camera.getPitch(), camera.getYaw());   // centro da tela, relativo à câmera
    }

    public void box(Box box, int color, int width) {
        VertexRendering.drawOutline(ctx.matrices(), buffer, VoxelShapes.cuboid(box), -cam.x, -cam.y, -cam.z, color, width);
    }

    public void tracer(Vec3d target, int color, int width) {
        Vec3d end = target.subtract(cam), n = end.subtract(start).normalize();
        vertex(start, n, color, width);
        vertex(end, n, color, width);
    }

    private void vertex(Vec3d p, Vec3d n, int color, int width) {
        var entry = ctx.matrices().peek();
        buffer.vertex(entry, (float) p.x, (float) p.y, (float) p.z).color(color)
                .normal(entry, (float) n.x, (float) n.y, (float) n.z).lineWidth(width);
    }
}
