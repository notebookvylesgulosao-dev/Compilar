package dev.nyan.bot;

import dev.nyan.module.BotSettingsModule;
import dev.nyan.module.Modules;
import dev.nyan.nav.Navigator;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Converte a direção desejada (mundo) em entrada de movimento analógica, usando o yaw ATUAL no momento do
 * KeyboardInput.tick (câmera e movimento ficam sincronizados mesmo com a câmera ainda girando).
 * A direção passa antes pelo {@link Navigator} (desvio de obstáculos, degraus, bordas e recuperação de travamento).
 * Só pula para subir degraus/obstáculos ou para se soltar quando preso; nunca agacha.
 */
public final class MovementController {
    private final Navigator nav = new Navigator(true, 3);
    private float curF, curS;
    private int deadTicks;

    public void release() { curF = curS = 0; deadTicks = 0; nav.reset(); }

    /** END_CLIENT_TICK: sprint. */
    public void tick(SimulationState s) {
        ClientPlayerEntity p = s.self;
        if (s.move.sprint && nav.out.sprint && curF > 0.6f && !p.isUsingItem() && !p.isSneaking() && !p.horizontalCollision
                && p.getHungerManager().getFoodLevel() > 6) p.setSprinting(true);
    }

    /** Chamado pelo KeyboardInputMixin ao fim de Input.tick, a cada tick do jogador. */
    public void apply(Input in, ClientPlayerEntity p, SimulationState s) {
        Navigator.Out o = nav.steer(p, s.world, s.move.dir, s.move.sprint);
        Vec3d d = o.dir;
        double yaw = Math.toRadians(p.getYaw());
        float sin = (float) Math.sin(yaw), cos = (float) Math.cos(yaw);
        float tf = (float) (-d.x * sin + d.z * cos);   // componente "frente"
        float ts = (float) (d.x * cos + d.z * sin);    // componente "esquerda" (+)
        double ramp = BotSettingsModule.i("move_ramp_ms") * SkillTier.current().ramp;
        float k = ramp <= 0 || nav.recovering() ? 1f : (float) Math.min(1.0, 50.0 / ramp);
        curF += (tf - curF) * k;
        curS += (ts - curS) * k;
        BotInput.set(in, curF, curS, o.jump, false);

        // Diagnóstico: o bot quer andar mas a navegação não entregou nenhuma direção (avisa uma vez a cada 2 s parado)
        boolean wants = Math.hypot(s.move.dir.x, s.move.dir.z) > 0.2;
        boolean moving = Math.abs(curF) > 0.05f || Math.abs(curS) > 0.05f;
        if (wants && !moving) { if (++deadTicks % 40 == 0) Modules.NOTIFICATIONS.push("CPvP: movimento sem rota (parado há 2 s)"); }
        else deadTicks = 0;
    }
}
