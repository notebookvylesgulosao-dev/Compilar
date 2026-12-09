package dev.nyan.module;

import dev.nyan.bot.CpvpBot;
import dev.nyan.bot.Spears;
import dev.nyan.spearmace.SpearMaceBot;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.Util;
import net.minecraft.util.hit.EntityHitResult;

/**
 * Ataca sozinho quando uma entidade válida está sob a mira. Usa o alvo de mira do próprio jogo (alcance e blocos
 * no caminho já considerados) e só bate com o cooldown de ataque carregado (padrão vanilla: 100%).
 */
public class TriggerBotModule extends Module {
    private Entity aimed;
    private long aimedSince;

    public TriggerBotModule() {
        super("triggerbot", "Trigger Bot", "Trigger Bot", 1);
        keybind = true;
        choice("targets", "Alvos", "Targets", 0, "Players", "Players+Hostile", "All");
        number("cooldown", "Cooldown mín. (%)", "Min cooldown (%)", 100, 70, 100, 5);
        number("delay_ms", "Atraso (ms)", "Delay (ms)", 0, 0, 300, 10);
        choice("weapon", "Só com arma", "Weapon only", 0, "Off", "On");
    }

    private static boolean isWeapon(ItemStack st) {
        return Spears.isMelee(st) || st.isIn(ItemTags.AXES) || st.isOf(Items.MACE) || st.isOf(Items.TRIDENT);
    }

    @Override
    public void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null || mc.currentScreen != null || !p.isAlive() || p.isSpectator()
                || CpvpBot.controlling() || SpearMaceBot.controlling()) { aimed = null; return; }
        if (!(mc.crosshairTarget instanceof EntityHitResult hit) || !CombatTargets.valid(p, hit.getEntity(), get("targets"))) {
            aimed = null;
            return;
        }
        Entity e = hit.getEntity();
        long now = Util.getMeasuringTimeMs();
        if (e != aimed) { aimed = e; aimedSince = now; }
        if (p.isUsingItem()) return;
        if (get("weapon") == 1 && !isWeapon(p.getMainHandStack())) return;
        if (now - aimedSince < get("delay_ms")) return;
        if (p.getAttackCooldownProgress(0.5f) < get("cooldown") / 100f) return;
        Spears.attack(mc, p, e);          // mesmo caminho dos bots: Spear usa o ataque perfurante
        p.swingHand(Hand.MAIN_HAND);
    }
}
