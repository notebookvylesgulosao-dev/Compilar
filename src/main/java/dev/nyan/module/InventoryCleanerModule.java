package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;

/** Arruma sem jogar nada fora (descarte é o Auto Drop): junta pilhas incompletas, priorizando a hotbar. */
public class InventoryCleanerModule extends PlayerModule {
    private int wait;

    public InventoryCleanerModule() {
        super("invcleaner", "Inventory Cleaner");
        choice("when", "Quando", "When", 0, "Inventory", "Always");
        onOff("hotbar", "Repor hotbar", "Refill hotbar", true);
        onOff("main", "Juntar na mochila", "Merge backpack", true);
        number("delay", "Intervalo (ticks)", "Interval (ticks)", 4, 2, 20, 1);
    }

    @Override public void tick(MinecraftClient mc) {
        if (mc.player == null || mc.interactionManager == null || wait-- > 0) return;
        boolean open = mc.currentScreen instanceof InventoryScreen;
        if (!(open || get("when") == 1 && free(mc))) return;
        var handler = mc.player.playerScreenHandler;
        if (!handler.getCursorStack().isEmpty()) return;
        // destino: hotbar (36-44) e depois mochila (9-35); origem: sempre a mochila
        for (int i = 0; i < 36; i++) {
            int target = i < 9 ? 36 + i : i;
            if (i < 9 ? !is("hotbar") : !is("main")) continue;
            ItemStack a = handler.getSlot(target).getStack();
            if (a.isEmpty() || a.getCount() >= a.getMaxCount()) continue;
            for (int source = 35; source >= 9; source--) {
                if (source == target || i >= 9 && source < target) continue;
                if (!ItemStack.areItemsAndComponentsEqual(a, handler.getSlot(source).getStack())) continue;
                click(mc, source);
                click(mc, target);
                if (!handler.getCursorStack().isEmpty()) click(mc, source);   // devolve a sobra
                wait = get("delay");
                return;
            }
        }
    }

    private void click(MinecraftClient mc, int slot) {
        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, slot, 0, SlotActionType.PICKUP, mc.player);
    }
}
