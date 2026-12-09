package dev.nyan.mixin;

import dev.nyan.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public class InGameHudMixin {
    @Inject(method = "renderOverlay", at = @At("HEAD"), cancellable = true)
    private void nyan$pumpkin(DrawContext context, net.minecraft.util.Identifier texture, float opacity, CallbackInfo ci) {
        if (dev.nyan.render.Render.NO_PUMPKIN.enabled() && texture.getPath().contains("pumpkinblur")) ci.cancel();
    }

    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
    private void nyan$crosshair(DrawContext context, RenderTickCounter counter, CallbackInfo ci) {
        if (Modules.CROSSHAIR.enabled() && MinecraftClient.getInstance().options.getPerspective().isFirstPerson()) {
            Modules.CROSSHAIR.draw(context);
            ci.cancel();
        }
    }
}
