package dev.nyan.nav;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

/**
 * Aperta o botão Attack/Destroy do jogo. É um clique único (contador de pressionamentos do KeyBinding): o
 * {@code handleInputEvents} do próximo tick o consome e chama o {@code doAttack} do vanilla, que cuida de cooldown,
 * alcance e do ataque perfurante da Spear. Nunca usa Use Item e nunca segura a tecla (segurar quebraria blocos).
 */
public final class AttackKey {
    private AttackKey() {}

    public static boolean available(MinecraftClient mc) { return !mc.options.attackKey.isUnbound(); }

    /** Registra um clique. false se Attack/Destroy estiver sem tecla nos controles. */
    public static boolean press(MinecraftClient mc) {
        KeyBinding k = mc.options.attackKey;
        if (k.isUnbound()) return false;
        KeyBinding.onKeyPressed(InputUtil.fromTranslationKey(k.getBoundKeyTranslationKey()));
        return true;
    }

    /** O jogo executou o ataque (a mão está balançando desde há pouco)? */
    public static boolean swung(ClientPlayerEntity p) { return p.handSwinging && p.handSwingTicks <= 1; }
}
