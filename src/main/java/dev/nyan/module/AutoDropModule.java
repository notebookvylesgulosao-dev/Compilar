package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

/** Descarta as categorias de lixo marcadas, uma pilha por vez. */
public class AutoDropModule extends PlayerModule {
    private int wait;

    public AutoDropModule() {
        super("autodrop", "Auto Drop");
        onOff("stone", "Pedregulho/Deepslate", "Cobble/Deepslate", false);
        onOff("dirt", "Terra/Cascalho", "Dirt/Gravel", false);
        onOff("rocks", "Granito/Diorito/And.", "Granite/Diorite/And.", false);
        onOff("flesh", "Carne podre", "Rotten flesh", false);
        onOff("nether", "Netherrack", "Netherrack", false);
        onOff("hotbar", "Incluir hotbar", "Include hotbar", false);
        number("delay", "Intervalo (ticks)", "Interval (ticks)", 5, 2, 20, 1);
    }

    private boolean junk(Item i) {
        return is("stone") && (i == Items.COBBLESTONE || i == Items.COBBLED_DEEPSLATE)
                || is("dirt") && (i == Items.DIRT || i == Items.GRAVEL)
                || is("rocks") && (i == Items.GRANITE || i == Items.DIORITE || i == Items.ANDESITE)
                || is("flesh") && i == Items.ROTTEN_FLESH
                || is("nether") && i == Items.NETHERRACK;
    }

    @Override public void tick(MinecraftClient mc) {
        if (!free(mc) || wait-- > 0) return;
        var handler = mc.player.playerScreenHandler;
        for (int slot = 9; slot < (is("hotbar") ? 45 : 36); slot++) {
            var s = handler.getSlot(slot).getStack();
            if (s.isEmpty() || !junk(s.getItem())) continue;
            mc.interactionManager.clickSlot(handler.syncId, slot, 1, SlotActionType.THROW, mc.player);
            wait = get("delay");
            return;
        }
    }
}
