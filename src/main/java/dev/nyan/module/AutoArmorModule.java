package dev.nyan.module;

import dev.nyan.bot.CpvpBot;
import dev.nyan.bot.Loadout;
import dev.nyan.spearmace.SpearMaceBot;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import java.util.ArrayDeque;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.component.type.ItemEnchantmentsComponent;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Util;

/**
 * Analisa hotbar + inventário e equipa a melhor peça de cada slot de armadura. Nota = armadura + 0,5 x resistência
 * (toughness) + 2 x resistência a knockback + encantamentos de proteção, ajustada pela durabilidade restante.
 * Elytra nunca é equipada e, se estiver vestida, o peitoral não é trocado. Peças com Maldição de Vinculação
 * não são equipadas nem removidas. Troca por cliques de inventário (pegar, colocar, devolver), um por intervalo.
 */
public class AutoArmorModule extends Module {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private final ArrayDeque<Integer> clicks = new ArrayDeque<>();   // ids de slot do ScreenHandler, em ordem
    private long nextAt;

    public AutoArmorModule() {
        super("autoarmor", "Auto Armor", "Auto Armor", 1);
        keybind = true;
        number("delay_ms", "Intervalo (ms)", "Delay (ms)", 150, 0, 1000, 10);
        choice("when", "Quando", "When", 0, "Inventário aberto", "Sempre");
        choice("replace", "Trocar peças", "Replace pieces", 1, "Só vazios", "Melhores");
        number("min_dur", "Durab. mín. (%)", "Min durability (%)", 10, 0, 90, 5);
    }

    private static boolean has(ItemStack st, net.minecraft.registry.RegistryKey<Enchantment> key) {
        for (Object2IntMap.Entry<RegistryEntry<Enchantment>> e : EnchantmentHelper.getEnchantments(st).getEnchantmentEntries())
            if (e.getKey().matchesKey(key)) return true;
        return false;
    }

    private static double remaining(ItemStack st) {
        return st.isDamageable() ? 1.0 - (double) st.getDamage() / st.getMaxDamage() : 1.0;
    }

    /** Nota de defesa da peça no slot; 0 se não protege. */
    static double score(ItemStack st, EquipmentSlot slot) {
        if (st.isEmpty()) return 0;
        double[] base = {0};
        st.applyAttributeModifiers(slot, (attr, mod) -> {
            if (mod.operation() != EntityAttributeModifier.Operation.ADD_VALUE) return;
            if (attr.value() == EntityAttributes.ARMOR.value()) base[0] += mod.value();
            else if (attr.value() == EntityAttributes.ARMOR_TOUGHNESS.value()) base[0] += mod.value() * 0.5;
            else if (attr.value() == EntityAttributes.KNOCKBACK_RESISTANCE.value()) base[0] += mod.value() * 2.0;
        });
        if (base[0] <= 0) return 0;
        double ench = 0;
        ItemEnchantmentsComponent comp = EnchantmentHelper.getEnchantments(st);
        for (Object2IntMap.Entry<RegistryEntry<Enchantment>> e : comp.getEnchantmentEntries()) {
            RegistryEntry<Enchantment> k = e.getKey();
            int lvl = e.getIntValue();
            if (k.matchesKey(Enchantments.PROTECTION)) ench += lvl;
            else if (k.matchesKey(Enchantments.BLAST_PROTECTION)) ench += lvl * 0.8;
            else if (k.matchesKey(Enchantments.PROJECTILE_PROTECTION)) ench += lvl * 0.6;
            else if (k.matchesKey(Enchantments.FIRE_PROTECTION)) ench += lvl * 0.4;
            else if (k.matchesKey(Enchantments.UNBREAKING)) ench += lvl * 0.1;
            else if (k.matchesKey(Enchantments.MENDING)) ench += 0.3;
        }
        return (base[0] + ench) * (0.7 + 0.3 * remaining(st));
    }

    private static boolean fits(ItemStack st, EquipmentSlot slot) {
        EquippableComponent eq = st.get(DataComponentTypes.EQUIPPABLE);
        return eq != null && eq.slot() == slot && !st.isOf(Items.ELYTRA);
    }

    /** Planeja a troca de maior ganho e enfileira os cliques; vazio se não há nada a melhorar. */
    private void plan(ClientPlayerEntity p) {
        double bestGain = 0;
        int bestInv = -1, bestSlot = -1;
        boolean onlyEmpty = get("replace") == 0;
        double minDur = get("min_dur") / 100.0;
        for (int s = 0; s < 4; s++) {
            EquipmentSlot slot = SLOTS[s];
            ItemStack worn = p.getEquippedStack(slot);
            if (!worn.isEmpty() && (onlyEmpty || worn.isOf(Items.ELYTRA) || has(worn, Enchantments.BINDING_CURSE))) continue;
            double wornScore = score(worn, slot);
            for (int i = 0; i < 36; i++) {
                ItemStack st = p.getInventory().getStack(i);
                if (st.isEmpty() || !fits(st, slot) || has(st, Enchantments.BINDING_CURSE) || remaining(st) < minDur) continue;
                double gain = score(st, slot) - wornScore;
                if (gain > bestGain + 0.05) { bestGain = gain; bestInv = i; bestSlot = s; }
            }
        }
        if (bestInv < 0) return;
        int from = Loadout.screenSlot(bestInv), armorId = 5 + bestSlot;   // armadura no ScreenHandler do jogador: 5..8 (cabeça..botas)
        clicks.add(from);       // pega a peça nova
        clicks.add(armorId);    // coloca no slot de armadura (a peça velha, se houver, vai para o cursor)
        if (!p.getEquippedStack(SLOTS[bestSlot]).isEmpty()) clicks.add(from);   // devolve a velha ao lugar da nova
    }

    @Override
    public void tick(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        boolean screenOk = mc.currentScreen instanceof InventoryScreen || (get("when") == 1 && mc.currentScreen == null);
        if (p == null || mc.interactionManager == null || !p.isAlive() || p.isCreative() || !screenOk
                || p.currentScreenHandler != p.playerScreenHandler || CpvpBot.controlling() || SpearMaceBot.controlling()
                || (Modules.INVENTORY_TOTEM.enabled() && Modules.INVENTORY_TOTEM.busy())) {
            if (!clicks.isEmpty() && p != null && p.playerScreenHandler.getCursorStack().isEmpty()) clicks.clear();
            return;
        }
        long now = Util.getMeasuringTimeMs();
        if (now < nextAt) return;
        if (clicks.isEmpty()) {
            if (!p.playerScreenHandler.getCursorStack().isEmpty()) return;
            plan(p);
            if (clicks.isEmpty()) return;
        }
        mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, clicks.poll(), 0, SlotActionType.PICKUP, p);
        double d = get("delay_ms");
        nextAt = now + Math.round(d * (1 + ThreadLocalRandom.current().nextDouble(-0.1, 0.1)));
    }
}
