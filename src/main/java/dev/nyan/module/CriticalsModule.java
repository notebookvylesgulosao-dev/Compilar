package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;

/**
 * BLATANT. Antes do pacote de ataque, envia ao servidor um micro-salto (sobe e volta, sem tocar o chão), o que
 * satisfaz a condição de queda do crítico vanilla. O servidor também recusa crítico durante o sprint, então
 * (opcional) o sprint é pausado no servidor só durante o golpe. Não age no ataque perfurante das Spears.
 */
public class CriticalsModule extends Module {
    private boolean resumeSprint;

    public CriticalsModule() {
        super("criticals", "Criticals", "Criticals", 1);
        keybind = true;
        blatant = true;
        choice("targets", "Alvos", "Targets", 2, "Players", "Players+Hostile", "All");
        number("height", "Altura (cm de bloco)", "Height (block cm)", 6, 2, 20, 1);
        number("cooldown", "Cooldown mín. (%)", "Min cooldown (%)", 95, 95, 100, 5);
        choice("sprint", "Pausar sprint", "Pause sprint", 1, "Off", "On");
    }

    /** HEAD de attackEntity: ainda antes do pacote de ataque. */
    void before(MinecraftClient mc, ClientPlayerEntity p, Entity target) {
        resumeSprint = false;
        if (!enabled() || !(target instanceof LivingEntity) || !CombatTargets.valid(p, target, get("targets"))) return;
        if (!p.isOnGround() || p.isClimbing() || p.isTouchingWater() || p.isInLava() || p.hasVehicle() || p.isGliding()
                || p.getAbilities().flying || p.hasStatusEffect(StatusEffects.BLINDNESS)) return;
        if (p.getAttackCooldownProgress(0.5f) < get("cooldown") / 100f) return;
        boolean sprinting = p.isSprinting();
        if (sprinting && get("sprint") == 0) return;                 // o servidor não daria crítico
        double h = get("height") / 100.0;
        if (!mc.world.isSpaceEmpty(p, p.getBoundingBox().offset(0, h, 0))) return;   // teto baixo
        if (sprinting) {
            p.networkHandler.sendPacket(new ClientCommandC2SPacket(p, ClientCommandC2SPacket.Mode.STOP_SPRINTING));
            resumeSprint = true;
        }
        double x = p.getX(), y = p.getY(), z = p.getZ();
        p.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(x, y + h, z, false, p.horizontalCollision));
        p.networkHandler.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(x, y, z, false, p.horizontalCollision));
    }

    /** RETURN de attackEntity (depois do Keep Sprint): devolve o sprint ao servidor se o cliente ainda corre. */
    void after(ClientPlayerEntity p) {
        if (resumeSprint && p.isSprinting())
            p.networkHandler.sendPacket(new ClientCommandC2SPacket(p, ClientCommandC2SPacket.Mode.START_SPRINTING));
        resumeSprint = false;
    }
}
