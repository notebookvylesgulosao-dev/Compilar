package dev.nyan.render;

import dev.nyan.module.Module;

/** Base da aba Render: tecla própria opcional e paleta compartilhada. */
public class RenderModule extends Module {
    public static final String[] NAMES = {"Purple", "White", "Green", "Red", "Cyan", "Yellow"};
    private static final int[] COLORS = {0xFFA855F7, 0xFFFFFFFF, 0xFF22C55E, 0xFFEF4444, 0xFF22D3EE, 0xFFFACC15};

    public RenderModule(String id, String name) { super(id, name, name, 7); keybind = true; }
    protected void color(String key, String pt, String en, int def) { choice(key, pt, en, def, NAMES); }
    protected void onOff(String key, String pt, String en, boolean def) { choice(key, pt, en, def ? 1 : 0, "Off", "On"); }
    public int value(String key) { return get(key); }
    public boolean is(String key) { return get(key) == 1; }
    public int argb(String key) { return COLORS[get(key)]; }
}
