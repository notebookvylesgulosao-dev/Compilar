package dev.nyan.spearmace;

import dev.nyan.module.Modules;
import dev.nyan.module.SpearMaceSettingsModule;
import java.util.UUID;
import net.minecraft.entity.player.PlayerEntity;

/** Escolhe o jogador mais próximo e o mantém enquanto estiver vivo. */
public final class SmTarget {
    private UUID locked;
    private long lostSince = -1, retargetAt;

    public void reset() { locked = null; lostSince = -1; retargetAt = 0; }

    public void update(SmState s) {
        PlayerEntity cur = null;
        if (locked != null) for (PlayerEntity p : s.world.getPlayers()) if (p.getUuid().equals(locked)) { cur = p; break; }

        if (cur != null && (!cur.isAlive() || cur.getHealth() <= 0 || cur.isSpectator())) {
            locked = null; cur = null; lostSince = -1;
            retargetAt = s.nowMs + SpearMaceSettingsModule.i("retarget_ms");
            SpearMaceBot.onTargetGone();
        } else if (locked != null && cur == null) {
            if (lostSince < 0) lostSince = s.nowMs;
            if (s.nowMs - lostSince > 3000) { locked = null; lostSince = -1; retargetAt = s.nowMs; SpearMaceBot.onTargetGone(); }
        } else lostSince = -1;

        if (locked == null && s.nowMs >= retargetAt) {
            double max = SpearMaceSettingsModule.i("max_target_dist"), best = max * max;
            for (PlayerEntity p : s.world.getPlayers()) {
                if (p == s.self || p.getUuid().equals(s.self.getUuid()) || p.isSpectator() || !p.isAlive()) continue;
                double d = p.squaredDistanceTo(s.self);
                if (d < best) { best = d; cur = p; }
            }
            if (cur != null) { locked = cur.getUuid(); SpearMaceBot.onTargetChosen(cur); }
        }
        s.target = cur;
    }
}
