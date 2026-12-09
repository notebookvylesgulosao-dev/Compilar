package dev.nyan.bot;

import dev.nyan.module.BotSettingsModule;
import dev.nyan.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Util;

/**
 * Coordenador do CPvP Bot. {@link #tick} roda UMA vez por END_CLIENT_TICK (chamado pelo módulo "driver"),
 * sempre na mesma ordem; a câmera é interpolada por frame e o movimento é aplicado no KeyboardInput.tick.
 */
public final class CpvpBot {
    private CpvpBot() {}

    public static final SimulationState STATE = new SimulationState();
    public static final TargetManager TARGET = new TargetManager();
    public static final PositionAnalyzer POSITION = new PositionAnalyzer();
    public static final TotemManager TOTEMS = new TotemManager();
    public static final CrystalAnalyzer CRYSTALS = new CrystalAnalyzer();
    public static final AnchorAnalyzer ANCHORS = new AnchorAnalyzer();
    public static final PearlAnalyzer PEARLS = new PearlAnalyzer();
    public static final CombatState COMBAT = new CombatState();
    public static final CameraController CAMERA = new CameraController();
    public static final MovementController MOVEMENT = new MovementController();

    public static void tick(MinecraftClient mc) {
        if (mc.currentScreen != null) { release(); return; }          // pausa com GUI aberta
        SimulationState s = STATE;
        if (!s.begin(mc)) { release(); return; }

        CAMERA.beginTick();
        TARGET.update(s);                  // 1. alvo (mais próximo, preso enquanto vivo)
        s.refreshTarget();                 //    posição / velocidade / no ar
        POSITION.analyze(s);               // 2. distância, altura, posição relativa
        TOTEMS.update(s);                  // 3. totens (pode repor a mão secundária)
        CRYSTALS.analyze(s);               // 4. cristais e plano de DTap
        ANCHORS.analyze(s);                //    anchors e plano de Anchor / Safe Anchor
        PEARLS.analyze(s);                 //    pearls em voo
        COMBAT.update(s);                  // 5. decisão e ações
        POSITION.plan(s, COMBAT.preferredRange);   // 6. movimento desejado
        CAMERA.tick(s);                    // 7. para onde olhar
        MOVEMENT.tick(s);                  // 8. sprint
    }

    /** O bot está com o controle da câmera/movimento agora? */
    public static boolean controlling() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return Modules.BOT.get(0).enabled() && mc.currentScreen == null && STATE.self != null && STATE.self == mc.player
                && STATE.target != null && Util.getMeasuringTimeMs() - STATE.nowMs < 200;
    }

    public static void release() {
        MOVEMENT.release();
        CAMERA.release();
    }

    public static void reset() {
        release();
        TARGET.reset(); POSITION.reset(); TOTEMS.reset(); CRYSTALS.reset(); ANCHORS.reset(); PEARLS.reset(); COMBAT.reset();
    }

    public static void onTargetChosen(PlayerEntity p) {
        TOTEMS.onTargetChanged(p.getUuid());
        COMBAT.reset();
        Modules.NOTIFICATIONS.push("CPvP alvo: " + p.getName().getString());
    }

    public static void onTargetGone() {
        TOTEMS.onTargetChanged(null);
        COMBAT.reset();
    }

    /** Chamado pelo ClientPlayNetworkHandlerMixin (thread principal) quando alguém ativa um totem. */
    public static void onTotemPop(Entity e) {
        if (Modules.BOT.get(0).enabled()) TOTEMS.onPop(e, Util.getMeasuringTimeMs());
    }
}
