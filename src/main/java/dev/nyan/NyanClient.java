package dev.nyan;

import dev.nyan.module.HudModule;
import dev.nyan.module.Modules;
import net.minecraft.client.MinecraftClient;
import dev.nyan.bot.CpvpBot;
import dev.nyan.spearmace.SpearMaceBot;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public class NyanClient implements ClientModInitializer {
    public static final KeyBinding.Category CATEGORY = KeyBinding.Category.create(Identifier.of("nyanclient", "main"));
    public static KeyBinding openKey, editorKey, zoomKey, botKey, smBotKey;

    @Override
    public void onInitializeClient() {
        Config.load();
        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("Nyan Client GUI", GLFW.GLFW_KEY_RIGHT_SHIFT, CATEGORY));
        editorKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("Nyan HUD Editor", GLFW.GLFW_KEY_H, CATEGORY));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("Nyan Zoom", GLFW.GLFW_KEY_C, CATEGORY));
        botKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("Nyan CPvP Bot ON/OFF", GLFW.GLFW_KEY_B, CATEGORY));
        smBotKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("Nyan Spear Mace Bot ON/OFF", GLFW.GLFW_KEY_N, CATEGORY));
        // módulos de combate com tecla própria (sistema de keybinds do cliente; começam sem atalho, ajustáveis na GUI)
        for (var m : Modules.ALL) if (m.keybind)
            m.key = KeyBindingHelper.registerKeyBinding(new KeyBinding("Nyan " + m.en, GLFW.GLFW_KEY_UNKNOWN, CATEGORY));
        // Aim Assist e Inventory Totem: por frame (giro suave / cursor suave); Visual Hitbox: desenho no mundo
        WorldRenderEvents.START_MAIN.register(ctx -> Modules.AIM_ASSIST.frame(MinecraftClient.getInstance()));
        WorldRenderEvents.START_MAIN.register(ctx -> Modules.INVENTORY_TOTEM.frame(MinecraftClient.getInstance()));
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(Modules.HITBOX::render);   // dentro da passada principal: contexto sempre preparado
        // câmera do Spear Mace Bot (Tracking Aim): também por frame
        WorldRenderEvents.START_MAIN.register(ctx -> SpearMaceBot.CAMERA.frame(MinecraftClient.getInstance()));
        // câmera do CPvP Bot: interpolada a cada frame (decisões continuam no END_CLIENT_TICK)
        WorldRenderEvents.START_MAIN.register(ctx -> CpvpBot.CAMERA.frame(MinecraftClient.getInstance()));
        WorldRenderEvents.BEFORE_TRANSLUCENT.register(dev.nyan.render.Lines::render);
        net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, w, h) ->
                net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register(
                        (s, c, mx, my, delta) -> { dev.nyan.render.Render.CONTAINER_PREVIEW.draw(s, c, mx, my); Modules.ITEM_PREVIEW.draw(s, c); }));
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.CHAT.register(
                (message, signed, sender, params, time) -> Modules.TRANSLATOR.receive(message, true));
        net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents.GAME.register(
                (message, overlay) -> { if (!overlay) Modules.TRANSLATOR.receive(message, false); });
        HudRenderCallback.EVENT.register((c, counter) -> {
            var mc = MinecraftClient.getInstance();
            if (mc.options.hudHidden || mc.currentScreen instanceof HudEditorScreen) return;
            dev.nyan.render.Render.NAME_TAGS.draw(c, mc);
            Modules.LOW_HEALTH.border(c, mc);
            for (var m : Modules.ALL) if (m instanceof HudModule h && h.enabled())
                h.render(c, mc, h.x(c.getScaledWindowWidth()), h.y(c.getScaledWindowHeight()), false);
            if (mc.currentScreen == null) Modules.NOTIFICATIONS.draw(c, mc);
        });
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            for (var m : Modules.ALL) if (m.enabled()) m.tick(mc);
            for (var m : Modules.ALL) m.always(mc);
            if (Config.get().bot) CpvpBot.tick(mc);   // CPvP Bot (configurações na aba Bots)
            if (Config.get().smBot) SpearMaceBot.tick(mc);   // Spear Mace Bot (configurações na aba Bots)
            Modules.SPEAR_SWAP.pollKey(mc);   // tecla de ação (uma vez por pressionamento), não liga/desliga
            for (var m : Modules.ALL) if (m.key != null && m != Modules.SPEAR_SWAP) while (m.key.wasPressed()) if (mc.currentScreen == null) {
                m.toggle();
                Modules.NOTIFICATIONS.push(m.pt + (m.blatant ? " (BLATANT)" : "") + ": " + (m.enabled() ? "ON" : "OFF"));
            }
            while (editorKey.wasPressed()) if (mc.currentScreen == null) mc.setScreen(new HudEditorScreen(null));
            while (openKey.wasPressed()) if (mc.currentScreen == null) mc.setScreen(new NyanScreen());
            while (botKey.wasPressed()) if (mc.currentScreen == null) {
                Modules.BOT.get(0).toggle();   // liga/desliga (também é a parada de emergência)
                Modules.NOTIFICATIONS.push("CPvP Bot: " + (Config.get().bot ? "ON" : "OFF"));
            }
            while (smBotKey.wasPressed()) if (mc.currentScreen == null) {
                Modules.SM.get(0).toggle();   // liga/desliga (também é a parada de emergência)
                Modules.NOTIFICATIONS.push("Spear Mace Bot: " + (Config.get().smBot ? "ON" : "OFF"));
            }
        });
    }
}
