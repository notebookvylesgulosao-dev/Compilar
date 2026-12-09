package dev.nyan.spearmace;

import dev.nyan.Config;
import dev.nyan.bot.CpvpBot;
import dev.nyan.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Util;

/**
 * Coordenador do Spear Mace Bot, independente do CPvP Bot (estado, alvo, câmera, movimento e decisões próprios).
 * {@link #tick} roda uma vez por END_CLIENT_TICK; a câmera é interpolada por frame e o movimento é aplicado
 * no KeyboardInput.tick (mixin). Só um dos dois bots fica ligado por vez.
 */
public final class SpearMaceBot {
    private SpearMaceBot() {}

    public static final SmState STATE = new SmState();
    public static final SmTarget TARGET = new SmTarget();
    public static final SmBrain BRAIN = new SmBrain();
    public static final SmCamera CAMERA = new SmCamera();
    public static final SmMovement MOVEMENT = new SmMovement();
    public static final SmSurvival SURVIVAL = new SmSurvival();
    private static boolean warned;

    public static void tick(MinecraftClient mc) {
        if (mc.currentScreen != null) { release(); return; }          // pausa com GUI aberta
        SmState s = STATE;
        if (!s.begin(mc)) { release(); return; }
        if (!warned) {
            warned = true;
            String miss = s.loadout.missing(Config.get().english);
            if (!miss.isEmpty()) Modules.NOTIFICATIONS.push((Config.get().english ? "Spear Mace: missing " : "Spear Mace: falta ") + miss);
        }
        TARGET.update(s);       // 1. alvo
        s.refreshTarget();      //    posição, alturas, escudo
        SURVIVAL.update(s);     // 2. totem / cura / fome / poções (tem prioridade sobre o Brain)
        BRAIN.update(s);        // 3. mace / recuperação / spear swap / movimento / defesa
        CAMERA.tick(s);         // 4. Tracking Aim (ou olhar para longe durante a fuga)
        MOVEMENT.tick(s);       // 5. sprint
    }

    public static boolean controlling() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return Config.get().smBot && mc.currentScreen == null && STATE.self != null && STATE.self == mc.player
                && STATE.target != null && Util.getMeasuringTimeMs() - STATE.nowMs < 200;
    }

    public static void release() {
        SURVIVAL.release(MinecraftClient.getInstance());
        MOVEMENT.release();
        CAMERA.release();
        BRAIN.release(MinecraftClient.getInstance());
    }

    public static void reset() {
        release();
        TARGET.reset();
        BRAIN.reset();
        SURVIVAL.reset();
        warned = false;
    }

    /** Liga/desliga. Ligar desliga o CPvP Bot (os dois disputam câmera e movimento). */
    public static void setEnabled(boolean on) {
        Config.get().smBot = on;
        if (on && Config.get().bot) { Config.get().bot = false; CpvpBot.reset(); }
        reset();
    }

    /** Totem ativado (status 35) por qualquer entidade; só o do próprio jogador interessa. */
    public static void onTotemPop(Entity e) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (Config.get().smBot && e != null && mc.player != null && e.getUuid().equals(mc.player.getUuid())) SURVIVAL.onSelfPop();
    }

    static void onTargetChosen(PlayerEntity p) {
        BRAIN.reset();
        SURVIVAL.onBattleStart(p);
        Modules.NOTIFICATIONS.push("Spear Mace alvo: " + p.getName().getString());
    }

    static void onTargetGone() { BRAIN.reset(); SURVIVAL.onBattleEnd(); }
}
