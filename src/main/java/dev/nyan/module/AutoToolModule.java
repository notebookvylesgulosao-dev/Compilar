package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

public class AutoToolModule extends PlayerModule {
    private int previous = -1;

    public AutoToolModule() {
        super("autotool", "Auto Tool");
        onOff("back", "Voltar ao slot", "Switch back", true);
        onOff("save", "Poupar quase quebradas", "Save low tools", true);
    }

    @Override public void always(MinecraftClient mc) {
        if (mc.player == null) { previous = -1; return; }
        var inv = mc.player.getInventory();
        boolean mining = enabled() && free(mc) && !mc.player.isUsingItem() && mc.options.attackKey.isPressed()
                && mc.crosshairTarget instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK;
        if (!mining) {
            if (previous >= 0 && is("back")) inv.setSelectedSlot(previous);
            previous = -1;
            return;
        }
        var state = mc.world.getBlockState(((BlockHitResult) mc.crosshairTarget).getBlockPos());
        int best = inv.getSelectedSlot();
        float speed = inv.getStack(best).getMiningSpeedMultiplier(state);
        for (int i = 0; i < 9; i++) {
            var s = inv.getStack(i);
            if (is("save") && s.isDamageable() && s.getMaxDamage() - s.getDamage() <= 10) continue;
            if (s.getMiningSpeedMultiplier(state) > speed) { speed = s.getMiningSpeedMultiplier(state); best = i; }
        }
        if (best != inv.getSelectedSlot()) {
            if (previous < 0) previous = inv.getSelectedSlot();
            inv.setSelectedSlot(best);
        }
    }
}
