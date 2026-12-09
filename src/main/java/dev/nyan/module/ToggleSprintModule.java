package dev.nyan.module;
import net.minecraft.client.MinecraftClient;

public class ToggleSprintModule extends Module {
    public ToggleSprintModule() { super("sprint", "Toggle Sprint", "Toggle Sprint", 3); }
    @Override public void tick(MinecraftClient mc) {
        var p = mc.player;
        if (p != null && mc.currentScreen == null && p.input.hasForwardMovement() && !p.isSneaking() && !p.isUsingItem()
                && !p.horizontalCollision && p.getHungerManager().getFoodLevel() > 6) p.setSprinting(true);
    }
}
