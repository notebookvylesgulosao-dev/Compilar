package dev.nyan.render;

import net.minecraft.block.entity.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.Box;
import java.util.ArrayList;
import java.util.List;

public class StorageEsp extends RenderModule {
    private record Found(Box box, int color) {}
    private List<Found> found = List.of();
    private int timer;

    public StorageEsp() {
        super("storageesp", "Storage ESP");
        onOff("chests", "Baús/Barris", "Chests/Barrels", true);
        onOff("ender", "Ender Chests", "Ender Chests", true);
        onOff("shulkers", "Shulkers", "Shulkers", true);
        onOff("machines", "Fornalhas/Funis", "Furnaces/Hoppers", false);
        number("range", "Alcance (chunks)", "Range (chunks)", 6, 1, 16, 1);
        number("width", "Espessura", "Width", 2, 1, 5, 1);
        onOff("tracers", "Tracers", "Tracers", false);
    }

    private int colorOf(BlockEntity b) {
        if (b instanceof ChestBlockEntity || b instanceof BarrelBlockEntity) return is("chests") ? 0xFFFACC15 : 0;
        if (b instanceof EnderChestBlockEntity) return is("ender") ? 0xFFA855F7 : 0;
        if (b instanceof ShulkerBoxBlockEntity) return is("shulkers") ? 0xFFF472B6 : 0;
        if (b instanceof AbstractFurnaceBlockEntity || b instanceof HopperBlockEntity || b instanceof DispenserBlockEntity)
            return is("machines") ? 0xFF9CA3AF : 0;
        return 0;
    }

    /** Varre os block entities duas vezes por segundo, em vez de a cada frame. */
    @Override public void always(MinecraftClient mc) {
        if (!enabled() || mc.world == null || mc.player == null) { found = List.of(); timer = 0; return; }
        if (timer-- > 0) return;
        timer = 10;
        var list = new ArrayList<Found>();
        var center = mc.player.getChunkPos();
        int r = value("range");
        for (int x = center.x - r; x <= center.x + r; x++)
            for (int z = center.z - r; z <= center.z + r; z++) {
                if (!mc.world.getChunkManager().isChunkLoaded(x, z)) continue;
                for (BlockEntity b : mc.world.getChunk(x, z).getBlockEntities().values()) {
                    int color = colorOf(b);
                    if (color != 0) list.add(new Found(new Box(b.getPos()), color));
                }
            }
        found = list;
    }

    void draw(MinecraftClient mc, Lines out) {
        if (!enabled()) return;
        for (Found f : found) {
            out.box(f.box, f.color, value("width"));
            if (is("tracers")) out.tracer(f.box.getCenter(), f.color, value("width"));
        }
    }
}
