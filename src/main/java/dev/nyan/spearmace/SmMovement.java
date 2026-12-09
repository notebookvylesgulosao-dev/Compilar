package dev.nyan.spearmace;

import dev.nyan.bot.BotInput;
import dev.nyan.nav.Navigator;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Converte a direção desejada (mundo) em entrada analógica usando o yaw atual. A direção passa antes pelo
 * {@link Navigator} (desvio, degraus, bordas, recuperação de travamento). Este bot pula (pulo do cérebro OU do
 * Navigator); nunca agacha.
 */
public final class SmMovement {
    private final Navigator nav = new Navigator(true, 4);
    private float curF, curS;

    public void release() { curF = curS = 0; nav.reset(); }

    /** END_CLIENT_TICK: sprint constante. */
    public void tick(SmState s) {
        ClientPlayerEntity p = s.self;
        if (s.move.sprint && nav.out.sprint && curF > 0.5f && !p.isUsingItem() && !p.isSneaking() && !p.horizontalCollision
                && p.getHungerManager().getFoodLevel() > 6) p.setSprinting(true);
    }

    /** Fim de Input.tick (KeyboardInputMixin). */
    public void apply(Input in, ClientPlayerEntity p, SmState s) {
        Navigator.Out o = nav.steer(p, s.world, s.move.dir, s.move.sprint);
        Vec3d d = o.dir;
        double yaw = Math.toRadians(p.getYaw());
        float sin = (float) Math.sin(yaw), cos = (float) Math.cos(yaw);
        float tf = (float) (-d.x * sin + d.z * cos);
        float ts = (float) (d.x * cos + d.z * sin);
        float k = nav.recovering() ? 1f : 0.6f;
        curF += (tf - curF) * k;
        curS += (ts - curS) * k;
        BotInput.set(in, curF, curS, s.move.jump || o.jump, false);
    }
}
