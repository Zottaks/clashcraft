package com.zottaks.clashcraft.village;

import com.zottaks.clashcraft.battle.BattleDimensions;
import com.zottaks.clashcraft.battle.BattleService;
import com.zottaks.clashcraft.battle.BattleSession;
import com.zottaks.clashcraft.building.BuildingInstance;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Broadcasts village and battle sounds/particles so players viewing their village (or an enemy base)
 * from the orthographic RTS camera hear and see everything across the entire base out to its borders,
 * anchored on the Town Hall rather than where the player's body happens to be standing.
 */
public final class VillageFx {
    private static final double MAX_RTS_FX_RANGE_SQR = 240.0 * 240.0;
    private static final double VILLAGE_AUDIO_RADIUS_SQR = 92.0 * 92.0;
    private static final ThreadLocal<Boolean> SUPPRESS_EVENT_FORWARD = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private VillageFx() {
    }

    public static boolean isForwardingSuppressed() {
        return SUPPRESS_EVENT_FORWARD.get();
    }

    public static void playSound(ServerLevel level, double x, double y, double z,
                                 SoundEvent sound, SoundSource source, float volume, float pitch) {
        if (sound == null) {
            return;
        }
        boolean prev = SUPPRESS_EVENT_FORWARD.get();
        SUPPRESS_EVENT_FORWARD.set(Boolean.TRUE);
        try {
            level.playSound(null, x, y, z, sound, source, volume, pitch);
        } finally {
            SUPPRESS_EVENT_FORWARD.set(prev);
        }
        forwardSoundToDistantPlayers(level, x, y, z, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), source, volume, pitch);
    }

    public static void forwardSoundToDistantPlayers(ServerLevel level, double x, double y, double z,
                                                    SoundEvent sound, SoundSource source, float volume, float pitch) {
        if (sound == null) return;
        forwardSoundToDistantPlayers(level, x, y, z, BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), source, volume, pitch);
    }

    public static void forwardSoundToDistantPlayers(ServerLevel level, double x, double y, double z,
                                                    Holder<SoundEvent> holder, SoundSource source, float volume, float pitch) {
        if (holder == null || !holder.isBound()) {
            return;
        }
        double vanillaRange = holder.value().getRange(volume);
        double vanillaRangeSqr = vanillaRange * vanillaRange;
        long seed = level.random.nextLong();
        Set<UUID> sent = new HashSet<>();

        // 1. Forward to players whose Town Hall (or active enemy battle base) covers this sound
        if (!level.dimension().equals(BattleDimensions.BATTLEFIELD)) {
            VillageSavedData data = VillageSavedData.get(level);
            for (ServerPlayer player : level.players()) {
                double playerD2 = player.distanceToSqr(x, y, z);
                if (playerD2 <= vanillaRangeSqr) continue; // already received via vanilla broadcast
                boolean inRange = playerD2 <= MAX_RTS_FX_RANGE_SQR;
                if (!inRange) {
                    PlayerVillage v = data.getIfPresent(player.getUUID());
                    BuildingInstance th = v != null ? v.getTownHall() : null;
                    if (th != null) {
                        double dx = x - (VillageTerritory.centerX(th) + 0.5);
                        double dz = z - (VillageTerritory.centerZ(th) + 0.5);
                        if (dx * dx + dz * dz <= VILLAGE_AUDIO_RADIUS_SQR) {
                            inRange = true;
                        }
                    }
                }
                if (inRange) {
                    player.connection.send(new ClientboundSoundPacket(holder, source, x, y, z, volume, pitch, seed));
                    sent.add(player.getUUID());
                }
            }
        }

        // 2. Forward to any active battle attacker whose arena contains this sound
        for (BattleSession session : BattleService.getSessionsInLevel(level.dimension())) {
            if (sent.contains(session.playerId)) continue;
            double dx = x - (session.arenaCenterX + 0.5);
            double dz = z - (session.arenaCenterZ + 0.5);
            if (dx * dx + dz * dz > VILLAGE_AUDIO_RADIUS_SQR) continue;
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(session.playerId);
            if (player != null && player.serverLevel() == level && player.distanceToSqr(x, y, z) > vanillaRangeSqr) {
                player.connection.send(new ClientboundSoundPacket(holder, source, x, y, z, volume, pitch, seed));
            }
        }
    }

    /**
     * Forwards vanilla world sounds (campfires, mobs, footsteps, explosions) originating near a village
     * or battle arena to its owner when their physical body is outside vanilla's 16-block range.
     */
    public static void forwardAmbientBaseSound(ServerLevel level, double x, double y, double z,
                                               Holder<SoundEvent> holder, SoundSource source, float volume, float pitch) {
        if (holder == null || !holder.isBound() || isForwardingSuppressed()) return;
        if (source == SoundSource.MUSIC || source == SoundSource.MASTER || source == SoundSource.VOICE) return;
        double vanillaRange = holder.value().getRange(volume);
        double vanillaRangeSqr = vanillaRange * vanillaRange;
        long seed = level.random.nextLong();

        if (!level.dimension().equals(BattleDimensions.BATTLEFIELD)) {
            VillageSavedData data = VillageSavedData.get(level);
            for (ServerPlayer player : level.players()) {
                if (player.distanceToSqr(x, y, z) <= vanillaRangeSqr) continue;
                PlayerVillage v = data.getIfPresent(player.getUUID());
                BuildingInstance th = v != null ? v.getTownHall() : null;
                if (th == null) continue;
                double dx = x - (VillageTerritory.centerX(th) + 0.5);
                double dz = z - (VillageTerritory.centerZ(th) + 0.5);
                if (dx * dx + dz * dz <= VILLAGE_AUDIO_RADIUS_SQR) {
                    player.connection.send(new ClientboundSoundPacket(holder, source, x, y, z, volume, pitch, seed));
                }
            }
        }

        for (BattleSession session : BattleService.getSessionsInLevel(level.dimension())) {
            double dx = x - (session.arenaCenterX + 0.5);
            double dz = z - (session.arenaCenterZ + 0.5);
            if (dx * dx + dz * dz > VILLAGE_AUDIO_RADIUS_SQR) continue;
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(session.playerId);
            if (player != null && player.serverLevel() == level && player.distanceToSqr(x, y, z) > vanillaRangeSqr) {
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
