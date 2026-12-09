package dev.nyan.module;

import dev.nyan.bot.CpvpBot;
import dev.nyan.spearmace.SpearMaceBot;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.entity.Entity;

/** Ponto único de ligação dos mixins com Criticals, Keep Sprint, W-Tap e S-Tap (golpes manuais e do Trigger Bot). */
public final class AttackHooks {
    private static boolean active, sprinting;
    private static float charge;

    private AttackHooks() {}

    private static boolean botControlling() { return CpvpBot.controlling() || SpearMaceBot.controlling(); }

    public static void beforeAttack(Entity target) {
        MinecraftClient mc = MinecraftClient.getInstance();
        var p = mc.player;
        active = p != null && mc.world != null && !p.isSpectator() && !botControlling();
        if (!active) return;
        sprinting = p.isSprinting();
        charge = p.getAttackCooldownProgress(0.5f);
        Modules.KEEP_SPRINT.before(p);
        Modules.CRITICALS.before(mc, p, target);
    }

    public static void afterAttack(Entity target) {
        var p = MinecraftClient.getInstance().player;
        if (!active || p == null) return;
        active = false;
        Modules.KEEP_SPRINT.after(p);
        Modules.CRITICALS.after(p);
        Modules.S_TAP.arm(p, target, sprinting, charge);
        Modules.W_TAP.arm(p, target, sprinting, charge);
    }

    /** Fim de KeyboardInput.tick, quando nenhum bot controla. S-Tap tem prioridade sobre W-Tap. */
    public static void applyTaps(Input in) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (Modules.S_TAP.apply(mc, in)) { Modules.W_TAP.cancel(); return; }
        if (!Modules.W_TAP.apply(mc, in)) {
            Modules.S_TAP.resume(mc.player);
            Modules.W_TAP.resume(mc.player);
        }
    }

    /** Pulo do Spear Swap, aplicado depois dos taps. */
    public static void applyJump(Input in) { Modules.SPEAR_SWAP.applyJump(in); }

    public static void cancelTaps() {
        Modules.S_TAP.cancel();
        Modules.W_TAP.cancel();
    }
}
