package dev.nyan.bot;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.tag.ItemTags;

/**
 * Suporte às Spears da 1.21.11 (wooden, stone, copper, iron, golden, diamond e netherite). Reconhece pelo id
 * (termina em "_spear") ou pelo componente piercing_weapon; o golpe normal (jab) de uma Spear NÃO usa o ataque
 * comum: o cliente vanilla chama {@code attackWithPiercingWeapon} com o componente da arma.
 */
public final class Spears {
    private Spears() {}

    public static boolean isSpear(ItemStack st) {
        if (st.isEmpty()) return false;
        return Registries.ITEM.getId(st.getItem()).getPath().endsWith("_spear")
                || st.get(DataComponentTypes.PIERCING_WEAPON) != null;
    }

    public static boolean isSword(ItemStack st) { return st.isIn(ItemTags.SWORDS); }

    /** Arma corpo a corpo: espada ou Spear. */
    public static boolean isMelee(ItemStack st) { return isSword(st) || isSpear(st); }

    /** Ataca 'target' com o item da mão principal (Spear usa o ataque perfurante; o resto, o ataque normal). */
    public static void attack(MinecraftClient mc, ClientPlayerEntity p, Entity target) {
        var pierce = p.getMainHandStack().get(DataComponentTypes.PIERCING_WEAPON);
        if (pierce != null) mc.interactionManager.attackWithPiercingWeapon(pierce);
        else mc.interactionManager.attackEntity(p, target);
    }
}
