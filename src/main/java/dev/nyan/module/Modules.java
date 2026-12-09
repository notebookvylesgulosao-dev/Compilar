package dev.nyan.module;
import dev.nyan.render.Render;
import java.util.List;
import java.util.stream.Stream;

/** Registro: para criar um módulo, adicione a classe e liste aqui. */
public final class Modules {
    public static final CreamKeysModule CREAM_KEYS = new CreamKeysModule();
    public static final BetterChatModule BETTER_CHAT = new BetterChatModule();
    public static final ChatTimestampsModule TIMESTAMPS = new ChatTimestampsModule();
    public static final MentionModule MENTION = new MentionModule();
    public static final ChatTranslatorModule TRANSLATOR = new ChatTranslatorModule();
    public static final ItemPreviewModule ITEM_PREVIEW = new ItemPreviewModule();
    public static final LowHealthModule LOW_HEALTH = new LowHealthModule();
    public static final CrosshairModule CROSSHAIR = new CrosshairModule();
    public static final ZoomModule ZOOM = new ZoomModule();
    public static final NotificationsModule NOTIFICATIONS = new NotificationsModule();
    /** Módulos de combate (aba Combat). Todos têm tecla própria; Inventory Totem e Criticals são BLATANT. */
    public static final TriggerBotModule TRIGGER_BOT = new TriggerBotModule();
    public static final AimAssistModule AIM_ASSIST = new AimAssistModule();
    public static final VisualHitboxModule HITBOX = new VisualHitboxModule();
    public static final InventoryTotemModule INVENTORY_TOTEM = new InventoryTotemModule();
    public static final AutoArmorModule AUTO_ARMOR = new AutoArmorModule();
    public static final CriticalsModule CRITICALS = new CriticalsModule();
    public static final KeepSprintModule KEEP_SPRINT = new KeepSprintModule();
    public static final WTapModule W_TAP = new WTapModule();
    public static final STapModule S_TAP = new STapModule();
    public static final HitSoundsModule HIT_SOUNDS = new HitSoundsModule();
    public static final ComboCounterModule COMBO = new ComboCounterModule();
    public static final AttackIndicatorModule ATTACK_INDICATOR = new AttackIndicatorModule();
    public static final LungeSwapModule LUNGE_SWAP = new LungeSwapModule();
    /** Configurações do CPvP Bot (aba Bots): tempos, câmera/movimento e estratégia. Não são módulos da aba Combat. */
    public static final List<BotSettingsModule> BOT = List.of(BotSettingsModule.timing(), BotSettingsModule.motion(), BotSettingsModule.tactics());
    /** Configurações do Spear Mace Bot (aba Bots): altura/swap, tempos, mira/tática e sobrevivência. Independentes do CPvP Bot. */
    public static final List<SpearMaceSettingsModule> SM = List.of(SpearMaceSettingsModule.height(), SpearMaceSettingsModule.timing(), SpearMaceSettingsModule.tactics(), SpearMaceSettingsModule.survival());
    /** Módulos tradicionais do cliente (abas Combat, Visuals, Movement, Misc). */
    public static final List<Module> ALL = Stream.concat(Stream.<Module>of(CROSSHAIR, new ArmorHudModule(), new FpsModule(),
            new PingModule(), new IndicatorsModule(),
            new CoordinatesModule(), new EffectsHudModule(), new DurabilityHudModule(), new ItemCounterModule(), new ClockModule(),
            new AutoToolModule(), new AutoEatModule(), new AutoReconnectModule(), new AutoDropModule(), new AntiAfkModule(),
            new FastUseModule(true), new FastUseModule(false), new TotemCounterModule(), new ArmorStatusModule(), new PotionStatusModule(),
            new InventoryCleanerModule(), CREAM_KEYS, BETTER_CHAT, TRANSLATOR, TIMESTAMPS, ITEM_PREVIEW,
            new DurabilityAlertModule(), LOW_HEALTH, new TotemWarningModule(), MENTION, new ToggleSprintModule(), ZOOM, NOTIFICATIONS,
            TRIGGER_BOT, AIM_ASSIST, HITBOX, INVENTORY_TOTEM, AUTO_ARMOR,
            CRITICALS, KEEP_SPRINT, W_TAP, S_TAP, HIT_SOUNDS,
            COMBO, ATTACK_INDICATOR, LUNGE_SWAP), Render.ALL.stream()).toList();
}
