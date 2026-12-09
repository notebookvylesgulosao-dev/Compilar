package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.Util;

/**
 * Conta acertos corpo a corpo seguidos, confirmados pelo servidor. Zera ao levar dano de outra entidade,
 * ao passar o tempo limite sem acertar, ao morrer/trocar de mundo e (opcional) ao mudar de alvo.
 */
public class ComboCounterModule extends HudModule {
    private int combo;
    private long lastHit;
    private Entity target, owner;

    public ComboCounterModule() {
        super("combo", "Combo Counter", "Combo Counter", 1, 470, 620);
        keybind = true;
        width = 70;
        number("timeout", "Expira em (s)", "Expires in (s)", 3, 1, 10, 1);
        choice("taken", "Zerar ao levar hit", "Reset when hit", 1, "Off", "On");
        choice("same", "Zerar ao mudar alvo", "Reset on new target", 1, "Off", "On");
        choice("zero", "Mostrar zero", "Show zero", 0, "Off", "On");
    }

    private boolean expired() { return Util.getMeasuringTimeMs() - lastHit > get("timeout") * 1000L; }

    private void reset() { combo = 0; target = null; }

    @Override
    public void toggle() { super.toggle(); reset(); }

    @Override
    public void tick(MinecraftClient mc) {
        if (mc.player != owner || (mc.player != null && !mc.player.isAlive())) { reset(); owner = mc.player; }
        else if (combo > 0 && expired()) reset();
    }

    public void onDamaged(Entity victim, DamageSource source) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!enabled() || mc.player == null) return;
        if (victim == mc.player) {
            if (get("taken") == 1 && source.getAttacker() != null && source.getAttacker() != mc.player) reset();
            return;
        }
        if (source.getAttacker() != mc.player || source.getSource() != mc.player) return;
        if (!(victim instanceof LivingEntity) || victim instanceof ArmorStandEntity) return;
        long now = Util.getMeasuringTimeMs();
        if (combo > 0 && now - lastHit < 50) return;      // dano em área do mesmo golpe
        if (expired() || (get("same") == 1 && victim != target)) combo = 0;
        owner = mc.player;
        target = victim;
        lastHit = now;
        combo++;
    }

    @Override
    public void render(DrawContext c, MinecraftClient mc, int x, int y, boolean preview) {
        int shown = preview && combo == 0 ? 3 : combo;
        if (shown == 0 && get("zero") == 0) return;
        String text = "Combo: " + shown;
        width = mc.textRenderer.getWidth(text) + 8;
        label(c, mc, text, x, y);
    }
}
