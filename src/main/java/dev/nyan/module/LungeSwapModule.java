package dev.nyan.module;

import dev.nyan.bot.CpvpBot;
import dev.nyan.bot.Spears;
import dev.nyan.nav.AttackKey;
import dev.nyan.spearmace.SpearMaceBot;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/**
 * Lunge Swap. Você aperta a tecla do Spear Hotbar (a tecla de hotbar do slot onde a Spear está, lida direto das
 * teclas configuradas no jogo) junto com o botão esquerdo (Attack/Destroy). A partir daí, um passo por tick:
 *   1. DASH1  o primeiro dash é o seu próprio clique; se o jogo ainda não o executou, o módulo faz o clique, e o
 *             passo só termina quando a mão balança (ataque confirmado).
 *   2. WAIT   espera "gap" ticks depois do dash confirmado. Nunca há troca antes da confirmação.
 *   3. BARE   seleciona um slot vazio da hotbar (mão vazia) e fica nele por "hold" ticks.
 *   4. DASH2  volta à Spear e clica no mesmo tick da seleção; o pacote do slot sai antes do ataque.
 *             O clique é conferido (a mão balança) e repetido a cada 2 ticks até "timeout".
 * Termina com a Spear na mão. Se você mudar de slot, abrir uma tela ou um bot assumir o controle, a sequência é
 * cancelada sem mexer mais na hotbar. Falha de confirmação também cancela: o módulo nunca troca "no escuro".
 */
public class LungeSwapModule extends Module {
    private enum Step { IDLE, DASH1, WAIT, BARE, DASH2 }

    private Step step = Step.IDLE;
    private int ticks, spear, bare;
    private boolean chordWas;
    private ClientPlayerEntity owner;

    public LungeSwapModule() {
        super("lungeswap", "Lunge Swap", "Lunge Swap", 1);
        number("bare", "Slot da mão vazia (0 = Auto)", "Bare hand slot (0 = Auto)", 0, 0, 9, 1);
        number("gap", "Trocar após o 1º dash (ticks)", "Swap after 1st dash (ticks)", 1, 0, 10, 1);
        number("hold", "Tempo na mão vazia (ticks)", "Time on bare hand (ticks)", 2, 1, 20, 1);
        number("timeout", "Confirmar cada dash em até (ticks)", "Confirm each dash within (ticks)", 10, 2, 40, 1);
    }

    @Override
    public String display(Setting s) {
        if (s.key().equals("bare") && get(s) == 0) return "Auto";
        return super.display(s);
    }

    // ---- itens e teclas ----

    private static boolean isSpearStack(ItemStack st) { return !st.isOf(Items.MACE) && Spears.isSpear(st); }

    /**
     * Tecla do Spear Hotbar, identificada automaticamente: a tecla de hotbar (as 9 do jogo, com o atalho que o
     * jogador configurou) que está pressionada e cujo slot guarda uma Spear. -1 se nenhuma.
     */
    private static int heldSpearKeySlot(MinecraftClient mc, ClientPlayerEntity p) {
        var keys = mc.options.hotbarKeys;
        for (int i = 0; i < 9; i++) if (keys[i].isPressed() && isSpearStack(p.getInventory().getStack(i))) return i;
        return -1;
    }

    /** Slot vazio da hotbar para a mão vazia, diferente da Spear. -1 (com aviso) se não houver. */
    private int pickBare(ClientPlayerEntity p, int spearSlot) {
        int want = get("bare");
        if (want > 0) {
            int s = want - 1;
            if (s == spearSlot) { say("o slot da mão vazia é o mesmo da Spear"); return -1; }
            if (!p.getInventory().getStack(s).isEmpty()) { say("o slot " + want + " não está vazio"); return -1; }
            return s;
        }
        for (int k = 1; k < 9; k++) {
            int s = (spearSlot + k) % 9;
            if (p.getInventory().getStack(s).isEmpty()) return s;
        }
        say("sem slot vazio na hotbar");
        return -1;
    }

    private static boolean blocked(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        return p == null || mc.world == null || mc.currentScreen != null || !p.isAlive() || p.isSpectator()
                || CpvpBot.controlling() || SpearMaceBot.controlling();
    }

    private static void say(String text) { Modules.NOTIFICATIONS.push("Lunge Swap: " + text); }

    private void next(Step s) { step = s; ticks = 0; }

    private void abort() { step = Step.IDLE; }

    @Override
    public void toggle() { super.toggle(); abort(); chordWas = true; }

    // ---- sequência ----

    /** Um balanço da mão que começou agora: o clique do jogador (ou o nosso) já foi executado pelo jogo. */
    private static boolean freshSwing(ClientPlayerEntity p) { return p.handSwinging && p.handSwingTicks <= 0; }

    @Override
    public void tick(MinecraftClient mc) {
        if (blocked(mc)) { abort(); chordWas = true; return; }
        ClientPlayerEntity p = mc.player;
        if (step != Step.IDLE && p != owner) { abort(); return; }

        int hot = heldSpearKeySlot(mc, p);
        boolean chord = hot >= 0 && mc.options.attackKey.isPressed();
        boolean edge = chord && !chordWas;
        chordWas = chord;

        if (step == Step.IDLE) {
            if (edge) start(mc, p, hot);
            return;
        }
        run(mc, p);
    }

    /** Borda de subida do acorde (tecla do Spear Hotbar + botão esquerdo). */
    private void start(MinecraftClient mc, ClientPlayerEntity p, int hot) {
        if (p.isUsingItem()) return;
        int b = pickBare(p, hot);
        if (b < 0) return;                                       // o clique do jogador segue como no vanilla
        spear = hot;
        bare = b;
        owner = p;
        p.getInventory().setSelectedSlot(spear);                 // o primeiro dash sempre sai com a Spear na mão
        if (freshSwing(p) && p.getInventory().getSelectedSlot() == spear) {
            next(Step.WAIT);                                     // o jogo já executou o clique do acorde neste tick
            if (get("gap") == 0) toBare(p);
        } else {
            if (!AttackKey.press(mc)) return;
            next(Step.DASH1);
        }
    }

    private void run(MinecraftClient mc, ClientPlayerEntity p) {
        int sel = p.getInventory().getSelectedSlot();
        ticks++;
        switch (step) {
            case DASH1 -> {
                if (sel != spear || !isSpearStack(p.getInventory().getStack(spear))) { abort(); return; }
                if (AttackKey.swung(p)) {
                    next(Step.WAIT);
                    if (get("gap") == 0) toBare(p);
                    return;
                }
                retry(mc, "1º dash não confirmado");
            }
            case WAIT -> {
                if (sel != spear) { abort(); return; }           // o jogador mexeu na hotbar: não interfere
                if (ticks >= get("gap")) toBare(p);
            }
            case BARE -> {
                if (sel != bare || !p.getInventory().getStack(bare).isEmpty()) { abort(); return; }
                if (ticks < get("hold")) return;
                if (!isSpearStack(p.getInventory().getStack(spear))) { abort(); return; }
                p.getInventory().setSelectedSlot(spear);          // volta à Spear e clica no mesmo tick
                if (!AttackKey.press(mc)) { abort(); return; }
                next(Step.DASH2);
            }
            case DASH2 -> {
                if (sel != spear || !isSpearStack(p.getInventory().getStack(spear))) { abort(); return; }
                if (AttackKey.swung(p)) { abort(); return; }      // sequência completa, termina com a Spear na mão
                retry(mc, "2º dash não confirmado");
            }
            default -> { }
        }
    }

    /** Sem balanço depois de 2 ticks: clica de novo, até o limite de tempo. Estourou, cancela sem trocar nada. */
    private void retry(MinecraftClient mc, String failure) {
        if (ticks < 2 || ticks % 2 != 0) return;
        if (ticks >= get("timeout")) { say(failure); abort(); return; }
        if (!AttackKey.press(mc)) abort();
    }

    private void toBare(ClientPlayerEntity p) {
        p.getInventory().setSelectedSlot(bare);
        next(Step.BARE);
    }
}
