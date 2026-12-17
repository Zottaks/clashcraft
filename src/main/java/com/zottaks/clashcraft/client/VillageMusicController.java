package com.zottaks.clashcraft.client;

import com.zottaks.clashcraft.battle.BattlePhase;
import com.zottaks.clashcraft.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * Plays ClashCraft's original Clash of Clans-inspired background soundtrack whenever the player
 * is inside their village (both on foot and in F8 RTS mode) and switches seamlessly to the heroic
 * battle march while scouting or attacking an enemy base. Suppresses vanilla Minecraft music while active.
 */
public final class VillageMusicController {
    private enum Mode {
        NONE,
        VILLAGE,
        BATTLE
    }

    private static volatile Mode activeMode = Mode.NONE;
    private static SoundInstance currentTrack = null;
    private static int restartDelayTicks = 0;

    private VillageMusicController() {
    }

    public static boolean shouldSuppressVanillaMusic() {
        return activeMode != Mode.NONE;
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            stop(mc);
            return;
        }
        Mode desired = computeDesiredMode(mc);
        SoundManager sm = mc.getSoundManager();

        if (desired != activeMode) {
            if (currentTrack != null) {
                sm.stop(currentTrack);
                currentTrack = null;
            }
            activeMode = desired;
            restartDelayTicks = 0;
            if (desired != Mode.NONE && mc.getMusicManager() != null) {
                mc.getMusicManager().stopPlaying();
                sm.stop(null, SoundSource.MUSIC);
            }
        }

        if (desired == Mode.NONE) {
            return;
        }

        // Respect Minecraft's Music volume slider
        if (mc.options != null && mc.options.getSoundSourceVolume(SoundSource.MUSIC) <= 0.001F) {
            return;
        }

        if (currentTrack != null && sm.isActive(currentTrack)) {
            return;
        }
        if (restartDelayTicks > 0) {
            restartDelayTicks--;
            return;
        }

        SoundEvent event = (desired == Mode.BATTLE) ? ModSounds.BATTLE_MUSIC.get() : ModSounds.VILLAGE_MUSIC.get();
        currentTrack = SimpleSoundInstance.forMusic(event);
        sm.play(currentTrack);
        restartDelayTicks = 20;
    }

    private static Mode computeDesiredMode(Minecraft mc) {
        if (ClientBattleData.isActive() && ClientBattleData.getPhase() != BattlePhase.ENDED) {
            return Mode.BATTLE;
        }
        if (ClientBattleData.isActive() && ClientBattleData.getPhase() == BattlePhase.ENDED) {
            return Mode.NONE;
        }
        if (RtsCameraController.isEnabled()) {
            return ClientVillageData.getTownHall() != null ? Mode.VILLAGE : Mode.NONE;
        }
        String dimId = mc.level.dimension().location().toString();
        if (ClientVillageData.isInsideOwnVillage(dimId, mc.player.getX(), mc.player.getY(), mc.player.getZ())) {
            return Mode.VILLAGE;
        }
        return Mode.NONE;
    }

    public static void stop(Minecraft mc) {
        if (currentTrack != null && mc != null && mc.getSoundManager() != null) {
            mc.getSoundManager().stop(currentTrack);
        }
        currentTrack = null;
        activeMode = Mode.NONE;
        restartDelayTicks = 0;
    }
}
