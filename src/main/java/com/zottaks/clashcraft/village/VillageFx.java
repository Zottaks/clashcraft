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

/**
 * Broadcasts village and battle sounds/particles so sounds stay strictly contained inside each
 * village's gray border (or an active battle arena perimeter) and never leak to players outside.
 * The village owner also receives packet delivery within {@code MAX_RTS_FX_RANGE} in case they are
 * viewing their village via the F8 RTS camera; when on foot outside the border, the client drops it.
 */
public final class VillageFx {
    private static final double MAX_RTS_FX_RANGE_SQR = 240.0 * 240.0;
    public static final double BATTLE_AUDIO_HALF = BattleSession.DEPLOY_HALF_EXTENT + 3.0;
    private static final ThreadLocal<Boolean> SUPPRESS_EVENT_FORWARD = ThreadLocal.withInitial(() -> Boolean.FALSE);

    private VillageFx() {
    }

    public static boolean isForwardingSuppressed() {
        return SUPPRESS_EVENT_FORWARD.get();
    }

    private static PlayerVillage findContainingVillage(ServerLevel level, double x, double y, double z) {
        if (level.dimension().equals(BattleDimensions.BATTLEFIELD)) {
            return null;
        }
        VillageSavedData data = VillageSavedData.get(level);
        for (PlayerVillage village : data.getAllVillages()) {
            BuildingInstance th = village.getTownHall();
            if (th != null && VillageTerritory.isInsideVillageBorder(th, x, y, z)) {
                return village;
            }
        }
        return null;
    }

    private static boolean isInsideBattleAudio(BattleSession session, double x, double z) {
        return VillageTerritory.borderChebyshevDistance(session.arenaCenterX + 0.5, session.arenaCenterZ + 0.5, x, z)
                <= BATTLE_AUDIO_HALF;
    }

    public static void playSound(ServerLevel level, double x, double y, double z,
                                 SoundEvent sound, SoundSource source, float volume, float pitch) {
        if (sound == null) {
            return;
        }
        Holder<SoundEvent> holder = BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound);
        long seed = level.random.nextLong();

        // 1. Sounds inside a player's village gray border: deliver only inside the border (plus owner for F8 RTS)
        PlayerVillage containing = findContainingVillage(level, x, y, z);
        if (containing != null) {
            BuildingInstance th = containing.getTownHall();
            if (th != null) {
                for (ServerPlayer player : level.players()) {
                    boolean isOwnerInRtsRange = containing.getOwnerId().equals(player.getUUID())
                            && player.distanceToSqr(x, y, z) <= MAX_RTS_FX_RANGE_SQR;
                    boolean insideBorder = VillageTerritory.isInsideVillageBorder(th, player.getX(), player.getY(), player.getZ());
                    if (insideBorder || isOwnerInRtsRange) {
                        player.connection.send(new ClientboundSoundPacket(holder, source, x, y, z, volume, pitch, seed));
                    }
                }
            }
            return;
        }

        // 2. Sounds inside an active battle arena: deliver only to that attacker
        boolean matchedBattle = false;
        for (BattleSession session : BattleService.getSessionsInLevel(level.dimension())) {
            if (!isInsideBattleAudio(session, x, z)) {
                continue;
            }
            matchedBattle = true;
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(session.playerId);
            if (player != null && player.serverLevel() == level) {
                player.connection.send(new ClientboundSoundPacket(holder, source, x, y, z, volume, pitch, seed));
            }
        }
        if (matchedBattle || level.dimension().equals(BattleDimensions.BATTLEFIELD)) {
            return;
        }

        // 3. Outside any village or battle arena: normal vanilla local sound
        boolean prev = SUPPRESS_EVENT_FORWARD.get();
        SUPPRESS_EVENT_FORWARD.set(Boolean.TRUE);
        try {
            level.playSound(null, x, y, z, sound, source, volume, pitch);
        } finally {
            SUPPRESS_EVENT_FORWARD.set(prev);
        }
    }

    /**
     * Forwards vanilla world sounds (citizens, mobs, explosions, footsteps) strictly inside a village's
     * gray border or battle arena to its owner when their physical body is outside vanilla's 16-block range.
     */
    public static void forwardAmbientBaseSound(ServerLevel level, double x, double y, double z,
                                               Holder<SoundEvent> holder, SoundSource source, float volume, float pitch) {
        if (holder == null || !holder.isBound() || isForwardingSuppressed()) return;
        if (source == SoundSource.MUSIC || source == SoundSource.MASTER
                || source == SoundSource.VOICE || source == SoundSource.WEATHER) {
            return;
        }
        double vanillaRange = holder.value().getRange(volume);
        double vanillaRangeSqr = vanillaRange * vanillaRange;
        long seed = level.random.nextLong();

        PlayerVillage containing = findContainingVillage(level, x, y, z);
        if (containing != null) {
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(containing.getOwnerId());
            if (owner != null && owner.serverLevel() == level) {
                double d2 = owner.distanceToSqr(x, y, z);
                if (d2 > vanillaRangeSqr && d2 <= MAX_RTS_FX_RANGE_SQR) {
                    owner.connection.send(new ClientboundSoundPacket(holder, source, x, y, z, volume, pitch, seed));
                }
            }
            return;
        }

        for (BattleSession session : BattleService.getSessionsInLevel(level.dimension())) {
            if (!isInsideBattleAudio(session, x, z)) continue;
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
