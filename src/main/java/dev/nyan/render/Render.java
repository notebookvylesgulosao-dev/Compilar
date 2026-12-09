package dev.nyan.render;

import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import java.util.List;

/** Registro e regras dos módulos da aba Render. */
public final class Render {
    public static final RenderModule FULLBRIGHT = new Fullbright();
    public static final RenderModule NO_FOG = new RenderModule("nofog", "No Fog") {{
        onOff("air", "Neblina do ar", "Air fog", true);
        onOff("water", "Na água", "In water", false);
        onOff("lava", "Na lava", "In lava", false);
        onOff("snow", "Na neve fofa", "In powder snow", false);
    }};
    public static final TimeChanger TIME = new TimeChanger();
    public static final Esp PLAYER_ESP = new Esp("playeresp", "Player ESP", Esp.PLAYERS, 0);
    public static final Esp MOB_ESP = new Esp("mobesp", "Mob ESP", Esp.MOBS, 2);
    public static final StorageEsp STORAGE_ESP = new StorageEsp();
    public static final NameTags NAME_TAGS = new NameTags();
    public static final RenderModule CHAMS = new RenderModule("chams", "Chams") {{
        choice("targets", "Alvos", "Targets", 0, "Players", "Mobs", "All");
        color("color", "Cor", "Color", 0);
        onOff("tint", "Colorir modelo", "Tint model", true);
    }};
    public static final ClearWater CLEAR_WATER = new ClearWater();
    public static final RenderModule ITEM_PHYSICS = new RenderModule("itemphysics", "Item Physics") {{
        number("spin", "Giro no ar", "Air spin", 5, 0, 10, 1);
        number("scale", "Tamanho (%)", "Size (%)", 100, 50, 200, 10);
    }};
    public static final RenderModule NO_PUMPKIN = new RenderModule("nopumpkin", "No Pumpkin Overlay");
    public static final RenderModule LOW_FIRE = new RenderModule("lowfire", "Low Fire") {{
        number("lower", "Abaixar (%)", "Lower (%)", 60, 10, 100, 10);
    }};
    public static final ContainerPreview CONTAINER_PREVIEW = new ContainerPreview();
    public static final RenderModule HURT_CAM = new RenderModule("hurtcam", "Hurt Cam") {{
        number("strength", "Tremor (%)", "Shake (%)", 0, 0, 100, 10);
    }};
    public static final List<RenderModule> ALL = List.of(FULLBRIGHT, NO_FOG, TIME, PLAYER_ESP, MOB_ESP,
            STORAGE_ESP, NAME_TAGS, CHAMS, CLEAR_WATER, ITEM_PHYSICS,
            NO_PUMPKIN, LOW_FIRE, CONTAINER_PREVIEW, HURT_CAM);

    public static boolean removeFog() {
        MinecraftClient mc = MinecraftClient.getInstance();
        // O FogRenderer e criado dentro do construtor do GameRenderer: nesse momento ele ainda e null.
        if (mc == null || mc.gameRenderer == null) return false;
        var camera = mc.gameRenderer.getCamera();
        if (camera == null) return false;
        CameraSubmersionType t = camera.getSubmersionType();
        if (t == CameraSubmersionType.WATER)
            return CLEAR_WATER.enabled() && CLEAR_WATER.is("fog") || NO_FOG.enabled() && NO_FOG.is("water");
        if (!NO_FOG.enabled()) return false;
        if (t == CameraSubmersionType.LAVA) return NO_FOG.is("lava");
        if (t == CameraSubmersionType.POWDER_SNOW) return NO_FOG.is("snow");
        return NO_FOG.is("air");
    }

    public static boolean chams(EntityType<?> type) {
        if (!CHAMS.enabled() || type == null) return false;
        boolean player = type == EntityType.PLAYER, mob = !player && type.getSpawnGroup() != SpawnGroup.MISC;
        return switch (CHAMS.value("targets")) { case 0 -> player; case 1 -> mob; default -> player || mob; };
    }

    /** Night Vision só no cliente; ao desligar remove apenas o efeito criado aqui. */
    private static final class Fullbright extends RenderModule {
        private StatusEffectInstance mine;
        Fullbright() { super("fullbright", "Fullbright"); onOff("keep", "Manter efeito real", "Keep real effect", true); }
        @Override public void always(MinecraftClient mc) {
            if (mc.player == null) { mine = null; return; }
            var current = mc.player.getStatusEffect(StatusEffects.NIGHT_VISION);
            if (enabled()) {
                if (current == null || current != mine && !is("keep")) {
                    mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
                    mine = new StatusEffectInstance(StatusEffects.NIGHT_VISION, -1, 0, false, false, false);
                    mc.player.addStatusEffect(mine);
                }
            } else if (mine != null) {
                if (current == mine) mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
                mine = null;
            }
        }
    }
}
