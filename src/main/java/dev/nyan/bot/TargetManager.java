package dev.nyan.bot;

import dev.nyan.module.BotSettingsModule;
import java.util.UUID;
import net.minecraft.entity.player.PlayerEntity;

/** Escolhe o jogador mais próximo e o mantém selecionado enquanto estiver vivo. */
public final class TargetManager {
    private UUID locked;
    private long lostSince = -1, retargetAt;

    public UUID lockedId() { return locked; }

    public void reset() { locked = null; lostSince = -1; retargetAt = 0; }

    public void update(SimulationState s) {
        PlayerEntity cur = null;
        if (locked != null) for (PlayerEntity p : s.world.getPlayers()) if (p.getUuid().equals(locked)) { cur = p; break; }

        if (cur != null && (!cur.isAlive() || cur.getHealth() <= 0 || cur.isSpectator())) {
            // morreu: libera e espera um pouco antes de escolher outro
            locked = null; cur = null; lostSince = -1;
            retargetAt = s.nowMs + BotSettingsModule.ms("retarget_ms");
            CpvpBot.onTargetGone();
        } else if (locked != null && cur == null) {
            // fora da área carregada: mantém a trava por um tempo
            if (lostSince < 0) lostSince = s.nowMs;
            if (s.nowMs - lostSince > BotSettingsModule.i("target_lost_ms")) {
                locked = null; lostSince = -1;
                retargetAt = s.nowMs;
                CpvpBot.onTargetGone();
            }
        } else lostSince = -1;

        if (locked == null && s.nowMs >= retargetAt) {
            double max = BotSettingsModule.i("max_target_dist"), best = max * max;
            for (PlayerEntity p : s.world.getPlayers()) {
                if (p == s.self || p.getUuid().equals(s.self.getUuid()) || p.isSpectator() || !p.isAlive()) continue;
                double d = p.squaredDistanceTo(s.self);
                if (d < best) { best = d; cur = p; }
            }
            if (cur != null) { locked = cur.getUuid(); CpvpBot.onTargetChosen(cur); }
        }
        s.target = cur;
    }
}
