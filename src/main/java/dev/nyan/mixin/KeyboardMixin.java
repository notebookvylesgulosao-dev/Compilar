package dev.nyan.mixin;

import dev.nyan.NyanClient;
import dev.nyan.NyanScreen;
import dev.nyan.module.Modules;
import net.minecraft.client.Keyboard;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.input.KeyInput;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Keyboard.class)
public class KeyboardMixin {
    @Inject(method = "onKey", at = @At("HEAD"), cancellable = true)
    private void nyan$creamKeys(long window, int action, KeyInput input, CallbackInfo ci) {
        Modules.CREAM_KEYS.input(input.key(), action);
        // Segurar a tecla da GUI gera eventos de repetição que ficariam abrindo e fechando a tela.
        var screen = MinecraftClient.getInstance().currentScreen;
        if (action == GLFW.GLFW_REPEAT && NyanClient.openKey != null && NyanClient.openKey.matchesKey(input)
                && (screen == null || screen instanceof NyanScreen)) ci.cancel();
    }
}
