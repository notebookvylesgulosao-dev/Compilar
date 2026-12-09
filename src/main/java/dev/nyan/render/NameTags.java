package dev.nyan.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Vec3d;

/** Name tags 2D (projetadas na tela), visíveis através de paredes. A tag vanilla dos jogadores é ocultada. */
public class NameTags extends RenderModule {
    /** Atualizados a cada frame (Lines e GameRendererMixin). */
    public Vec3d camera;
    public float fov = 70;

    public NameTags() {
        super("nametags", "Name Tags");
        onOff("health", "Vida", "Health", true);
        onOff("distance", "Distância", "Distance", true);
        onOff("item", "Item na mão", "Held item", true);
        color("color", "Cor", "Color", 1);
        number("scale", "Tamanho (%)", "Size (%)", 100, 50, 200, 10);
        number("range", "Alcance (blocos)", "Range (blocks)", 128, 16, 256, 16);
        onOff("background", "Fundo", "Background", true);
    }

    public void draw(DrawContext c, MinecraftClient mc) {
        if (!enabled() || camera == null || mc.world == null || mc.player == null) return;
        var cam = mc.gameRenderer.getCamera();
        float tick = mc.getRenderTickCounter().getTickProgress(false);
        Vec3d forward = Vec3d.fromPolar(cam.getPitch(), cam.getYaw());
        double yaw = Math.toRadians(cam.getYaw());
        Vec3d right = new Vec3d(-Math.cos(yaw), 0, -Math.sin(yaw)), up = right.crossProduct(forward);
        double focal = c.getScaledWindowHeight() / 2.0 / Math.tan(Math.toRadians(fov) / 2);
        for (PlayerEntity p : mc.world.getPlayers()) {
            if (p == mc.player || !p.isAlive()) continue;
            Vec3d d = p.getLerpedPos(tick).add(0, p.getHeight() + 0.4, 0).subtract(camera);
            double depth = d.dotProduct(forward), distance = d.length();
            if (depth < 0.1 || distance > value("range")) continue;
            float x = (float) (c.getScaledWindowWidth() / 2.0 + d.dotProduct(right) * focal / depth);
            float y = (float) (c.getScaledWindowHeight() / 2.0 - d.dotProduct(up) * focal / depth);
            StringBuilder text = new StringBuilder(p.getName().getString());
            if (is("health")) text.append("  ").append(Math.round(p.getHealth() + p.getAbsorptionAmount())).append(" HP");
            if (is("distance")) text.append("  ").append(Math.round(distance)).append("m");
            if (is("item") && !p.getMainHandStack().isEmpty()) text.append("  [").append(p.getMainHandStack().getName().getString()).append("]");
            String s = text.toString();
            int w = mc.textRenderer.getWidth(s);
            float scale = value("scale") / 100f;
            c.getMatrices().pushMatrix();
            c.getMatrices().translate(x, y);
            c.getMatrices().scale(scale, scale);
            if (is("background")) c.fill(-w / 2 - 3, -11, w / 2 + 3, 1, 0x90201830);
            c.drawText(mc.textRenderer, s, -w / 2, -9, argb("color"), true);
            c.getMatrices().popMatrix();
        }
    }
}
