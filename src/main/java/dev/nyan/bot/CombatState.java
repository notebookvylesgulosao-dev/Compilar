package dev.nyan.bot;

import dev.nyan.module.BotSettingsModule;
import dev.nyan.module.Modules;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Máquina de estados do combate: decide o modo (Anchor, Safe Anchor, DTap ou corpo a corpo) analisando
 * distância, altura, itens e situação do alvo, e executa cada etapa respeitando os tempos em ms.
 * Nenhuma espera bloqueante: cada tick só verifica se "já deu o tempo" (SimulationState.nowMs).
 */
public final class CombatState {
    public enum Mode { IDLE, MELEE, ANCHOR, SAFE_ANCHOR, DTAP }
    public enum Step { NONE, PLACE_ANCHOR, PLACE_SHIELD, CHARGE, DETONATE, PLACE_OBSIDIAN, PLACE_CRYSTAL, BREAK_CRYSTAL, TAP, RECOVER }

    public Mode mode = Mode.IDLE;
    public Step step = Step.NONE;
    public double preferredRange = 3.0;

    private long stepStartMs, nextActionMs, nextAttackMs, nextDecideMs, tapReadyMs;
    private int retries, shieldIdx;
    private AnchorAnalyzer.Plan aPlan;
    private CrystalAnalyzer.Dtap dPlan;
    private EndCrystalEntity crystal;

    public void reset() {
        mode = Mode.IDLE; step = Step.NONE; nextActionMs = nextAttackMs = nextDecideMs = tapReadyMs = 0;
        aPlan = null; dPlan = null; crystal = null; retries = shieldIdx = 0;
    }

    // ------------------------------------------------------------------ tick

    public void update(SimulationState s) {
        double base = BotSettingsModule.i("range_x10") / 10.0;
        preferredRange = switch (mode) { case MELEE -> Math.min(base, 2.6); case DTAP -> base + 0.3; default -> base; };
        if (s.target == null) { if (mode != Mode.IDLE) toIdle(s); return; }

        boolean sequence = mode == Mode.ANCHOR || mode == Mode.SAFE_ANCHOR || mode == Mode.DTAP;
        if (!sequence && crystalOpportunity(s)) return;
        if (!sequence && s.nowMs >= nextDecideMs) decide(s);

        switch (mode) {
            case ANCHOR, SAFE_ANCHOR -> anchorStep(s);
            case DTAP -> dtapStep(s);
            case MELEE -> melee(s);
            default -> {}
        }
    }

    // ------------------------------------------------------------------ decisão

    private void decide(SimulationState s) {
        SkillTier t = SkillTier.current();
        nextDecideMs = s.nowMs + t.delay(150, 1.0);     // tiers menores decidem com menos frequência
        Loadout L = s.loadout;
        if (s.pearl.holdOff || s.crystal.threat != null) { setMode(s, Mode.IDLE); return; }   // sobreviver / esperar a pearl

        double maxSelf = BotSettingsModule.i("max_self_dmg"), minT = BotSettingsModule.i("min_target_dmg");
        double selfOk = Math.min(maxSelf, s.selfEffHealth - 1);

        // Estratégias liberadas pelo tier + estimativas de dano com o erro típico do tier
        boolean airborne = s.targetAirborne && s.airMs() >= BotSettingsModule.i("air_ms") * t.air;
        var d = s.crystal.dtap;
        boolean dtap = t.dtap && airborne && L.sword >= 0 && L.crystal >= 0 && d != null
                && t.perceive(d.targetDmg) >= minT && t.perceive(d.selfDmg) <= maxSelf
                && (L.obsidian >= 0 || d.obsidianExists);

        var A = s.anchor;
        var p = A.plan;
        boolean haveAnchor = p != null && L.anchor >= 0 && L.glowstone >= 0 && A.dimensionOk && !A.chargedNearSelf;
        double pTarget = haveAnchor ? t.perceive(p.targetDmg) : 0;
        double pSelf = haveAnchor ? t.perceive(p.selfDmg) : 0;
        double pShielded = haveAnchor ? t.perceive(p.selfDmgShielded) : 0;
        boolean normal = t.anchor && haveAnchor && pTarget >= minT && pSelf <= selfOk;
        boolean safe = t.safeAnchor && haveAnchor && !p.shield.isEmpty() && p.shieldSlot >= 0
                && pTarget >= minT && pShielded <= selfOk;

        Mode pick = switch (BotSettingsModule.i("mode")) {
            case 1 -> normal ? Mode.ANCHOR : Mode.MELEE;
            case 2 -> safe ? Mode.SAFE_ANCHOR : Mode.MELEE;
            case 3 -> dtap ? Mode.DTAP : Mode.MELEE;
            default -> dtap ? Mode.DTAP
                    : safe && (!normal || pSelf > t.safeBias * selfOk) ? Mode.SAFE_ANCHOR
                    : normal ? Mode.ANCHOR : Mode.MELEE;
        };

        // alvo acabou de gastar o totem e está sem outro à vista: pressão com a espada
        var T = s.totem;
        if (T.popWindow && T.targetExposed && L.sword >= 0 && s.targetHealth <= 8 && s.position.hDist <= 3.6) pick = Mode.MELEE;

        if (pick != mode) setMode(s, pick);
    }

    private void setMode(SimulationState s, Mode m) {
        if (m == mode) return;
        mode = m; stepStartMs = s.nowMs; retries = 0; shieldIdx = 0; crystal = null;
        nextActionMs = Math.max(nextActionMs, s.nowMs + BotSettingsModule.ms("reaction_ms"));
        switch (m) {
            case ANCHOR, SAFE_ANCHOR -> { aPlan = s.anchor.plan; step = Step.PLACE_ANCHOR; }
            case DTAP -> { dPlan = s.crystal.dtap; step = dPlan.obsidianExists ? Step.PLACE_CRYSTAL : Step.PLACE_OBSIDIAN; }
            default -> step = Step.NONE;
        }
        if (m != Mode.IDLE && m != Mode.MELEE) Modules.NOTIFICATIONS.push("CPvP: " + label(m));
    }

    private static String label(Mode m) {
        return switch (m) { case ANCHOR -> "Anchor"; case SAFE_ANCHOR -> "Safe Anchor"; case DTAP -> "DTap"; case MELEE -> "Melee"; default -> "Idle"; };
    }

    private void toIdle(SimulationState s) {
        mode = Mode.IDLE; step = Step.NONE; crystal = null;
        nextDecideMs = Math.max(nextDecideMs, s.nowMs + BotSettingsModule.ms("reaction_ms"));
    }

    private void fail(SimulationState s, String why) {
        Modules.NOTIFICATIONS.push("CPvP: " + why);
        toIdle(s);
        nextDecideMs = s.nowMs + 3L * BotSettingsModule.ms("reaction_ms") + 200;
    }

    // ------------------------------------------------------------------ utilitários

    private void aim(Vec3d p) { CpvpBot.CAMERA.aim(p, CameraController.PRIO_ACTION); }

    /** Pode agir agora? (nenhuma ação neste tick, tempo vencido, câmera alinhada). */
    private boolean ready(SimulationState s) {
        return !s.actionDone && s.nowMs >= nextActionMs
                && CpvpBot.CAMERA.aligned(s, BotSettingsModule.i("aim_tol") * SkillTier.current().aimTol);
    }

    /** Garante o slot na mão; a troca consome swap_ms antes da próxima ação. */
    private boolean equip(SimulationState s, int slot) {
        if (slot < 0) return false;
        if (s.self.getInventory().getSelectedSlot() == slot) return true;
        Actions.select(s, slot);
        nextActionMs = s.nowMs + BotSettingsModule.ms("swap_ms");
        return false;
    }

    private void advance(SimulationState s, Step next, String delayKey) {
        step = next; stepStartMs = s.nowMs; retries = 0;
        nextActionMs = Math.max(nextActionMs, s.nowMs + BotSettingsModule.ms(delayKey));
    }

    private boolean timedOut(SimulationState s) {
        return s.nowMs - stepStartMs > BotSettingsModule.i("step_timeout_ms") * Math.max(1.0, SkillTier.current().time);
    }

    // ------------------------------------------------------------------ corpo a corpo / cristais

    private void melee(SimulationState s) {
        SkillTier t = SkillTier.current();
        CpvpBot.CAMERA.aim(s.targetBody(1.5 * t.lead), CameraController.PRIO_DEFAULT + 1);
        if (s.loadout.sword < 0) return;
        double dist = Geo.distToBox(s.selfEye, s.target.getBoundingBox());
        if (dist > Actions.ATTACK_REACH - t.reach || s.nowMs < nextAttackMs) return;
        if (s.self.getAttackCooldownProgress(0.5f) < t.cooldown) return;
        if (ready(s) && equip(s, s.loadout.sword)) {
            Actions.attack(s, s.target);
            nextAttackMs = s.nowMs + BotSettingsModule.ms("attack_ms");
        }
    }

    /** Quebra cristais (do alvo ou meus) que ferem o alvo e são seguros para mim. */
    private boolean crystalOpportunity(SimulationState s) {
        EndCrystalEntity c = s.crystal.bestBreak;
        if (c == null) return false;
        Vec3d center = c.getBoundingBox().getCenter();
        aim(center);
        if (ready(s) && equip(s, s.loadout.sword >= 0 ? s.loadout.sword : s.loadout.detonator)) {
            Actions.attack(s, c);
            nextActionMs = s.nowMs + BotSettingsModule.ms("crystal_ms");
            nextAttackMs = Math.max(nextAttackMs, s.nowMs + BotSettingsModule.ms("attack_ms"));
        }
        return true;
    }

    // ------------------------------------------------------------------ Anchor / Safe Anchor

    private void anchorStep(SimulationState s) {
        if (aPlan == null || timedOut(s)) { fail(s, aPlan == null ? "sem plano" : "tempo esgotado"); return; }
        if (s.crystal.threat != null) { fail(s, "cristal perigoso"); return; }
        Loadout L = s.loadout;
        boolean safeMode = mode == Mode.SAFE_ANCHOR;
        BlockState st = s.world.getBlockState(aPlan.anchor);
        boolean placed = st.isOf(Blocks.RESPAWN_ANCHOR);
        int charges = placed ? st.get(RespawnAnchorBlock.CHARGES) : 0;

        switch (step) {
            case PLACE_ANCHOR -> {
                if (placed) { advance(s, safeMode ? Step.PLACE_SHIELD : Step.CHARGE, safeMode ? "place_ms" : "charge_ms"); return; }
                if (!st.isReplaceable()) { fail(s, "posição ocupada"); return; }
                aim(Actions.faceCenter(aPlan.support, aPlan.face));
                if (ready(s) && equip(s, L.anchor)) {
                    Actions.useOnBlock(s, aPlan.support, aPlan.face);
                    nextActionMs = s.nowMs + BotSettingsModule.ms("place_ms");
                    if (++retries > 4) fail(s, "não consegui colocar");
                }
            }
            case PLACE_SHIELD -> {
                if (!placed) { fail(s, "anchor sumiu"); return; }
                while (shieldIdx < aPlan.shield.size() && Geo.solid(s.world, aPlan.shield.get(shieldIdx).pos())) shieldIdx++;
                if (shieldIdx >= aPlan.shield.size()) { advance(s, Step.CHARGE, "charge_ms"); return; }
                var cell = aPlan.shield.get(shieldIdx);
                if (!s.world.getBlockState(cell.pos()).isReplaceable()) { fail(s, "proteção bloqueada"); return; }
                aim(Actions.faceCenter(cell.support(), cell.face()));
                if (ready(s) && equip(s, aPlan.shieldSlot)) {
                    Actions.useOnBlock(s, cell.support(), cell.face());
                    nextActionMs = s.nowMs + BotSettingsModule.ms("place_ms");
                    if (++retries > 6) fail(s, "não consegui proteger");
                }
            }
            case CHARGE -> {
                if (!placed) { fail(s, "anchor sumiu"); return; }
                if (charges >= 1) { advance(s, Step.DETONATE, "detonate_ms"); return; }
                Direction f = Actions.faceToward(s, aPlan.anchor);
                aim(Actions.faceCenter(aPlan.anchor, f));
                if (ready(s) && equip(s, L.glowstone)) {
                    Actions.useOnBlock(s, aPlan.anchor, f);
                    nextActionMs = s.nowMs + BotSettingsModule.ms("charge_ms");
                    if (++retries > 4) fail(s, "não consegui carregar");
                }
            }
            case DETONATE -> {
                if (!placed) { toIdle(s); return; }                       // já explodiu
                double selfOk = Math.min(BotSettingsModule.i("max_self_dmg"), s.selfEffHealth - 1);
                Direction f = Actions.faceToward(s, aPlan.anchor);
                aim(Actions.faceCenter(aPlan.anchor, f));
                if (AnchorAnalyzer.dmgSelf(s, aPlan.anchor) > selfOk) return;                              // inseguro: espera/timeout
                if (AnchorAnalyzer.dmgTarget(s, aPlan.anchor) < BotSettingsModule.i("min_target_dmg")) return;  // alvo fora do raio
                if (ready(s) && equip(s, L.detonator)) {
                    Actions.useOnBlock(s, aPlan.anchor, f);
                    nextActionMs = s.nowMs + BotSettingsModule.ms("detonate_ms");
                    step = Step.RECOVER; stepStartMs = s.nowMs;
                }
            }
            case RECOVER -> {
                if (s.nowMs < nextActionMs) return;
                if (placed && charges > 0 && ++retries <= 3) { step = Step.DETONATE; stepStartMs = s.nowMs; }
                else toIdle(s);
            }
            default -> toIdle(s);
        }
    }

    // ------------------------------------------------------------------ DTap

    private void dtapStep(SimulationState s) {
        if (dPlan == null || timedOut(s)) { fail(s, dPlan == null ? "sem plano" : "tempo esgotado"); return; }
        Loadout L = s.loadout;
        switch (step) {
            case PLACE_OBSIDIAN -> {
                BlockState st = s.world.getBlockState(dPlan.obsidian);
                if (st.isOf(Blocks.OBSIDIAN) || st.isOf(Blocks.BEDROCK)) { advance(s, Step.PLACE_CRYSTAL, "place_ms"); return; }
                if (!st.isReplaceable()) { fail(s, "posição ocupada"); return; }
                aim(Actions.faceCenter(dPlan.support, Direction.UP));
                if (ready(s) && equip(s, L.obsidian)) {
                    Actions.useOnBlock(s, dPlan.support, Direction.UP);
                    nextActionMs = s.nowMs + BotSettingsModule.ms("place_ms");
                    if (++retries > 4) fail(s, "não consegui colocar");
                }
            }
            case PLACE_CRYSTAL -> {
                List<EndCrystalEntity> found = s.world.getEntitiesByClass(EndCrystalEntity.class,
                        new Box(dPlan.crystalCenter, dPlan.crystalCenter).expand(0.6), e -> e.isAlive());
                if (!found.isEmpty()) { crystal = found.get(0); advance(s, Step.BREAK_CRYSTAL, "crystal_ms"); return; }
                aim(Actions.faceCenter(dPlan.obsidian, Direction.UP));
                if (ready(s) && equip(s, L.crystal)) {
                    Actions.useOnBlock(s, dPlan.obsidian, Direction.UP);
                    nextActionMs = s.nowMs + BotSettingsModule.ms("crystal_ms");
                    if (++retries > 4) fail(s, "não consegui colocar o cristal");
                }
            }
            case BREAK_CRYSTAL -> {
                if (crystal == null || !crystal.isAlive()) { startTap(s); return; }   // já explodiu (alguém bateu)
                Vec3d c = crystal.getBoundingBox().getCenter();
                aim(c);
                double selfOk = Math.min(BotSettingsModule.i("max_self_dmg"), s.selfEffHealth - 1);
                double self = Blast.estimate(s.world, Blast.CRYSTAL_POWER, crystal.getEntityPos(), crystal.getBlockPos(), s.self, null);
                double tgt = Blast.estimate(s.world, Blast.CRYSTAL_POWER, crystal.getEntityPos(), crystal.getBlockPos(), s.target, null);
                if (self > selfOk || tgt < BotSettingsModule.i("min_target_dmg")) return;   // espera o alvo/posição melhorar
                if (s.selfEye.distanceTo(c) > Actions.ATTACK_REACH + 0.3) return;            // o movimento aproxima
                if (ready(s) && equip(s, L.sword >= 0 ? L.sword : L.detonator)) {
                    Actions.attack(s, crystal);
                    startTap(s);
                }
            }
            case TAP -> {
                SkillTier t = SkillTier.current();
                aim(s.targetBody(1.5 * t.lead));
                boolean reach = Geo.distToBox(s.selfEye, s.target.getBoundingBox()) <= Actions.ATTACK_REACH - t.reach;
                boolean charged = s.self.getAttackCooldownProgress(0.5f) >= t.cooldown - 0.07f;
                boolean late = s.nowMs >= tapReadyMs + Math.round(2L * BotSettingsModule.i("dtap_ms") * Math.max(1.0, t.time));
                if (s.nowMs >= tapReadyMs && reach && (charged || late) && ready(s) && equip(s, L.sword)) {
                    Actions.attack(s, s.target);
                    nextAttackMs = s.nowMs + BotSettingsModule.ms("attack_ms");
                    toIdle(s);
                } else if (s.nowMs - stepStartMs > Math.round(BotSettingsModule.i("dtap_ms") * 3L * Math.max(1.0, t.time)) + 600) toIdle(s);
            }
            default -> toIdle(s);
        }
    }

    private void startTap(SimulationState s) {
        step = Step.TAP; stepStartMs = s.nowMs;
        tapReadyMs = s.nowMs + BotSettingsModule.ms("dtap_ms");
        nextActionMs = s.nowMs + BotSettingsModule.ms("crystal_ms");
    }
}
