package dev.nyan.render;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;

/** ESP de jogadores ou mobs, com Tracers como configuração interna. */
public class Esp extends RenderModule {
    static final int PLAYERS = 0, MOBS = 1;
    private final int kind;

    Esp(String id, String name, int kind, int defColor) {
        super(id, name);
        this.kind = kind;
        if (kind == MOBS) choice("filter", "Filtro", "Filter", 0, "All", "Hostile", "Passive");
        else onOff("invisible", "Mostrar invisíveis", "Show invisible", true);
        onOff("box", "Caixa", "Box", true);
        color("color", "Cor", "Color", defColor);
        number("width", "Espessura", "Width", 2, 1, 5, 1);
        number("range", "Alcance (blocos)", "Range (blocks)", 128, 16, 256, 16);
        onOff("tracers", "Tracers", "Tracers", false);
        color("tracercolor", "Cor do tracer", "Tracer color", defColor);
    }

    private boolean shows(Entity e) {
        if (kind == PLAYERS) return e instanceof PlayerEntity && (is("invisible") || !e.isInvisible());
        SpawnGroup g = e.getType().getSpawnGroup();
        if (e instanceof PlayerEntity || g == SpawnGroup.MISC) return false;
        int filter = value("filter");
        return filter == 0 || (filter == 1) == (g == SpawnGroup.MONSTER);
    }

    void draw(MinecraftClient mc, Lines out) {
        if (!enabled()) return;
        float tick = mc.getRenderTickCounter().getTickProgress(false);
        double range = value("range");
        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player || !e.isAlive() || !shows(e)) continue;
            Box box = e.getBoundingBox().offset(e.getLerpedPos(tick).subtract(e.getEntityPos()));
            if (box.getCenter().distanceTo(out.cam) > range) continue;
            if (is("box")) out.box(box, argb("color"), value("width"));
            if (is("tracers")) out.tracer(box.getCenter(), argb("tracercolor"), value("width"));
        }
    }
}
