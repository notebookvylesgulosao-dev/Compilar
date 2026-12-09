package dev.nyan.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;

/** Toca um som quando o servidor confirma que um dano causado por mim atingiu uma entidade. Só no meu cliente. */
public class HitSoundsModule extends Module {
    /** Mesma ordem das opções de "sound". Ids vanilla: um resource pack pode trocar o áudio. */
    private static final String[] IDS = {
            "entity.experience_orb.pickup", "block.note_block.pling", "block.note_block.bell", "block.note_block.hat",
            "entity.arrow.hit_player", "block.anvil.land", "block.amethyst_block.hit", "entity.cat.ambient"};
    private long lastPlayed;

    public HitSoundsModule() {
        super("hitsounds", "Hit Sounds", "Hit Sounds", 1);
        keybind = true;
        choice("sound", "Som", "Sound", 0, "Orb", "Pling", "Bell", "Hat", "Arrow", "Anvil", "Amethyst", "Nyan");
        number("volume", "Volume (%)", "Volume (%)", 50, 0, 100, 5);
        number("pitch", "Tom (%)", "Pitch (%)", 100, 50, 200, 10);
        choice("targets", "Alvos", "Targets", 2, "Players", "Players+Hostile", "All");
        choice("melee", "Só corpo a corpo", "Melee only", 0, "Off", "On");
    }

    /** Prévia ao mexer em som, volume ou tom. */
    @Override
    public void change(Setting s, int direction) {
        super.change(s, direction);
        if (s.key().equals("sound") || s.key().equals("volume") || s.key().equals("pitch")) play();
    }

    public void onDamaged(Entity victim, DamageSource source) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!enabled() || mc.player == null || victim == mc.player || source.getAttacker() != mc.player) return;
        if (!(victim instanceof LivingEntity) || victim instanceof ArmorStandEntity) return;
        if (get("targets") == 0 && !(victim instanceof PlayerEntity)) return;
        if (get("targets") == 1 && !(victim instanceof PlayerEntity || victim instanceof Monster)) return;
        if (get("melee") == 1 && source.getSource() != mc.player) return;
        long now = Util.getMeasuringTimeMs();
        if (now - lastPlayed < 50) return;          // golpe em área: um som só
        lastPlayed = now;
        play();
    }

    private void play() {
        float volume = get("volume") / 100f;
        if (volume <= 0) return;
        SoundEvent event = SoundEvent.of(Identifier.ofVanilla(IDS[get("sound")]));
        MinecraftClient.getInstance().getSoundManager().play(PositionedSoundInstance.ui(event, get("pitch") / 100f, volume));
    }
}
