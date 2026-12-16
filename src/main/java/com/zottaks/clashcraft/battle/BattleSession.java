package com.zottaks.clashcraft.battle;

import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.village.VillageTerritory;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Runtime state for a single player's active attack on a randomly generated enemy base.
 */
public final class BattleSession {
    public static final double DEPLOY_MARGIN = 1.6;
    public static final int DEPLOY_HALF_EXTENT = VillageTerritory.BUILD_HALF + 3;
    public static final int ENEMY_NAME_COUNT = 12;
    public static final int SCOUT_SECONDS = 30;
    public static final int FIGHT_SECONDS = 180;

    public final UUID playerId;
    public final int slotIndex;
    public final ResourceKey<Level> homeDimension;
    public final ResourceKey<Level> battleDimension;
    public final boolean isFallbackArena;

    public final Vec3 returnPos;
    public final float returnYaw;
    public final float returnPitch;
    public final GameType savedGameType;
    public final boolean savedInvulnerable;
    public final boolean savedInvisible;
    public final boolean savedNoGravity;
    public final boolean savedMayFly;
    public final boolean savedFlying;

    public BlockPos arenaThOrigin;
    public int arenaCenterX;
    public int arenaGroundY;
    public int arenaCenterZ;

    public int enemyNameIndex;
    public int enemyThLevel;
    public int nextSearchCost;
    public int battleGeneration;
    public BattlePhase phase = BattlePhase.SCOUTING;
    public long phaseEndTick;

    public final List<BattleBuilding> buildings = new ArrayList<>();
    public int totalGoldAvailable;
    public int totalElixirAvailable;
    public int goldLooted;
    public int elixirLooted;
    public int destructionPercent;
    public int stars;
    public boolean townHallDestroyed;
    public boolean rewardsRecorded;
    public int nonWallTotal;
    public int nonWallDestroyed;
    public final int[] deployedTroops = new int[TroopType.values().length];
    public boolean dirtySync = true;

    public BattleSession(
            UUID playerId,
            int slotIndex,
            ResourceKey<Level> homeDimension,
            ResourceKey<Level> battleDimension,
            boolean isFallbackArena,
            Vec3 returnPos,
            float returnYaw,
            float returnPitch,
            GameType savedGameType,
            boolean savedInvulnerable,
            boolean savedInvisible,
            boolean savedNoGravity,
            boolean savedMayFly,
            boolean savedFlying
    ) {
        this.playerId = playerId;
        this.slotIndex = slotIndex;
        this.homeDimension = homeDimension;
        this.battleDimension = battleDimension;
        this.isFallbackArena = isFallbackArena;
        this.returnPos = returnPos;
        this.returnYaw = returnYaw;
        this.returnPitch = returnPitch;
        this.savedGameType = savedGameType;
        this.savedInvulnerable = savedInvulnerable;
        this.savedInvisible = savedInvisible;
        this.savedNoGravity = savedNoGravity;
        this.savedMayFly = savedMayFly;
        this.savedFlying = savedFlying;
    }

    public void resetArenaState(BlockPos thOrigin, int enemyThLevel, int enemyNameIndex, int searchCost) {
        this.arenaThOrigin = thOrigin;
        this.arenaCenterX = thOrigin.getX() + BuildingType.TOWN_HALL.getSizeX() / 2;
        this.arenaGroundY = thOrigin.getY();
        this.arenaCenterZ = thOrigin.getZ() + BuildingType.TOWN_HALL.getSizeZ() / 2;
        this.enemyThLevel = enemyThLevel;
        this.enemyNameIndex = enemyNameIndex;
        this.nextSearchCost = searchCost;
        this.battleGeneration++;
        this.phase = BattlePhase.SCOUTING;
        this.buildings.clear();
        this.totalGoldAvailable = 0;
        this.totalElixirAvailable = 0;
        this.goldLooted = 0;
        this.elixirLooted = 0;
        this.destructionPercent = 0;
        this.stars = 0;
        this.townHallDestroyed = false;
        this.rewardsRecorded = false;
        this.nonWallTotal = 0;
        this.nonWallDestroyed = 0;
        java.util.Arrays.fill(this.deployedTroops, 0);
        this.dirtySync = true;
    }

    public boolean canDeployAt(double x, double z) {
        if (Math.abs(x - (arenaCenterX + 0.5)) > DEPLOY_HALF_EXTENT
                || Math.abs(z - (arenaCenterZ + 0.5)) > DEPLOY_HALF_EXTENT) {
            return false;
        }
        for (BattleBuilding b : buildings) {
            if (b.blocksDeploy(x, z, DEPLOY_MARGIN)) {
                return false;
            }
        }
        return true;
    }

    public BattleBuilding getTownHall() {
        for (BattleBuilding b : buildings) {
            if (b.getType() == BuildingType.TOWN_HALL) {
                return b;
            }
        }
        return null;
    }

    public Vec3 getTownHallAudioAnchor() {
        return new Vec3(arenaCenterX + 0.5, arenaGroundY + 8.0, arenaCenterZ + 0.5);
    }

    public void recomputeTotalsAndProgress() {
        int total = 0;
        int dead = 0;
        boolean thDead = false;
        for (BattleBuilding b : buildings) {
            if (b.getType().isWall()) continue;
            total++;
            if (b.isDestroyed()) {
                dead++;
                if (b.getType() == BuildingType.TOWN_HALL) {
                    thDead = true;
                }
            }
        }
        this.nonWallTotal = Math.max(1, total);
        this.nonWallDestroyed = dead;
        this.townHallDestroyed = thDead;
        this.destructionPercent = (int) Math.floor((dead * 100.0) / this.nonWallTotal);
        if (dead >= total && total > 0) {
            this.destructionPercent = 100;
        }

        int s = 0;
        if (thDead) s++;
        if (this.destructionPercent >= 50) s++;
        if (this.destructionPercent >= 100) s = 3;
        this.stars = Math.min(3, s);
    }
}
