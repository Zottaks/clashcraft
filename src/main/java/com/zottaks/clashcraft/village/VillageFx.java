package com.zottaks.clashcraft.village;

import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * Broadcasts village sounds and particles so players viewing their village from a distant
 * orthographic RTS camera still receive them reliably (bypassing vanilla's 16/32-block packet cutoff
 * around the player's physical body while preserving client-side distance attenuation around the camera focus).
 */
public final class VillageFx {
    private static final double MAX_RTS_FX_RANGE_SQR = 220.0 * 220.0;

    private VillageFx() {
    }

    public static void playSound(ServerLevel level, double x, double y, double z,
                                 SoundEvent sound, SoundSource source, float volume, float pitch) {
        if (sound == null) {
            return;
        }
        level.playSound(null, x, y, z, sound, source, volume, pitch);
        forwardSoundToDistantPlayers(level, x, y, z, sound, source, volume, pitch);
    }

    public static void forwardSoundToDistantPlayers(ServerLevel level, double x, double y, double z,
                                                    SoundEvent sound, SoundSource source, float volume, float pitch) {
        if (sound == null) {
            return;
        }
        double vanillaRange = sound.getRange(volume);
        double vanillaRangeSqr = vanillaRange * vanillaRange;
        Holder<SoundEvent> holder = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound);
        long seed = level.random.nextLong();
        for (ServerPlayer player : level.players()) {
            double d2 = player.distanceToSqr(x, y, z);
            if (d2 > vanillaRangeSqr && d2 <= MAX_RTS_FX_RANGE_SQR) {
                player.connection.send(new ClientboundSoundPacket(holder, source, x, y, z, volume, pitch, seed));
            }
        }
    }

    public static <T extends ParticleOptions> void spawnParticles(
            ServerLevel level, T particle,
            double x, double y, double z,
            int count, double dx, double dy, double dz, double speed
    ) {
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(x, y, z) <= MAX_RTS_FX_RANGE_SQR) {
                level.sendParticles(player, particle, true, x, y, z, count, dx, dy, dz, speed);
            }
        }
    }
}
