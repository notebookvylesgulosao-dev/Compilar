package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.HitResult;

/** Come a comida da hotbar quando a fome baixa. Não usa enquanto a mira está num bloco ou entidade. */
public class AutoEatModule extends PlayerModule {
    private int previous = -1, slot = -1;

    public AutoEatModule() {
        super("autoeat", "Auto Eat");
        number("hunger", "Comer com fome <=", "Eat at hunger <=", 14, 2, 18, 2);
        onOff("golden", "Usar maçãs douradas", "Use golden apples", false);
        onOff("bad", "Comida ruim", "Allow bad food", false);
        onOff("back", "Voltar ao slot", "Switch back", true);
    }

    private boolean edible(ItemStack s) {
        if (!s.contains(DataComponentTypes.FOOD) || s.isOf(Items.CHORUS_FRUIT)) return false;
        if (!is("golden") && (s.isOf(Items.GOLDEN_APPLE) || s.isOf(Items.ENCHANTED_GOLDEN_APPLE))) return false;
        return is("bad") || !(s.isOf(Items.ROTTEN_FLESH) || s.isOf(Items.SPIDER_EYE) || s.isOf(Items.POISONOUS_POTATO)
                || s.isOf(Items.PUFFERFISH) || s.isOf(Items.CHICKEN) || s.isOf(Items.SUSPICIOUS_STEW));
    }

    public boolean eating() { return slot >= 0; }

    private void stop(MinecraftClient mc) {
        if (slot < 0) return;
        mc.options.useKey.setPressed(false);
        if (mc.player != null && previous >= 0 && is("back")) mc.player.getInventory().setSelectedSlot(previous);
        slot = previous = -1;
    }

    @Override public void always(MinecraftClient mc) {
        if (!enabled() || !free(mc) || mc.player.getHungerManager().getFoodLevel() > get("hunger")
                || mc.crosshairTarget != null && mc.crosshairTarget.getType() != HitResult.Type.MISS) { stop(mc); return; }
        var inv = mc.player.getInventory();
        if (slot < 0 || !edible(inv.getStack(slot))) {
            int found = -1;
            for (int i = 0; i < 9 && found < 0; i++) if (edible(inv.getStack(i))) found = i;
            if (found < 0) { stop(mc); return; }
            if (slot < 0) previous = inv.getSelectedSlot();
            slot = found;
        }
        inv.setSelectedSlot(slot);
        mc.options.useKey.setPressed(true);
    }
}
