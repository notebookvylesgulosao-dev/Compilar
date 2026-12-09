package dev.nyan.bot;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.entity.player.PlayerEntity;

/** Itens do jogador: slots da hotbar (0-8) e contagens. Itens fora da hotbar não são usados para colocar/atacar. */
public final class Loadout {
    public int sword, spear, anchor, glowstone, obsidian, crystal, pearl, totemHotbar, filler, detonator;
    public int anchorCount, glowstoneCount, obsidianCount, crystalCount, pearlCount;
    /** Totens: inventário principal (9-35) e total contando mão secundária. */
    public int totemInvSlot, totemCount, totalTotems;
    public boolean offhandTotem;

    public void scan(PlayerEntity p) {
        sword = spear = anchor = glowstone = obsidian = crystal = pearl = totemHotbar = filler = detonator = totemInvSlot = -1;
        anchorCount = glowstoneCount = obsidianCount = crystalCount = pearlCount = totemCount = 0;
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < 9; i++) {
            ItemStack st = inv.getStack(i);
            if (st.isEmpty()) { if (filler < 0) filler = i; continue; }
            int n = st.getCount();
            if (Spears.isSword(st)) { if (sword < 0) sword = i; }
            else if (Spears.isSpear(st)) { if (spear < 0) spear = i; }
            else if (st.isOf(Items.RESPAWN_ANCHOR)) { if (anchor < 0) anchor = i; anchorCount += n; }
            else if (st.isOf(Items.GLOWSTONE)) { if (glowstone < 0) glowstone = i; glowstoneCount += n; }
            else if (st.isOf(Items.OBSIDIAN)) { if (obsidian < 0) obsidian = i; obsidianCount += n; }
            else if (st.isOf(Items.END_CRYSTAL)) { if (crystal < 0) crystal = i; crystalCount += n; }
            else if (st.isOf(Items.ENDER_PEARL)) { if (pearl < 0) pearl = i; pearlCount += n; }
            else if (st.isOf(Items.TOTEM_OF_UNDYING)) { if (totemHotbar < 0) totemHotbar = i; totemCount += n; }
            else if (filler < 0) filler = i;
        }
        if (sword < 0 && spear >= 0) sword = spear;   // sem espada: a Spear (jab) é a arma corpo a corpo
        for (int i = 9; i < 36; i++) {
            ItemStack st = inv.getStack(i);
            if (st.isOf(Items.TOTEM_OF_UNDYING)) { if (totemInvSlot < 0) totemInvSlot = i; totemCount += st.getCount(); }
        }
        offhandTotem = p.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
        totalTotems = totemCount + (offhandTotem ? 1 : 0);
        // Detonar o anchor exige um item que NÃO seja glowstone (senão só carrega).
        detonator = sword >= 0 ? sword : filler >= 0 ? filler : anchor >= 0 ? anchor : obsidian;
    }

    /** Índice de slot do ScreenHandler do jogador para um índice de inventário (0-35). */
    public static int screenSlot(int invIndex) { return invIndex < 9 ? 36 + invIndex : invIndex; }
}
