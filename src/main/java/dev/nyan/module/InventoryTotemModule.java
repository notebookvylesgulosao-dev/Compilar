package dev.nyan.module;

import dev.nyan.bot.CpvpBot;
import dev.nyan.bot.Loadout;
import dev.nyan.mixin.HandledScreenAccessor;
import dev.nyan.mixin.MouseAccessor;
import dev.nyan.spearmace.SpearMaceBot;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.Window;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

/**
 * BLATANT. Quando a mão secundária não tem Totem of Undying e há um no inventário: abre o inventário, move o cursor
 * até o totem (curva com variação de trajetória e de ponto de chegada), troca com a mão secundária (mesma ação da
 * tecla "trocar de mão" sobre o slot) e fecha. Tempos em ms, cada um com variação percentual configurável.
 * Roda por frame (WorldRenderEvents.START_MAIN) para o cursor andar suave e os ms serem respeitados.
 */
public class InventoryTotemModule extends Module {
    private enum Phase { IDLE, OPEN_WAIT, MOVING, CLICK_WAIT, CLOSE_WAIT }

    private Phase phase = Phase.IDLE;
    private boolean openedByUs;
    private long phaseStart, phaseDur, cooldownUntil, deadline;
    private int slotId = -1;
    private double sx, sy, ex, ey, cx, cy;   // início, fim e ponto de controle da curva (pixels da janela)

    public InventoryTotemModule() {
        super("invtotem", "Inventory Totem", "Inventory Totem", 1);
        keybind = true;
        blatant = true;
        number("open_ms", "Abrir inv. (ms)", "Open delay (ms)", 90, 0, 1000, 10);
        number("move_ms", "Mover cursor (ms)", "Cursor move (ms)", 260, 50, 1500, 10);
        number("click_ms", "Trocar (ms)", "Swap delay (ms)", 70, 0, 1000, 10);
        number("close_ms", "Fechar (ms)", "Close delay (ms)", 90, 0, 1000, 10);
        number("jitter", "Variação (%)", "Variation (%)", 15, 0, 50, 5);
        choice("replace", "Offhand ocupada", "Busy offhand", 0, "Não trocar", "Trocar");
    }

    /** Em andamento (o Auto Armor espera para não clicar junto). */
    public boolean busy() { return phase != Phase.IDLE; }

    private long vary(long ms) {
        double j = get("jitter") / 100.0;
        if (j <= 0) return ms;
        return Math.max(0, Math.round(ms * (1 + ThreadLocalRandom.current().nextDouble(-j, j))));
    }

    private void enter(Phase next, long now, long dur) { phase = next; phaseStart = now; phaseDur = dur; }

    /** Slot do ScreenHandler do jogador com um totem: inventário principal primeiro, depois a hotbar; -1 se não houver. */
    private static int findTotem(ClientPlayerEntity p) {
        for (int i = 9; i < 36; i++) if (p.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) return Loadout.screenSlot(i);
        for (int i = 0; i < 9; i++) if (p.getInventory().getStack(i).isOf(Items.TOTEM_OF_UNDYING)) return Loadout.screenSlot(i);
        return -1;
    }

    private boolean needsTotem(ClientPlayerEntity p) {
        var off = p.getOffHandStack();
        return !off.isOf(Items.TOTEM_OF_UNDYING) && (off.isEmpty() || get("replace") == 1);
    }

    private void abort(MinecraftClient mc) {
        if (phase != Phase.IDLE && openedByUs && mc.currentScreen instanceof InventoryScreen s) s.close();
        phase = Phase.IDLE;
        openedByUs = false;
    }

    private static void placeCursor(MinecraftClient mc, double px, double py) {
        long h = mc.getWindow().getHandle();
        GLFW.glfwSetCursorPos(h, px, py);
        ((MouseAccessor) mc.mouse).nyan$onCursorPos(h, px, py);   // mantém o estado do mouse do jogo em dia
    }

    /** Chamado a cada frame (WorldRenderEvents.START_MAIN). */
    public void frame(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (!enabled() || p == null || mc.world == null || !p.isAlive() || p.isCreative()
                || CpvpBot.controlling() || SpearMaceBot.controlling()) { abort(mc); return; }
        long now = Util.getMeasuringTimeMs();
        Screen scr = mc.currentScreen;

        if (phase != Phase.IDLE && (now > deadline || !(scr instanceof InventoryScreen))) {   // fechado à mão, ou travou
            phase = Phase.IDLE;
            openedByUs = false;
            cooldownUntil = now + 500;
            return;
        }

        switch (phase) {
            case IDLE -> {
                if (now < cooldownUntil || !needsTotem(p) || findTotem(p) < 0) return;
                if (scr == null) { mc.setScreen(new InventoryScreen(p)); openedByUs = true; }
                else if (scr instanceof InventoryScreen) openedByUs = false;
                else return;                                  // outra tela aberta: espera
                deadline = now + 5000;
                enter(Phase.OPEN_WAIT, now, vary(get("open_ms")));
            }
            case OPEN_WAIT -> {
                if (now - phaseStart < phaseDur) return;
                slotId = findTotem(p);
                if (slotId < 0 || !p.playerScreenHandler.getCursorStack().isEmpty()) { abort(mc); return; }
                Slot slot = p.playerScreenHandler.getSlot(slotId);
                HandledScreenAccessor acc = (HandledScreenAccessor) scr;
                Window w = mc.getWindow();
                double f = (double) w.getWidth() / w.getScaledWidth();
                ThreadLocalRandom r = ThreadLocalRandom.current();
                // ponto de chegada: dentro do slot (16x16), não exatamente no centro
                ex = (acc.nyan$getX() + slot.x + 8 + r.nextDouble(-3.5, 3.5)) * f;
                ey = (acc.nyan$getY() + slot.y + 8 + r.nextDouble(-3.5, 3.5)) * f;
                sx = mc.mouse.getX();
                sy = mc.mouse.getY();
                double dx = ex - sx, dy = ey - sy, len = Math.max(1, Math.hypot(dx, dy)), bend = r.nextDouble(-0.15, 0.15) * len;
                cx = (sx + ex) / 2 - dy / len * bend;          // curva: ponto de controle fora da reta
                cy = (sy + ey) / 2 + dx / len * bend;
                enter(Phase.MOVING, now, Math.max(1, vary(get("move_ms"))));
            }
            case MOVING -> {
                double t = Math.min(1.0, (now - phaseStart) / (double) phaseDur), e = t * t * (3 - 2 * t), u = 1 - e;
                placeCursor(mc, u * u * sx + 2 * u * e * cx + e * e * ex, u * u * sy + 2 * u * e * cy + e * e * ey);
                if (t >= 1.0) enter(Phase.CLICK_WAIT, now, vary(get("click_ms")));
            }
            case CLICK_WAIT -> {
                if (now - phaseStart < phaseDur) return;
                if (!p.playerScreenHandler.getSlot(slotId).getStack().isOf(Items.TOTEM_OF_UNDYING)) { abort(mc); return; }
                // botão 40 = troca o slot com a mão secundária (inventário do jogador, syncId 0)
                mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, slotId, 40, SlotActionType.SWAP, p);
                enter(Phase.CLOSE_WAIT, now, vary(get("close_ms")));
            }
            case CLOSE_WAIT -> {
                if (now - phaseStart < phaseDur) return;
                if (openedByUs) scr.close();
                phase = Phase.IDLE;
                openedByUs = false;
                cooldownUntil = now + 250;
            }
            default -> { }
        }
    }
}
