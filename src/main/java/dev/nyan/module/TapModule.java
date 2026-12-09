package dev.nyan.module;

import dev.nyan.mixin.InputAccessor;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Base do W-Tap e do S-Tap. Após um golpe, espera 'delay' ticks e altera por 'duration' ticks a entrada de
 * movimento (a tecla física não é tocada, então nada fica "preso"). Só age enquanto o jogador segura W.
 */
public abstract class TapModule extends Module {
    private int delay, remaining;
    private boolean wasSprinting;

    protected TapModule(String id, String name, int defaultDuration) {
        super(id, name, name, 1);
        keybind = true;
        choice("targets", "Alvos", "Targets", 0, "Players", "Players+Hostile", "All");
        number("delay", "Atraso (ticks)", "Delay (ticks)", 0, 0, 10, 1);
        number("duration", "Duração (ticks)", "Duration (ticks)", defaultDuration, 1, 10, 1);
        number("chance", "Chance (%)", "Chance (%)", 100, 10, 100, 10);
        number("cooldown", "Cooldown mín. (%)", "Min cooldown (%)", 90, 0, 100, 10);
        choice("sprinting", "Só correndo", "Only sprinting", 1, "Off", "On");
        choice("resume", "Retomar sprint", "Resume sprint", 1, "Off", "On");
    }

    /** true = S-Tap (segura S); false = W-Tap (apenas solta W). */
    protected abstract boolean backwards();

    /** Chamado no golpe, com o estado de antes dele. Não rearma enquanto um toque está em andamento. */
    void arm(ClientPlayerEntity p, Entity target, boolean sprinting, float charge) {
        if (!enabled() || remaining > 0 || !CombatTargets.valid(p, target, get("targets"))) return;
        if (charge < get("cooldown") / 100f || (get("sprinting") == 1 && !sprinting)) return;
        if (ThreadLocalRandom.current().nextInt(100) >= get("chance")) return;
        delay = get("delay");
        remaining = get("duration");
        wasSprinting = sprinting;
    }

    void cancel() { remaining = 0; wasSprinting = false; }

    /** Fim de KeyboardInput.tick. @return true se alterou a entrada neste tick. */
    boolean apply(MinecraftClient mc, Input in) {
        if (remaining <= 0) return false;
        PlayerInput k = in.playerInput;
        if (!enabled() || mc.currentScreen != null || !k.forward() || k.backward()) { cancel(); return false; }
        if (delay > 0) { delay--; return false; }
        remaining--;
        float side = (k.left() ? 1 : 0) - (k.right() ? 1 : 0);
        float forward = backwards() ? -1 : 0;
        float length = (float) Math.sqrt(side * side + forward * forward);
        if (length > 0) { side /= length; forward /= length; }
        var acc = (InputAccessor) in;
        acc.nyan$setPlayerInput(new PlayerInput(false, backwards(), k.left(), k.right(), k.jump(), k.sneak(), false));
        acc.nyan$setMovementVector(new Vec2f(side, forward));
        return true;
    }

    /** Depois do toque, com W de volta, retoma o sprint se o golpe foi dado correndo. */
    void resume(ClientPlayerEntity p) {
        if (remaining == 0 && wasSprinting && p.input.playerInput.forward()) {
            if (enabled() && get("resume") == 1 && SprintRules.canSprint(p)) p.setSprinting(true);
            wasSprinting = false;
        }
    }
}
