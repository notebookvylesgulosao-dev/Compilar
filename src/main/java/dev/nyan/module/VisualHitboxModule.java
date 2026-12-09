package dev.nyan.module;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexRendering;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShapes;

/**
 * Desenha o contorno das hitboxes reais (Entity#getBoundingBox, interpolada entre ticks). Só visual: nenhuma hitbox
 * é alterada e nada é enviado ao servidor. Desenhado em WorldRenderEvents.BEFORE_TRANSLUCENT (ver NyanClient).
 */
public class VisualHitboxModule extends Module {
    private static final int[] COLORS = {0xFFA855F7, 0xFFFFFFFF, 0xFF22C55E, 0xFFEF4444, 0xFF22D3EE};

    public VisualHitboxModule() {
        super("hitbox", "Visual Hitbox", "Visual Hitbox", 1);
        keybind = true;
        choice("targets", "Entidades", "Entities", 0, "Players", "Living", "All");
        number("distance", "Distância (blocos)", "Distance (blocks)", 48, 8, 128, 8);
        choice("color", "Cor", "Color", 0, "Purple", "White", "Green", "Red", "Cyan");
        number("width", "Espessura", "Width", 2, 1, 5, 1);
        choice("margin", "Margem de mira", "Targeting margin", 0, "Off", "On");
        choice("self", "Eu (3a pessoa)", "Self (3rd person)", 0, "Off", "On");
    }

    private boolean shows(Entity e) {
        return switch (get("targets")) {
            case 0 -> e instanceof PlayerEntity;
            case 1 -> e instanceof LivingEntity;
            default -> true;
        };
    }

    public void render(WorldRenderContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!enabled() || mc.world == null || mc.player == null) return;
        if (!dev.nyan.render.RenderCtx.ready(ctx)) return;   // contexto ainda nao preparado neste frame
        Vec3d cam = ctx.worldState().cameraRenderState.pos;
        float tick = mc.getRenderTickCounter().getTickProgress(false);
        boolean first = mc.options.getPerspective().isFirstPerson();
        double max = get("distance");
        int color = COLORS[get("color")], width = get("width");
        boolean margin = get("margin") == 1, self = get("self") == 1 && !first;
        VertexConsumer lines = ctx.consumers().getBuffer(RenderLayers.lines());
        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player ? !self : !shows(e)) continue;
            Box box = e.getBoundingBox().offset(e.getLerpedPos(tick).subtract(e.getEntityPos()));
            if (margin) box = box.expand(e.getTargetingMargin());
            if (box.getCenter().distanceTo(cam) > max) continue;
            VertexRendering.drawOutline(ctx.matrices(), lines, VoxelShapes.cuboid(box), -cam.x, -cam.y, -cam.z, color, width);
        }
    }
}
