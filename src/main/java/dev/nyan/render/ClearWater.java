package dev.nyan.render;

import net.minecraft.client.MinecraftClient;

public class ClearWater extends RenderModule {
    /** Lido pelas threads que montam os chunks. */
    public volatile int alpha = 100;

    public ClearWater() {
        super("clearwater", "Clear Water");
        onOff("fog", "Sem neblina", "No water fog", true);
        onOff("overlay", "Sem filtro na tela", "No overlay", true);
        number("opacity", "Opacidade água (%)", "Water opacity (%)", 60, 20, 100, 10);
    }
    @Override public void always(MinecraftClient mc) {
        int wanted = enabled() ? value("opacity") : 100;
        if (wanted == alpha) return;
        alpha = wanted;
        if (mc.world != null) mc.worldRenderer.reload();
    }
}
