package dev.nyan.module;

import dev.nyan.Config;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Mostra a carga do ataque (cooldown vanilla da mão principal) e avisa quando o próximo golpe está pronto. */
public class AttackIndicatorModule extends HudModule {
    public AttackIndicatorModule() {
        super("attackindicator", "Attack Indicator", "Attack Indicator", 1, 470, 560);
        keybind = true;
        width = 60; height = 16;
        choice("style", "Estilo", "Style", 2, "Bar", "Text", "Both");
        number("ready", "Pronto em (%)", "Ready at (%)", 100, 70, 100, 5);
        choice("hide", "Ocultar se pronto", "Hide when ready", 0, "Off", "On");
        choice("color", "Cor (pronto)", "Ready color", 0, "Green", "Purple", "White");
    }

    @Override
    public void render(DrawContext c, MinecraftClient mc, int x, int y, boolean preview) {
        if (!preview && (mc.player == null || mc.player.isSpectator())) return;
        float charge = preview || mc.player == null ? 0.6f : mc.player.getAttackCooldownProgress(0f);
        boolean ready = charge >= get("ready") / 100f;
        if (ready && !preview && get("hide") == 1) return;
        int color = !ready ? 0xFFF59E0B : new int[]{0xFF22C55E, 0xFFA855F7, 0xFFFFFFFF}[get("color")];
        int style = get("style");
        if (style != 0) {
            String text = ready ? (Config.get().english ? "READY" : "PRONTO") : (int) (charge * 100) + "%";
            c.drawText(mc.textRenderer, text, x + (width - mc.textRenderer.getWidth(text)) / 2, y, color, true);
        }
        if (style != 1) {
            c.fill(x, y + 11, x + width, y + 15, 0x90201830);
            c.fill(x, y + 11, x + Math.round(width * Math.min(1f, charge)), y + 15, color);
        }
    }
}
