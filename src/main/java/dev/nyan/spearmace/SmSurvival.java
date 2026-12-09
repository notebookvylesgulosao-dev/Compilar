package dev.nyan.spearmace;

import dev.nyan.Config;
import dev.nyan.bot.Loadout;
import dev.nyan.module.Modules;
import dev.nyan.module.SpearMaceSettingsModule;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import net.minecraft.util.Util;

/**
 * Camada de sobrevivência do Spear Mace Bot. Roda ANTES do {@link SmBrain} a cada tick e tem prioridade sobre ele.
 *
 *  1. Totem: sempre um Totem of Undying na mão secundária; se ele estourar, outro é equipado no mesmo tick em que
 *     o slot aparece vazio.
 *  2. Vida baixa (ou totem estourado): afasta-se do oponente com Spear Swap (o Wind Charge é lançado entre os pés e o
 *     alvo, empurrando para longe) e come Golden Apple. Com totem ou sem totem.
 *  3. Fome: faltando N pontos (padrão 3) come carne (ou Golden Apple), com a mesma fuga antes.
 *  4. Poções: no início de cada luta bebe uma unidade de cada poção benéfica do inventário.
 *
 * Prioridade: cura > fome > poções. Enquanto o bot come/bebe, o {@link SmBrain} fica com as mãos livres
 * desligadas ({@code handsBusy}); enquanto foge, ele só faz Spear Swaps de afastamento ({@code retreat}).
 */
public final class SmSurvival {
    private enum Need { NONE, HEAL, FOOD, POTION }
    private enum Step { NONE, SELECT, USE, HOLD }

    private record Pick(int slot, String exact, String group) {}
    private record PotionInfo(String group, String exact, int amp, int dur, int slot) {}

    /** Carnes (cozidas primeiro). Peixe, frango cru e carne podre ficam de fora (efeitos ruins / não é carne). */
    private static final Item[] MEAT = {
        Items.COOKED_BEEF, Items.COOKED_PORKCHOP, Items.COOKED_MUTTON, Items.COOKED_CHICKEN, Items.COOKED_RABBIT,
        Items.BEEF, Items.PORKCHOP, Items.MUTTON, Items.RABBIT
    };
    private static final long SAME_BATTLE_MS = 15_000;

    private static int c(String key) { return SpearMaceSettingsModule.i(key); }

    // ---- estado de decisão
    private Need need = Need.NONE;
    private boolean healing, popHeal;
    private boolean potionsArmed;
    private final Set<String> potionsDone = new HashSet<>();
    private UUID lastBattleId;
    private long lastBattleEndMs;
    private long retreatSince = -1, holdOffUntil, lastTotemMs;
    private boolean gaveUp, warnedNoTotem;

    // ---- consumo em andamento
    private Step step = Step.NONE;
    private Pick cur;
    private int slot = -1, countBefore, fails;
    private long stepAt, useAt;

    // ------------------------------------------------------------------ eventos

    public void reset() {
        release(MinecraftClient.getInstance());
        need = Need.NONE;
        healing = popHeal = potionsArmed = gaveUp = warnedNoTotem = false;
        potionsDone.clear();
        lastBattleId = null;
        lastBattleEndMs = 0;
        retreatSince = -1; holdOffUntil = 0; fails = 0;
    }

    /** Totem do próprio jogador estourou (status 35): cura obrigatória até a vida voltar ao seguro. */
    public void onSelfPop() { popHeal = true; healing = true; }

    /** Novo alvo = nova luta: arma a rodada de poções (a não ser que seja o mesmo alvo piscando). */
    public void onBattleStart(PlayerEntity p) {
        long now = Util.getMeasuringTimeMs();
        if (p.getUuid().equals(lastBattleId) && now - lastBattleEndMs < SAME_BATTLE_MS) return;
        lastBattleId = p.getUuid();
        potionsDone.clear();
        potionsArmed = c("potions") == 1;
    }

    public void onBattleEnd() {
        lastBattleEndMs = Util.getMeasuringTimeMs();
        potionsArmed = false;
    }

    /** Pausa (GUI aberta) ou desligado: solta o botão de uso e cancela a refeição em curso. */
    public void release(MinecraftClient mc) {
        if (step != Step.NONE && mc != null) {
            mc.options.useKey.setPressed(false);
            if (mc.player != null && mc.player.isUsingItem() && mc.interactionManager != null)
                mc.interactionManager.stopUsingItem(mc.player);
        }
        step = Step.NONE; slot = -1; cur = null;
    }

    // ------------------------------------------------------------------ tick

    public void update(SmState s) {
        SmBrain br = SpearMaceBot.BRAIN;
        br.retreat = false;
        br.handsBusy = false;
        if (c("survival") != 1) { release(s.mc); need = Need.NONE; return; }
        long now = s.nowMs;

        totem(s);

        // ---- o que o bot precisa agora
        PlayerInventory inv = s.self.getInventory();
        int gapple = findGapple(inv);
        int low = c("low_hp"), safe = Math.max(c("safe_hp"), low + 1);
        if (gapple < 0) { healing = false; popHeal = false; }
        else {
            if (popHeal && s.hp >= Math.max(safe, 14)) popHeal = false;
            if (s.hp <= low || popHeal) healing = true;
            else if (s.hp >= safe) healing = false;       // histerese: só volta a lutar com vida segura
        }
        boolean wantFood = 20 - s.self.getHungerManager().getFoodLevel() >= c("food_missing")
                && (findMeat(inv) >= 0 || find(inv, Items.GOLDEN_APPLE) >= 0);
        Pick potion = potionsArmed && c("potions") == 1 ? pickPotion(s) : null;
        if (potionsArmed && potion == null && step == Step.NONE) potionsArmed = false;   // nada (mais) para beber

        Need want = healing ? Need.HEAL : wantFood ? Need.FOOD : potion != null ? Need.POTION : Need.NONE;
        if (step != Step.NONE && want != need) {
            if (want == Need.HEAL) release(s.mc);       // a vida caiu no meio de outra ação: cura primeiro
            else want = need;                           // termina o que já começou
        }
        need = want;
        if (need == Need.NONE) { retreatSince = -1; gaveUp = false; return; }

        Pick p = step != Step.NONE ? cur : switch (need) {
            case HEAL -> pickItem(inv, gapple);
            case FOOD -> pickFood(inv);
            default -> potion;
        };
        if (p == null) return;

        // Caindo de muito alto: deixa a recuperação (pearl) do Brain agir em vez de comer no ar.
        if (fallEmergency(s)) { if (step != Step.NONE) release(s.mc); holdOffUntil = now + 1500; return; }
        if (step == Step.NONE && now < holdOffUntil) return;

        boolean near = s.target != null && s.dist3 < c("safe_dist");
        if (!near) { retreatSince = -1; gaveUp = false; }

        if (step == Step.NONE) {
            if (near && !gaveUp) {
                if (retreatSince < 0) retreatSince = now;
                if (now - retreatSince > c("retreat_s") * 1000L && s.dist3 > 4.5) gaveUp = true;   // melhor comer a 4,5+ blocos do que fugir para sempre
                else { br.retreat = true; label(br, need, true); return; }
            }
        } else if (s.target != null && s.dist3 < (gaveUp ? 3.5 : c("abort_dist"))) {
            release(s.mc);                              // o oponente chegou: cancela a refeição e foge de novo
            retreatSince = now; gaveUp = false;
            br.retreat = true; label(br, need, true);
            return;
        }

        br.handsBusy = true;
        label(br, need, false);
        consume(s, p);
    }

    private static void label(SmBrain br, Need n, boolean flee) {
        String pt, en;
        switch (n) {
            case HEAL -> { pt = "Cura (Golden Apple)"; en = "Healing (Golden Apple)"; }
            case FOOD -> { pt = "Comida"; en = "Eating"; }
            default -> { pt = "Poções"; en = "Potions"; }
        }
        br.sPt = (flee ? "Fuga: " : "") + pt;
        br.sEn = (flee ? "Retreat: " : "") + en;
    }

    private boolean fallEmergency(SmState s) {
        return !s.onGround && s.falling && s.fall >= c("recover_fall") && c("recovery") == 1 && s.loadout.pearl >= 0;
    }

    // ------------------------------------------------------------------ 1. Totem

    private void totem(SmState s) {
        PlayerEntity self = s.self;
        long now = s.nowMs;
        if (self.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) { warnedNoTotem = false; return; }
        PlayerInventory inv = self.getInventory();
        int src = -1;
        for (int i = 9; i < 36 && src < 0; i++) if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) src = i;   // inventário primeiro: não mexe na hotbar
        for (int i = 0; i < 9 && src < 0; i++) if (inv.getStack(i).isOf(Items.TOTEM_OF_UNDYING)) src = i;
        if (src < 0) {
            if (!warnedNoTotem && s.target != null) {
                warnedNoTotem = true;
                Modules.NOTIFICATIONS.push(Config.get().english ? "Spear Mace: NO TOTEM left" : "Spear Mace: SEM totem");
            }
            return;
        }
        if (s.actionDone || now - lastTotemMs < 50) return;
        // SWAP com o botão 40 = troca o slot com a mão secundária (inventário do jogador, syncId 0)
        s.mc.interactionManager.clickSlot(self.playerScreenHandler.syncId, Loadout.screenSlot(src), 40, SlotActionType.SWAP, self);
        lastTotemMs = now;
        s.actionDone = true;
    }

    // ------------------------------------------------------------------ localizar itens

    private static int find(PlayerInventory inv, Item item) {
        for (int i = 0; i < 36; i++) if (inv.getStack(i).isOf(item)) return i;   // hotbar (0-8) primeiro
        return -1;
    }

    private static int findGapple(PlayerInventory inv) {
        int g = find(inv, Items.GOLDEN_APPLE);
        return g >= 0 ? g : find(inv, Items.ENCHANTED_GOLDEN_APPLE);
    }

    private static int findMeat(PlayerInventory inv) {
        for (Item m : MEAT) { int i = find(inv, m); if (i >= 0) return i; }
        return -1;
    }

    private static Pick pickItem(PlayerInventory inv, int slot) {
        return slot < 0 ? null : new Pick(slot, Registries.ITEM.getId(inv.getStack(slot).getItem()).toString(), null);
    }

    private static Pick pickFood(PlayerInventory inv) {
        int m = findMeat(inv);
        return pickItem(inv, m >= 0 ? m : find(inv, Items.GOLDEN_APPLE));
    }

    // ------------------------------------------------------------------ poções

    /** Só poções benéficas, e nunca Slow Falling (zera a queda e estraga o golpe de Mace). */
    private PotionInfo analyze(SmState s, ItemStack st, int slot) {
        if (st.isEmpty() || !st.isOf(Items.POTION)) return null;
        PotionContentsComponent pc = st.get(DataComponentTypes.POTION_CONTENTS);
        if (pc == null) return null;
        String group = null;
        int amp = 0, dur = 0;
        for (StatusEffectInstance e : pc.getEffects()) {
            if (e.getEffectType().value().getCategory() != StatusEffectCategory.BENEFICIAL) return null;
            String id = e.getEffectType().getKey().map(k -> k.getValue().toString()).orElse("?");
            if (id.equals("minecraft:slow_falling")) return null;
            if (group == null) { group = id; amp = e.getAmplifier(); dur = e.getDuration(); }
        }
        if (group == null) return null;                                   // água, estranha, etc.
        if (group.equals("minecraft:instant_health") && s.self.getMaxHealth() - s.self.getHealth() < 6) return null;   // seria desperdício
        return new PotionInfo(group, group + "|" + amp + "|" + dur, amp, dur, slot);
    }

    /** Uma poção por tipo de efeito: se houver variantes (Speed I / Speed II), usa a mais forte. */
    private Pick pickPotion(SmState s) {
        PlayerInventory inv = s.self.getInventory();
        Map<String, PotionInfo> best = new LinkedHashMap<>();
        for (int i = 0; i < 36; i++) {
            PotionInfo pi = analyze(s, inv.getStack(i), i);
            if (pi == null || potionsDone.contains(pi.group())) continue;
            PotionInfo b = best.get(pi.group());
            if (b == null || pi.amp() > b.amp() || (pi.amp() == b.amp() && pi.dur() > b.dur())) best.put(pi.group(), pi);
        }
        if (best.isEmpty()) return null;
        PotionInfo pi = best.values().iterator().next();
        return new Pick(pi.slot(), pi.exact(), pi.group());
    }

    private String exactOf(SmState s, ItemStack st) {
        if (st.isEmpty()) return null;
        if (st.isOf(Items.POTION)) { PotionInfo pi = analyze(s, st, -1); return pi == null ? null : pi.exact(); }
        return Registries.ITEM.getId(st.getItem()).toString();
    }

    // ------------------------------------------------------------------ comer / beber

    /** Hotbar: slot que não é da Mace/Wind/Pearl/Spear; prefere vazio, depois um sem itens valiosos. */
    private int stagingSlot(SmState s) {
        SmLoadout L = s.loadout;
        PlayerInventory inv = s.self.getInventory();
        int best = -1, bestScore = -1;
        for (int i = 0; i < 9; i++) {
            if (i == L.mace || i == L.wind || i == L.pearl || i == L.spear) continue;
            ItemStack st = inv.getStack(i);
            int score = st.isEmpty() ? 3 : precious(st) ? 0 : 2;
            if (score > bestScore) { bestScore = score; best = i; }
        }
        return best;
    }

    private static boolean precious(ItemStack st) {
        return st.isOf(Items.TOTEM_OF_UNDYING) || st.isOf(Items.GOLDEN_APPLE) || st.isOf(Items.ENCHANTED_GOLDEN_APPLE)
                || st.isOf(Items.POTION) || st.isOf(Items.SPLASH_POTION) || st.isOf(Items.LINGERING_POTION)
                || st.get(DataComponentTypes.FOOD) != null;
    }

    private static void selectSlot(SmState s, int slot) {
        if (slot >= 0 && slot < 9) s.self.getInventory().setSelectedSlot(slot);
    }

    private void consume(SmState s, Pick p) {
        long now = s.nowMs;
        PlayerInventory inv = s.self.getInventory();
        MinecraftClient mc = s.mc;
        switch (step) {
            case NONE -> {
                cur = p;
                if (p.slot() < 9) {
                    slot = p.slot();
                } else {                                   // está no inventário: traz para a hotbar
                    if (s.actionDone) return;
                    int st = stagingSlot(s);
                    if (st < 0) { giveUp(s); return; }
                    mc.interactionManager.clickSlot(s.self.playerScreenHandler.syncId, Loadout.screenSlot(p.slot()), st,
                            SlotActionType.SWAP, s.self);
                    s.actionDone = true;
                    slot = st;
                }
                step = Step.SELECT; stepAt = now;
            }
            case SELECT -> {
                selectSlot(s, slot);
                if (now - stepAt < Math.max(50, c("swap_ms"))) return;
                if (!p.exact().equals(exactOf(s, inv.getStack(slot)))) { fail(s); return; }
                step = Step.USE; stepAt = now;
            }
            case USE -> {
                selectSlot(s, slot);
                if (s.actionDone) return;
                ItemStack st = inv.getStack(slot);
                if (!p.exact().equals(exactOf(s, st))) { fail(s); return; }
                countBefore = st.getCount();
                mc.options.useKey.setPressed(true);       // segurar o botão: soltar cancela o uso
                mc.interactionManager.interactItem(s.self, Hand.MAIN_HAND);
                s.actionDone = true;
                step = Step.HOLD; stepAt = now; useAt = now;
            }
            case HOLD -> {
                selectSlot(s, slot);
                if (s.self.isUsingItem()) {
                    mc.options.useKey.setPressed(true);
                    if (now - useAt > 4000) fail(s);       // travado
                    return;
                }
                if (now - useAt < 150) return;             // dá tempo de o uso começar
                mc.options.useKey.setPressed(false);       // terminou (ou falhou): solta já, senão o jogo recomeça a comer
                ItemStack st = inv.getStack(slot);
                boolean done = !p.exact().equals(exactOf(s, st)) || st.getCount() < countBefore;
                if (done) done(p); else fail(s);
            }
        }
    }

    private void done(Pick p) {
        if (need == Need.POTION && p.group() != null) potionsDone.add(p.group());
        step = Step.NONE; slot = -1; cur = null; fails = 0;
        retreatSince = -1; gaveUp = false;
    }

    private void fail(SmState s) {
        Pick p = cur;
        release(s.mc);
        if (++fails >= 3) giveUp(s, p);
    }

    private void giveUp(SmState s) { giveUp(s, cur); }

    /** Três falhas seguidas: desiste deste item por um tempo para não ficar em laço. */
    private void giveUp(SmState s, Pick p) {
        release(s.mc);
        fails = 0;
        holdOffUntil = s.nowMs + 3000;
        if (need == Need.POTION && p != null && p.group() != null) potionsDone.add(p.group());
    }
}
