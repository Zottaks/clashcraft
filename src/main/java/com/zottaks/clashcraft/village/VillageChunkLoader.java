package com.zottaks.clashcraft.village;

import com.zottaks.clashcraft.building.BuildingInstance;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Keeps the chunks spanning an online player's village (out to {@link VillageTerritory#BORDER_HALF})
 * force-loaded while the owner is nearby so allied troops, citizens, archers, and raiders stay
 * loaded and ticking across the entire base — regardless of low client simulation distance.
 */
public final class VillageChunkLoader {
    private static final int CHUNK_RADIUS = 3; // 7x7 chunks = 112x112 blocks (> 73x73 BORDER_HALF*2)
    private static final double KEEP_LOADED_DIST_SQR = 280.0 * 280.0;

    private record LoadedSet(ResourceKey<Level> dimension, Set<Long> chunks) {
    }

    private static final Map<UUID, LoadedSet> ACTIVE = new HashMap<>();

    private VillageChunkLoader() {
    }

    public static void updateForOwner(ServerLevel level, PlayerVillage village, ServerPlayer owner) {
        UUID ownerId = village.getOwnerId();
        BuildingInstance th = village.getTownHall();
        if (owner == null || th == null || owner.serverLevel() != level) {
            release(level.getServer(), ownerId);
            return;
        }
        int cx = VillageTerritory.centerX(th);
        int cz = VillageTerritory.centerZ(th);
        double dx = owner.getX() - cx;
        double dz = owner.getZ() - cz;
        if (dx * dx + dz * dz > KEEP_LOADED_DIST_SQR) {
            release(level.getServer(), ownerId);
            return;
        }

        int centerChunkX = cx >> 4;
        int centerChunkZ = cz >> 4;
        Set<Long> desired = new HashSet<>();
        for (int ox = -CHUNK_RADIUS; ox <= CHUNK_RADIUS; ox++) {
            for (int oz = -CHUNK_RADIUS; oz <= CHUNK_RADIUS; oz++) {
                desired.add(ChunkPos.asLong(centerChunkX + ox, centerChunkZ + oz));
            }
        }

        LoadedSet prev = ACTIVE.get(ownerId);
        if (prev != null && prev.dimension.equals(level.dimension()) && prev.chunks.equals(desired)) {
            return;
        }
        if (prev != null) {
            release(level.getServer(), ownerId);
        }
        for (long key : desired) {
            level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), true);
        }
        ACTIVE.put(ownerId, new LoadedSet(level.dimension(), desired));
    }

    public static void release(MinecraftServer server, UUID ownerId) {
        LoadedSet prev = ACTIVE.remove(ownerId);
        if (prev == null || server == null) {
            return;
        }
        ServerLevel level = server.getLevel(prev.dimension);
        if (level == null) {
            return;
        }
        for (long key : prev.chunks) {
            if (!isChunkHeldByOther(prev.dimension, key)) {
                level.setChunkForced(ChunkPos.getX(key), ChunkPos.getZ(key), false);
            }
        }
    }

    public static void releaseAll(MinecraftServer server) {
        if (server == null) {
            ACTIVE.clear();
            return;
        }
        for (UUID id : Set.copyOf(ACTIVE.keySet())) {
            release(server, id);
        }
    }

    private static boolean isChunkHeldByOther(ResourceKey<Level> dim, long chunkKey) {
        for (LoadedSet set : ACTIVE.values()) {
            if (set.dimension.equals(dim) && set.chunks.contains(chunkKey)) {
                return true;
            }
        }
        return false;
    }
}
