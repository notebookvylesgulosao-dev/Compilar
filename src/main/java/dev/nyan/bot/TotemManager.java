package dev.nyan.bot;

import dev.nyan.module.BotSettingsModule;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;

/**
 * Totens: detecta quando são ATIVADOS (status 35 recebido do servidor, via ClientPlayNetworkHandlerMixin),
 * controla quantos o alvo ainda deve ter e mantém um totem sempre na mão secundária (prioridade da offhand).
 */
public final class TotemManager {
    public static final class Status {
        public boolean selfOffhand;          // tenho totem na mão secundária
        public int selfTotals;               // totens que eu tenho (mão secundária + inventário)
        public int selfPops;
        public boolean targetVisible;        // alvo segurando totem (mão secundária primeiro, depois principal)
        public boolean targetOffhand;
        public int targetPops, targetEstimatedLeft;
        public long targetLastPopMs;
        public boolean popWindow;            // alvo acabou de estourar um totem
        /** Alvo sem proteção imediata: sem totem à vista (e ainda pode repor, se estimado > 0). */
        public boolean targetExposed;
    }

    private UUID targetId;
    private int targetPops, selfPops;
    private long lastPopMs, lastSelfPopMs, missingSince = -1;

    public void reset() { targetId = null; targetPops = 0; lastPopMs = 0; missingSince = -1; }

    public void onTargetChanged(UUID id) { targetId = id; targetPops = 0; lastPopMs = 0; }

    /** Chamado (thread principal) quando uma entidade ativa um totem. */
    public void onPop(Entity e, long nowMs) {
        if (e == null) return;
        var self = net.minecraft.client.MinecraftClient.getInstance().player;
        if (self != null && e.getUuid().equals(self.getUuid())) { selfPops++; lastSelfPopMs = nowMs; missingSince = -1; }
        else if (targetId != null && e.getUuid().equals(targetId)) { targetPops++; lastPopMs = nowMs; }
    }

    public void update(SimulationState s) {
        Status t = new Status();
        Loadout L = s.loadout;
        t.selfOffhand = L.offhandTotem;
        t.selfTotals = L.totalTotems;
        t.selfPops = selfPops;
        if (s.target != null) {
            t.targetOffhand = s.target.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING);
            t.targetVisible = t.targetOffhand || s.target.getMainHandStack().isOf(Items.TOTEM_OF_UNDYING);
            t.targetPops = targetPops;
            t.targetEstimatedLeft = Math.max(0, BotSettingsModule.i("assumed_totems") - targetPops);
            t.targetLastPopMs = lastPopMs;
            double popMul = SkillTier.current().popWindow;   // HT5 nem aproveita a janela pós-totem
            t.popWindow = popMul > 0 && lastPopMs > 0 && s.nowMs - lastPopMs <= BotSettingsModule.i("pop_window_ms") * popMul;
            t.targetExposed = !t.targetVisible;
        }
        s.totem = t;

        // Reposição: totem na mão secundária tem prioridade sobre qualquer outro uso
        if (!L.offhandTotem && L.totemCount > 0) {
            if (missingSince < 0) missingSince = s.nowMs + BotSettingsModule.ms("totem_refill_ms", SkillTier.current().totem);
            if (s.nowMs >= missingSince && !s.actionDone) {
                refill(s);
                missingSince = -1;
            }
        } else missingSince = -1;
    }

    private void refill(SimulationState s) {
        Loadout L = s.loadout;
        int inv = L.totemInvSlot >= 0 ? L.totemInvSlot : L.totemHotbar;   // inventário primeiro: não mexe na hotbar de combate
        if (inv < 0) return;
        // SWAP com o botão 40 = troca o slot com a mão secundária (inventário do jogador, syncId 0)
        s.mc.interactionManager.clickSlot(s.self.playerScreenHandler.syncId, Loadout.screenSlot(inv), 40, SlotActionType.SWAP, s.self);
        s.actionDone = true;
    }
}
