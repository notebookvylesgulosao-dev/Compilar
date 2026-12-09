package dev.nyan.spearmace;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import dev.nyan.bot.Spears;

/**
 * Itens do Spear Mace Bot (hotbar 0-8). O slot "spear" é o item de movimento: uma Spear de verdade
 * (qualquer item cujo id termina em "_spear", só existe em versões novas), senão o Tridente, senão uma espada.
 * O escudo precisa estar na mão secundária.
 */
public final class SmLoadout {
    public int spear = -1, mace = -1, wind = -1, pearl = -1;
    public int windCount, pearlCount, totemCount;
    public boolean realSpear, offhandShield, offhandTotem;

    public void scan(PlayerEntity p) {
        spear = mace = wind = pearl = -1;
        windCount = pearlCount = totemCount = 0;
        realSpear = false;
        int trident = -1, sword = -1;
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < 9; i++) {
            ItemStack st = inv.getStack(i);
            if (st.isEmpty()) continue;
            Item it = st.getItem();
            if (it == Items.MACE) { if (mace < 0) mace = i; }
            else if (it == Items.TOTEM_OF_UNDYING) totemCount += st.getCount();
            else if (it == Items.WIND_CHARGE) { if (wind < 0) wind = i; windCount += st.getCount(); }
            else if (it == Items.ENDER_PEARL) { if (pearl < 0) pearl = i; pearlCount += st.getCount(); }
            else if (Spears.isSpear(st)) { if (!realSpear) { spear = i; realSpear = true; } }
            else if (it == Items.TRIDENT) { if (trident < 0) trident = i; }
            else if (Spears.isSword(st)) { if (sword < 0) sword = i; }
        }
        if (!realSpear) spear = trident >= 0 ? trident : sword;
        for (int i = 9; i < 36; i++) if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) totemCount += inv.getStack(i).getCount();
        offhandShield = p.getOffHandStack().isOf(Items.SHIELD);
        offhandTotem = p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
    }

    /** Itens que faltam, para avisar ao ligar o bot. */
    public String missing(boolean english) {
        StringBuilder b = new StringBuilder();
        if (mace < 0) b.append("Mace, ");
        if (wind < 0) b.append("Wind Charge, ");
        if (pearl < 0) b.append("Ender Pearl, ");
        if (spear < 0) b.append(english ? "Spear/Trident, " : "Spear/Tridente, ");
        if (!offhandTotem && totemCount == 0) b.append(english ? "Totem, " : "Totem, ");
        return b.length() == 0 ? "" : b.substring(0, b.length() - 2);
    }
}
