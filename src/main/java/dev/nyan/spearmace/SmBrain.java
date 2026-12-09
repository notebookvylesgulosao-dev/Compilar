package dev.nyan.spearmace;

import dev.nyan.bot.Geo;
import dev.nyan.bot.Spears;
import dev.nyan.module.SpearMaceSettingsModule;
import dev.nyan.nav.AttackKey;
import dev.nyan.nav.SkyTeleport;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Decisões do Spear Mace Bot (reescrito). Prioridade a cada tick, no máximo uma interação por tick:
 *  1. Mace Swap (golpe ao cair sobre o alvo)   2. Recuperação (Pearl para baixo)   3. Sky Teleport (Pearl + Wind para cima)
 *  4. Spear (golpe frontal com Attack/Destroy) 5. Ciclo de Spear Swap (altura / aproximação / fuga)
 * Depois: movimento desejado (a rota real é resolvida pelo Navigator no SmMovement) e defesa com escudo.
 * Ataque com Spear: sempre o botão Attack/Destroy. Use Item só para Pearl, Wind Charge e escudo.
 */
public final class SmBrain {
    private enum Phase { NONE, PREJUMP, SPEAR_IN, WIND_IN, THROW, JUMP, SPEAR_OUT, REC_SELECT, REC_THROW, SKY }

    private Phase phase = Phase.NONE;
    private long phaseAt, leftGroundAt = -1, lastWind, lastPearl, lastAttack, lastJab, lastSky, nextCycleAt, groundSince = -1;
    private long shieldAt, maceAt, maceAttackAt, swapReadyAt, strafeUntil;
    private boolean approach, away, groundStart, shieldUp, maceActive, maceAttacked, ownPearl;
    /** Definidos pelo {@link SmSurvival} a cada tick: fugir do alvo / mãos ocupadas comendo ou bebendo. */
    public boolean retreat, handsBusy;
    public String sPt = "", sEn = "";
    private int chain, maceRestore = -1, recRestore = -1;
    private double strafe = 1;
    private String statusPt = "—", statusEn = "—";
    private final SkyTeleport sky = new SkyTeleport();

    private static int c(String key) { return SpearMaceSettingsModule.i(key); }

    public String status(boolean english) { return english ? statusEn : statusPt; }

    private void status(String pt, String en) { statusPt = pt; statusEn = en; }

    public void reset() {
        phase = Phase.NONE; maceActive = false; maceAttacked = false; chain = 0; shieldUp = false;
        leftGroundAt = -1; groundSince = -1; nextCycleAt = 0; maceRestore = recRestore = -1;
        sky.abort(MinecraftClient.getInstance().player);
        status("—", "—");
    }

    /** Pausa (GUI aberta) ou desligar: solta o escudo e abandona qualquer sequência. */
    public void release(MinecraftClient mc) {
        if (shieldUp && mc != null) {
            shieldUp = false;
            mc.options.useKey.setPressed(false);
            if (mc.player != null && mc.player.isUsingItem() && mc.interactionManager != null)
                mc.interactionManager.stopUsingItem(mc.player);
        }
        if (mc != null) sky.abort(mc.player);
        phase = Phase.NONE; maceActive = false; maceAttacked = false;
    }

    // ------------------------------------------------------------------ tick

    public void update(SmState s) {
        s.move.reset();
        if (s.target == null) {
            release(s.mc);
            if (handsBusy) status(sPt, sEn); else status("Sem alvo", "No target");
            return;
        }
        ownPearl = ownPearlInFlight(s);
        if (s.onGround) { if (groundSince < 0) groundSince = s.nowMs; } else groundSince = -1;
        if (groundSince >= 0 && s.nowMs - groundSince > 1000 && phase == Phase.NONE) chain = 0;

        boolean busy;
        if (handsBusy) {            // comendo/bebendo: nada de trocar item, usar item ou levantar escudo
            dropShield(s);
            sky.abort(s.self);
            phase = Phase.NONE; maceActive = false; maceAttacked = false; maceRestore = recRestore = -1;
            busy = true;
        } else {
            busy = strike(s) || recover(s) || skyTeleport(s) || jab(s) || cycle(s);
        }
        navigate(s);
        if (!handsBusy) shield(s, busy);
        if (retreat || handsBusy) status(sPt, sEn);
    }

    // ------------------------------------------------------------------ utilidades

    private static void select(SmState s, int slot) {
        if (slot >= 0 && slot < 9 && s.self.getInventory().getSelectedSlot() != slot) s.self.getInventory().setSelectedSlot(slot);
    }

    private boolean cooling(SmState s, Item item) {
        return s.self.getItemCooldownManager().isCoolingDown(item.getDefaultStack());
    }

    private void dropShield(SmState s) {
        if (!shieldUp) return;
        shieldUp = false;
        s.mc.options.useKey.setPressed(false);
        if (s.self.isUsingItem()) s.mc.interactionManager.stopUsingItem(s.self);
    }

    /** Use Item (só Pearl / Wind Charge). */
    private void useItem(SmState s) {
        dropShield(s);
        s.mc.interactionManager.interactItem(s.self, Hand.MAIN_HAND);
        s.self.swingHand(Hand.MAIN_HAND);
        s.actionDone = true;
    }

    /** Golpe da Mace/espada (ataque direto na entidade). */
    private void hitEntity(SmState s) {
        dropShield(s);
        Spears.attack(s.mc, s.self, s.target);
        s.self.swingHand(Hand.MAIN_HAND);
        s.actionDone = true;
    }

    private boolean needBackstab(SmState s) { return c("backstab") == 1 && (s.tBlocking || s.tShield); }

    private boolean ownPearlInFlight(SmState s) {
        Box box = s.self.getBoundingBox().expand(96);
        for (EnderPearlEntity e : s.world.getEntitiesByClass(EnderPearlEntity.class, box, x -> x.isAlive())) {
            var o = e.getOwner();
            if (o != null && o.getUuid().equals(s.self.getUuid())) return true;
        }
        return false;
    }

    /** A mira atual (já suavizada) acerta o alvo dentro do alcance, sem bloco no caminho? */
    private boolean inReach(SmState s, double reach) {
        Vec3d eye = s.eye, end = eye.add(s.self.getRotationVec(1.0f).multiply(reach));
        var hit = s.target.getBoundingBox().raycast(eye, end);
        return hit.isPresent() && !Geo.blocked(s.world, eye, hit.get(), null, null);
    }

    private void advance(Phase p, long now) { phase = p; phaseAt = now; }

    // ------------------------------------------------------------------ 1. Mace Swap

    private boolean strike(SmState s) {
        var L = s.loadout;
        long now = s.nowMs;
        if (L.mace < 0) { if (maceActive) endMace(s); return false; }
        if (retreat && !maceActive) return false;
        boolean ok = s.fall > 1.5 && s.falling && s.above >= c("min_above") && (!needBackstab(s) || s.behind);
        double prep = 3.0 + Math.max(0, -s.vel.y) * 2.5 + 1.0;   // começa a trocar um pouco antes do alcance

        if (!maceActive) {
            if (!(ok && s.dist3 <= prep)) return false;
            sky.abort(s.self);
            phase = Phase.NONE;
            int cur = s.self.getInventory().getSelectedSlot();
            maceRestore = cur != L.mace ? cur : L.spear;
            select(s, L.mace);
            maceActive = true; maceAttacked = false; maceAt = now;
            swapReadyAt = now + c("swap_ms");
            status("Mace Swap", "Mace Swap");
        }
        if (!maceAttacked) {
            if (ok && now >= swapReadyAt && now - lastAttack >= c("attack_gap_ms") && !s.actionDone && inReach(s, 3.0)) {
                hitEntity(s);
                maceAttacked = true; maceAttackAt = now; lastAttack = now;
                status("Ataque Mace", "Mace hit");
            } else if (now - maceAt > c("step_timeout_ms") || (!s.falling && now - maceAt > 200)) {
                endMace(s);
                return false;
            }
        } else if (now - maceAttackAt >= c("mace_hold_ms")) {
            endMace(s);
            return false;
        }
        return true;
    }

    private void endMace(SmState s) {
        if (maceRestore >= 0) select(s, maceRestore);
        maceActive = false; maceAttacked = false; chain = 0;
        nextCycleAt = s.nowMs;
    }

    // ------------------------------------------------------------------ 2. Recuperação (Pearl para baixo)

    private boolean recover(SmState s) {
        var L = s.loadout;
        long now = s.nowMs;
        if (phase == Phase.REC_SELECT || phase == Phase.REC_THROW) return runRecover(s);
        if (phase != Phase.NONE || c("recovery") != 1 || maceActive || L.pearl < 0 || s.onGround || !s.falling) return false;
        if (ownPearl || now - lastPearl < c("pearl_gap_ms") || cooling(s, Items.ENDER_PEARL)) return false;
        double fallDmg = s.fall + s.groundGap - 3.0;
        boolean lethal = s.hp > 5.5 && fallDmg >= s.hp - 0.5;
        if ((s.fall < c("recover_fall") || s.hp <= c("pearl_min_hp")) && !lethal) return false;
        if (s.groundGap < 2.5 || s.groundGap > 90) return false;
        if (softLanding(s) || fallDmg < 6.5) return false;
        boolean strikeSoon = !retreat && L.mace >= 0 && s.above >= c("min_above") && (!needBackstab(s) || s.behind)
                && s.dist3 <= 5.0 + Math.max(0, -s.vel.y) * 3;
        if (strikeSoon) return false;
        recRestore = s.self.getInventory().getSelectedSlot();
        advance(Phase.REC_SELECT, now);
        status("Recuperação (pearl)", "Recovery (pearl)");
        return runRecover(s);
    }

    private boolean softLanding(SmState s) {
        BlockPos g = Geo.groundBelow(s.world, s.pos.x, s.pos.y - 0.01, s.pos.z, 90);
        if (g == null) return true;
        BlockState st = s.world.getBlockState(g);
        return !s.world.getFluidState(g.up()).isEmpty() || st.isOf(Blocks.SLIME_BLOCK) || st.isOf(Blocks.HAY_BLOCK)
                || s.world.getBlockState(g.up()).isOf(Blocks.COBWEB);
    }

    private boolean runRecover(SmState s) {
        var L = s.loadout;
        long now = s.nowMs;
        if (L.pearl < 0 || s.onGround || now - phaseAt > c("step_timeout_ms")) { finishRecover(s); return false; }
        select(s, L.pearl);
        if (phase == Phase.REC_SELECT) {
            if (now - phaseAt >= c("swap_ms")) advance(Phase.REC_THROW, now);
        } else if (!s.actionDone && !cooling(s, Items.ENDER_PEARL) && s.self.getMainHandStack().isOf(Items.ENDER_PEARL)) {
            SpearMaceBot.CAMERA.snap(s.self, s.eye.add(0, -8, 0));
            useItem(s);
            lastPearl = now;
            finishRecover(s);
            return false;
        }
        return true;
    }

    private void finishRecover(SmState s) {
        if (recRestore >= 0) select(s, recRestore);
        recRestore = -1;
        phase = Phase.NONE;
        nextCycleAt = s.nowMs + 100;
    }

    // ------------------------------------------------------------------ 3. Sky Teleport (Pearl + Wind Charge para cima)

    private boolean skyTeleport(SmState s) {
        var L = s.loadout;
        long now = s.nowMs;
        if (phase == Phase.SKY) {
            boolean more = sky.tick(s.mc, s.self, now, c("swap_ms"), c("sky_wind_delay_ms"), c("step_timeout_ms"));
            s.actionDone = true;
            if (!more) {
                phase = Phase.NONE;
                lastSky = lastPearl = now;
                lastWind = now;
                nextCycleAt = now + 150;
            }
            return more;
        }
        if (phase != Phase.NONE || c("sky_pearl") != 1 || retreat || maceActive) return false;
        if (L.pearl < 0 || L.wind < 0 || L.windCount <= 0 || ownPearl || s.actionDone) return false;
        if (now - lastSky < c("sky_gap_ms") || now - lastPearl < c("pearl_gap_ms") || now - lastWind < c("wind_gap_ms")) return false;
        if (cooling(s, Items.ENDER_PEARL) || cooling(s, Items.WIND_CHARGE) || s.hp <= c("pearl_min_hp")) return false;
        if (s.horiz > c("approach_dist") || s.above >= c("boost_below")) return false;
        if (c("want_above") - s.above < c("sky_min_gain")) return false;
        if (!s.onGround && s.groundGap > 2.0) return false;
        sky.start(L.pearl, L.wind, s.self.getInventory().getSelectedSlot() == L.pearl || s.self.getInventory().getSelectedSlot() == L.wind ? L.spear : s.self.getInventory().getSelectedSlot(), now);
        advance(Phase.SKY, now);
        status("Sky Teleport", "Sky Teleport");
        return skyTeleport(s);
    }

    // ------------------------------------------------------------------ 4. Spear (golpe frontal com Attack/Destroy)

    private boolean jab(SmState s) {
        var L = s.loadout;
        long now = s.nowMs;
        if (!L.realSpear || L.spear < 0 || retreat || maceActive || phase != Phase.NONE || s.actionDone) return false;
        if (s.dist3 > 3.0 || now - lastJab < c("attack_gap_ms") || (needBackstab(s) && !s.behind)) return false;
        if (s.self.getAttackCooldownProgress(0.5f) < 0.9f || !inReach(s, 3.2)) return false;
        if (s.self.getInventory().getSelectedSlot() != L.spear || !Spears.isSpear(s.self.getMainHandStack())) {
            select(s, L.spear);          // o clique vem no tick seguinte, com a troca já sincronizada
            s.actionDone = true;
            return true;
        }
        dropShield(s);
        if (!AttackKey.press(s.mc)) return false;
        lastJab = now;
        s.actionDone = true;
        status("Ataque Spear", "Spear hit");
        return true;
    }

    // ------------------------------------------------------------------ 5. Ciclo de Spear Swap (altura / aproximação / fuga)

    private boolean cycle(SmState s) {
        if (phase == Phase.NONE && !startCycle(s)) return false;
        return runCycle(s);
    }

    private boolean startCycle(SmState s) {
        var L = s.loadout;
        long now = s.nowMs;
        if (L.wind < 0 || L.windCount <= 0) { status("Sem Wind Charge", "No Wind Charge"); return false; }
        if (ownPearl || now < nextCycleAt) return false;
        if (now - lastWind < c("wind_gap_ms") || cooling(s, Items.WIND_CHARGE)) return false;
        boolean ground = s.onGround;
        double boostGap = c("boost_gap_x10") / 10.0;
        // No ar só vale repetir o swap perto de uma superfície: a explosão do Wind Charge só empurra a ~2 blocos.
        if (!ground && !(s.groundGap <= boostGap && s.vel.y <= 0.2)) return false;
        if (!ground && chain >= c("max_chain")) return false;
        if (retreat) {
            if (!ground && chain >= 2) return false;       // poucos swaps no ar: não ganhar altura demais
            approach = false; away = true; groundStart = ground;
            if (ground) chain = 0;
            leftGroundAt = -1;
            advance(ground ? Phase.PREJUMP : Phase.SPEAR_IN, now);
            status(ground ? "Fuga (swap chão)" : "Fuga (swap ar)", ground ? "Retreat (ground swap)" : "Retreat (air swap)");
            return true;
        }
        away = false;
        boolean far = s.horiz > c("approach_dist");
        boolean low = s.above < c("boost_below");
        if (!far && !low) return false;
        approach = far;
        groundStart = ground;
        if (ground) chain = 0;
        leftGroundAt = -1;
        advance(ground ? Phase.PREJUMP : Phase.SPEAR_IN, now);
        if (far) status(ground ? "Aproximação (swap chão)" : "Aproximação (swap ar)", ground ? "Approach (ground swap)" : "Approach (air swap)");
        else status(ground ? "Spear Swap (chão)" : "Spear Swap (ar)", ground ? "Spear Swap (ground)" : "Spear Swap (air)");
        return true;
    }

    private void abortCycle(SmState s) {
        if (s.loadout.spear >= 0) select(s, s.loadout.spear);
        phase = Phase.NONE;
        nextCycleAt = s.nowMs + 250;
    }

    private boolean runCycle(SmState s) {
        long now = s.nowMs;
        if (now - phaseAt > c("step_timeout_ms")) { abortCycle(s); return false; }
        boolean again;
        int guard = 0;
        do { again = stepCycle(s, now); } while (again && ++guard < 6 && phase != Phase.NONE);
        return phase != Phase.NONE;
    }

    /** Um passo da máquina de estados; true = a fase mudou e vale reavaliar no mesmo tick. */
    private boolean stepCycle(SmState s, long now) {
        var L = s.loadout;
        long swap = c("swap_ms");
        switch (phase) {
            case PREJUMP -> {        // só no chão: pula antes de iniciar o ciclo
                if (s.onGround) { s.move.jump = true; return false; }
                leftGroundAt = now;
                advance(Phase.SPEAR_IN, now);
                return true;
            }
            case SPEAR_IN -> {       // 1) Spear
                if (L.spear >= 0) select(s, L.spear);
                if (now - phaseAt >= c("spear_hold_ms")) { advance(Phase.WIND_IN, now); return true; }
            }
            case WIND_IN -> {        // 2) Wind Charge na mão
                if (L.wind < 0 || L.windCount <= 0) { abortCycle(s); return false; }
                select(s, L.wind);
                if (now - phaseAt >= swap) { advance(Phase.THROW, now); return true; }
            }
            case THROW -> {          // 3) lança no chão sob os pés (ou atrás/à frente, na aproximação/fuga)
                select(s, L.wind);
                boolean cool = cooling(s, Items.WIND_CHARGE) || now - lastWind < c("wind_gap_ms");
                boolean timed = !groundStart || (leftGroundAt >= 0 && now - leftGroundAt >= c("jump_wait_ms"));
                boolean near = s.groundGap <= c("boost_gap_x10") / 10.0 + 0.7;
                if (!cool && timed && near && now - phaseAt >= swap && !s.actionDone && s.self.getMainHandStack().isOf(Items.WIND_CHARGE)) {
                    SpearMaceBot.CAMERA.snap(s.self, windAim(s));
                    useItem(s);
                    lastWind = now;
                    chain++;
                    advance(Phase.JUMP, now);
                    return true;
                }
            }
            case JUMP -> {           // 4) pulo (só se ainda estiver no chão)
                if (s.onGround) s.move.jump = true;
                advance(Phase.SPEAR_OUT, now);
                return true;
            }
            case SPEAR_OUT -> {      // 5) volta à Spear
                if (L.spear >= 0) select(s, L.spear);
                if (now - phaseAt >= swap) { phase = Phase.NONE; nextCycleAt = now; return false; }
            }
            default -> { }
        }
        return false;
    }

    /** Ponto do chão para o Wind Charge: sob os pés (altura) ou atrás/à frente dos pés (aproximação/fuga). */
    private Vec3d windAim(SmState s) {
        double gy = s.pos.y - Math.min(s.groundGap, 6);
        if (!approach && !away) return new Vec3d(s.pos.x, gy, s.pos.z);
        Vec3d f = new Vec3d(s.tPos.x - s.pos.x, 0, s.tPos.z - s.pos.z);
        double len = f.length();
        f = len < 1e-3 ? Vec3d.ZERO : f.multiply(1 / len);
        double back = c("approach_back") / 10.0;
        double sign = away ? 1 : -1;      // aproximação: atrás dos pés (empurra para o alvo); fuga: à frente (empurra para longe)
        return new Vec3d(s.pos.x + sign * f.x * back, gy, s.pos.z + sign * f.z * back);
    }

    // ------------------------------------------------------------------ movimento desejado

    /**
     * Só define a direção QUE O BOT QUER seguir (e o pulo do bunny hop). O caminho real (paredes, degraus, bordas,
     * travamento) é resolvido pelo Navigator em SmMovement.
     */
    private void navigate(SmState s) {
        var m = s.move;
        long now = s.nowMs;
        double lead = c("lead_ticks") + Math.min(10, Math.max(0, s.above) * 0.8);
        double tx = s.tPos.x + s.tVel.x * lead, tz = s.tPos.z + s.tVel.z * lead;
        Vec3d to = new Vec3d(tx - s.pos.x, 0, tz - s.pos.z);
        double d = to.length();
        Vec3d fwd = d > 1e-3 ? to.multiply(1 / d) : Vec3d.fromPolar(0, s.self.getYaw());
        Vec3d perp = new Vec3d(-fwd.z, 0, fwd.x);

        boolean over = s.above >= c("min_above");
        boolean hold = handsBusy && !retreat;
        double rad = retreat ? -1.0 : hold ? 0.0 : MathHelper.clamp((d - (over ? 0.6 : 5.5)) / 2.5, -1.0, 1.0);

        if (now >= strafeUntil) {
            strafe = -strafe;
            strafeUntil = now + (long) (c("strafe_ms") * (0.7 + ThreadLocalRandom.current().nextDouble() * 0.6));
        }
        double side = (hold ? 0.35 : 0.45) * strafe;
        if (!retreat && !hold && needBackstab(s) && !s.behind) {
            Vec3d r = new Vec3d(s.pos.x - s.tPos.x, 0, s.pos.z - s.tPos.z);
            Vec3d look = Vec3d.fromPolar(0, s.target.getYaw());
            double cross = r.x * -look.z - r.z * -look.x;
            side = Math.abs(cross) < 1e-3 ? strafe : -Math.signum(cross);
            status("Backstab", "Backstab");
        }

        Vec3d dir = fwd.multiply(rad).add(perp.multiply(side));
        double len = dir.length();
        if (len > 1) dir = dir.multiply(1 / len);
        else if (len < 0.6) dir = len < 1e-3 ? perp.multiply(side >= 0 ? 0.8 : -0.8) : dir.multiply(0.6 / len);   // nunca parado
        m.dir = dir;
        if (phase == Phase.NONE && !maceActive && s.onGround && !hold) m.jump = true;      // bunny hop
        m.sprint = true;
        if (phase == Phase.NONE && !maceActive && statusPt.startsWith("Sem")) { /* mantém o aviso de item */ }
        else if (phase == Phase.NONE && !maceActive && !retreat && !handsBusy && !statusPt.equals("Backstab"))
            status("Altura / posição", "Height / position");
    }

    // ------------------------------------------------------------------ defesa

    /**
     * Escudo na mão secundária + vantagem de altura. Levanta no ar, perto do alvo, fora de qualquer sequência.
     * Só segura o botão de uso com a Mace (ou espada) na mão principal: com Spear/Wind/Pearl o botão usaria o item principal.
     */
    private void shield(SmState s, boolean busy) {
        long now = s.nowMs;
        var L = s.loadout;
        boolean want = c("defense") == 1 && L.offhandShield && !busy && phase == Phase.NONE && !maceActive
                && !s.onGround && s.dist3 <= 4.5;
        if (shieldUp) {
            boolean keep = L.offhandShield && (want || now - shieldAt < c("shield_hold_ms"));
            if (!keep) dropShield(s);
            else s.mc.options.useKey.setPressed(true);
            return;
        }
        if (!want || s.actionDone || cooling(s, Items.SHIELD)) return;
        ItemStack held = s.self.getMainHandStack();
        boolean safeHeld = held.isEmpty() || held.isOf(Items.MACE) || Spears.isSword(held);
        if (!safeHeld) {
            if (L.mace >= 0) select(s, L.mace);
            return;
        }
        s.mc.interactionManager.interactItem(s.self, Hand.OFF_HAND);
        s.mc.options.useKey.setPressed(true);
        shieldUp = true; shieldAt = now;
        s.actionDone = true;
        status("Defesa (escudo)", "Defense (shield)");
    }
}
