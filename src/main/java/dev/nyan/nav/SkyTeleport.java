package dev.nyan.nav;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

/**
 * Teletransporte para o céu: Ender Pearl para cima e, pouco depois, Wind Charge para cima na mesma região.
 *
 *  1. seleciona a Pearl e lança olhando para cima;  2. seleciona a Wind Charge logo em seguida (sem lançar ainda);
 *  3. espera {@code windDelayMs} desde o lançamento da Pearl;  4. lança a Wind Charge para cima;  5. volta ao slot anterior.
 *
 * Os dois lançamentos usam Use Item (é o que Pearl e Wind Charge exigem). O intervalo é medido em ms reais, mas as ações
 * acontecem no END_CLIENT_TICK: a precisão é de um tick (50 ms) e o intervalo efetivo mínimo é o tick seguinte.
 */
public final class SkyTeleport {
    private enum Step { IDLE, PEARL_SELECT, PEARL_THROW, WIND_WAIT }

    private Step step = Step.IDLE;
    private long stepAt, pearlAt;
    private int pearlSlot, windSlot, restoreSlot;

    public boolean active() { return step != Step.IDLE; }

    public void start(int pearlSlot, int windSlot, int restoreSlot, long now) {
        this.pearlSlot = pearlSlot; this.windSlot = windSlot; this.restoreSlot = restoreSlot;
        step = Step.PEARL_SELECT; stepAt = now;
    }

    /** Cancela e devolve o slot original. */
    public void abort(ClientPlayerEntity p) {
        if (step != Step.IDLE && p != null && restoreSlot >= 0 && restoreSlot < 9) p.getInventory().setSelectedSlot(restoreSlot);
        step = Step.IDLE;
    }

    private static void select(ClientPlayerEntity p, int slot) {
        if (p.getInventory().getSelectedSlot() != slot) p.getInventory().setSelectedSlot(slot);
    }

    private static void lookUp(ClientPlayerEntity p) { p.setPitch(-90f); p.lastPitch = -90f; }

    private static void use(MinecraftClient mc, ClientPlayerEntity p) {
        mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
        p.swingHand(Hand.MAIN_HAND);
    }

    private static boolean cooling(ClientPlayerEntity p, net.minecraft.item.Item item) {
        return p.getItemCooldownManager().isCoolingDown(item.getDefaultStack());
    }

    /** @return true enquanto a sequência ainda estiver em andamento neste tick (o chamador não deve trocar de item) */
    public boolean tick(MinecraftClient mc, ClientPlayerEntity p, long now, int swapMs, int windDelayMs, int timeoutMs) {
        if (step == Step.IDLE) return false;
        if (now - stepAt > Math.max(timeoutMs, windDelayMs + 600)) { abort(p); return false; }
        switch (step) {
            case PEARL_SELECT -> {
                select(p, pearlSlot);
                if (now - stepAt >= swapMs) { step = Step.PEARL_THROW; stepAt = now; }
            }
            case PEARL_THROW -> {
                select(p, pearlSlot);
                if (!p.getMainHandStack().isOf(Items.ENDER_PEARL)) { if (now - stepAt > 400) abort(p); return step != Step.IDLE; }
                if (cooling(p, Items.ENDER_PEARL)) return true;
                lookUp(p);
                use(mc, p);
                pearlAt = now;
                select(p, windSlot);                  // Wind Charge já na mão: o servidor recebe a troca antes do lançamento
                step = Step.WIND_WAIT; stepAt = now;
            }
            case WIND_WAIT -> {
                select(p, windSlot);
                if (now - pearlAt < windDelayMs || !p.getMainHandStack().isOf(Items.WIND_CHARGE) || cooling(p, Items.WIND_CHARGE)) return true;
                lookUp(p);
                use(mc, p);
                if (restoreSlot >= 0) select(p, restoreSlot);
                step = Step.IDLE;
                return false;
            }
            default -> { }
        }
        return step != Step.IDLE;
    }
}
