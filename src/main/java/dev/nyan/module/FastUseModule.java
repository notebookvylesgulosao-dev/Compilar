package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import dev.nyan.mixin.MinecraftClientAccessor;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.Items;

/** Reduz o intervalo entre usos ao segurar o botão. place = true: só blocos (Fast Place). */
public class FastUseModule extends PlayerModule {
    private final boolean place;

    public FastUseModule(boolean place) {
        super(place ? "fastplace" : "fastuse", place ? "Fast Place" : "Fast Use");
        this.place = place;
        blatant = true;
        number("delay", "Intervalo (ticks)", "Delay (ticks)", 1, 0, 3, 1);
        if (!place) choice("items", "Itens", "Items", 0, "XP", "Throwables", "All");
    }

    private boolean matches(Item i) {
        if (place) return i instanceof BlockItem;
        if (i instanceof BlockItem) return false;
        return switch (get("items")) {
            case 0 -> i == Items.EXPERIENCE_BOTTLE;
            case 1 -> i == Items.EXPERIENCE_BOTTLE || i == Items.SNOWBALL || i == Items.EGG || i == Items.SPLASH_POTION;
            default -> true;
        };
    }

    @Override public void tick(MinecraftClient mc) {
        if (!free(mc) || !matches(mc.player.getMainHandStack().getItem())) return;
        var client = (MinecraftClientAccessor) mc;
        if (client.nyan$getUseCooldown() > get("delay")) client.nyan$setUseCooldown(get("delay"));
    }
}
