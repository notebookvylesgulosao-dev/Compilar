package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Hand;

/** Faz uma pequena ação periódica quando você está parado. */
public class AntiAfkModule extends PlayerModule {
    private int idle, sneaking;

    public AntiAfkModule() {
        super("antiafk", "Anti AFK");
        number("interval", "Intervalo (s)", "Interval (s)", 30, 5, 120, 5);
        onOff("jump", "Pular", "Jump", true);
        onOff("rotate", "Girar câmera", "Rotate", true);
        onOff("swing", "Balançar mão", "Swing", false);
        onOff("sneak", "Agachar", "Sneak", false);
    }

    @Override public void always(MinecraftClient mc) {
        if (sneaking > 0 && (--sneaking == 0 || !enabled())) { mc.options.sneakKey.setPressed(false); sneaking = 0; }
        var o = mc.options;
        if (!enabled() || !free(mc) || o.forwardKey.isPressed() || o.backKey.isPressed() || o.leftKey.isPressed()
                || o.rightKey.isPressed() || o.attackKey.isPressed() || o.useKey.isPressed()) { idle = 0; return; }
        if (++idle < get("interval") * 20) return;
        idle = 0;
        if (is("jump") && mc.player.isOnGround()) mc.player.jump();
        if (is("rotate")) mc.player.setYaw(mc.player.getYaw() + 30);
        if (is("swing")) mc.player.swingHand(Hand.MAIN_HAND);
        if (is("sneak")) { o.sneakKey.setPressed(true); sneaking = 10; }
    }
}
