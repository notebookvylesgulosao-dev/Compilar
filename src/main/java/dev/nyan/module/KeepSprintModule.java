package dev.nyan.module;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Quando o ataque vanilla interrompe o sprint (e reduz a velocidade horizontal para 60%), restaura o sprint e a
 * velocidade escolhida, desde que as condições normais de corrida continuem valendo.
 */
public class KeepSprintModule extends Module {
    private boolean wasSprinting;
    private Vec3d velocity = Vec3d.ZERO;

    public KeepSprintModule() {
        super("keepsprint", "Keep Sprint", "Keep Sprint", 1);
        keybind = true;
        number("speed", "Velocidade mantida (%)", "Speed kept (%)", 100, 60, 100, 5);
        choice("ground", "Só no chão", "Ground only", 0, "Off", "On");
    }

    void before(ClientPlayerEntity p) {
        wasSprinting = p.isSprinting();
        velocity = p.getVelocity();
    }

    void after(ClientPlayerEntity p) {
        if (!enabled() || !wasSprinting || p.isSprinting()) return;      // o golpe não tirou o sprint
        if (!SprintRules.canSprint(p) || (get("ground") == 1 && !p.isOnGround())) return;
        double k = get("speed") / 100.0;
        p.setVelocity(velocity.x * k, p.getVelocity().y, velocity.z * k);
        p.setSprinting(true);
    }
}
