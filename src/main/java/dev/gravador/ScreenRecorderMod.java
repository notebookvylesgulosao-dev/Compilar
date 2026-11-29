package dev.gravador;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

public final class ScreenRecorderMod implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        Recorder recorder = Recorder.get();
        recorder.init(loadRenderDistance());

        KeyBinding key = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.screenrecorder.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_F9, "category.screenrecorder"));

        // Sem tela aberta
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (key.wasPressed()) recorder.toggle();
        });

        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            // Com inventário, baú ou qualquer outra tela aberta
            ScreenKeyboardEvents.afterKeyPress(screen).register((s, keyCode, scanCode, modifiers) -> {
                if (s instanceof KeybindsScreen || s.getFocused() instanceof TextFieldWidget) return;
                if (key.matchesKey(keyCode, scanCode)) recorder.toggle();
            });

            if (screen instanceof GameMenuScreen) {
                ButtonWidget start = ButtonWidget.builder(Text.translatable("screenrecorder.start"), b -> recorder.start())
                        .dimensions(8, 8, 120, 20).build();
                ButtonWidget stop = ButtonWidget.builder(Text.translatable("screenrecorder.stop"), b -> recorder.stop())
                        .dimensions(8, 32, 120, 20).build();
                Screens.getButtons(screen).add(start);
                Screens.getButtons(screen).add(stop);
                ScreenEvents.beforeRender(screen).register((s, context, mouseX, mouseY, delta) -> {
                    start.active = !recorder.isRecording() && !recorder.isFinishing();
                    stop.active = recorder.isRecording();
                });
            }
        });

        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> recorder.shutdown());
    }

    private static int loadRenderDistance() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("screenrecorder.properties");
        Properties properties = new Properties();
        try {
            if (Files.exists(file)) {
                try (Reader reader = Files.newBufferedReader(file)) {
                    properties.load(reader);
                }
            } else {
                properties.setProperty("renderDistance", "12");
                try (Writer writer = Files.newBufferedWriter(file)) {
                    properties.store(writer, "Distancia de renderizacao durante a gravacao (8 a 16)");
                }
            }
            return Integer.parseInt(properties.getProperty("renderDistance", "12").trim());
        } catch (IOException | NumberFormatException e) {
            LoggerFactory.getLogger("screenrecorder").warn("Configuração inválida; usando 12 chunks", e);
            return 12;
        }
    }
}
