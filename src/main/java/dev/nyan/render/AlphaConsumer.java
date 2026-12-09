package dev.nyan.render;

import net.minecraft.client.render.VertexConsumer;

/** Repassa os vértices multiplicando o alpha (água mais transparente). */
public record AlphaConsumer(VertexConsumer out, float alpha) implements VertexConsumer {
    public VertexConsumer vertex(float x, float y, float z) { out.vertex(x, y, z); return this; }
    public VertexConsumer color(int r, int g, int b, int a) { out.color(r, g, b, (int) (a * alpha)); return this; }
    public VertexConsumer color(int argb) { return color(argb >> 16 & 255, argb >> 8 & 255, argb & 255, argb >>> 24); }
    public VertexConsumer texture(float u, float v) { out.texture(u, v); return this; }
    public VertexConsumer overlay(int u, int v) { out.overlay(u, v); return this; }
    public VertexConsumer light(int u, int v) { out.light(u, v); return this; }
    public VertexConsumer normal(float x, float y, float z) { out.normal(x, y, z); return this; }
    public VertexConsumer lineWidth(float width) { out.lineWidth(width); return this; }
}
