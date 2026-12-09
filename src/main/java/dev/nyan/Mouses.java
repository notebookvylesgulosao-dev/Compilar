package dev.nyan;

import net.minecraft.client.MinecraftClient;

/** Posição do mouse em coordenadas escaladas da GUI (os eventos de clique da 1.21.11 são records sem nomes estáveis para x/y). */
public final class Mouses {
    private Mouses() {}

    public static double x(MinecraftClient mc) {
        var w = mc.getWindow();
        return mc.mouse.getX() * w.getScaledWidth() / Math.max(1, w.getWidth());
    }

    public static double y(MinecraftClient mc) {
        var w = mc.getWindow();
        return mc.mouse.getY() * w.getScaledHeight() / Math.max(1, w.getHeight());
    }
}
