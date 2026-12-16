package com.zottaks.clashcraft.client;

import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.battle.BattleBuilding;
import com.zottaks.clashcraft.battle.BattlePhase;
import com.zottaks.clashcraft.battle.BattleSession;
import com.zottaks.clashcraft.network.SyncBattlePayload;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Client-side mirror of the active battle attack against a generated enemy base.
 * Kept strictly free of {@code net.minecraft.client.*} imports so payload handlers remain server-safe.
 */
public final class ClientBattleData {
    private static volatile boolean active = false;
    private static int battleGeneration = 0;
    private static int lastSeenGeneration = 0;
    private static boolean pendingEnterOrRecenter = false;
    private static boolean pendingExit = false;

    private static BattlePhase phase = BattlePhase.NONE;
    private static int enemyNameIndex = 0;
    private static int enemyThLevel = 1;
    private static int centerX = 0;
    private static int groundY = 63;
    private static int centerZ = 0;
    private static long phaseEndTick = 0L;
    private static long syncedServerTick = 0L;
    private static long syncedAtMillis = 0L;
    private static int totalGoldAvailable = 0;
    private static int totalElixirAvailable = 0;
    private static int goldLooted = 0;
    private static int elixirLooted = 0;
    private static int destructionPercent = 0;
    private static int stars = 0;
    private static boolean townHallDestroyed = false;
    private static int nextSearchCost = 25;
    private static int[] deployedTroops = new int[TroopType.values().length];
    private static List<BattleBuilding> buildings = new ArrayList<>();

    private ClientBattleData() {
    }

    public static void applySync(SyncBattlePayload msg) {
        boolean wasActive = active;
        if (!msg.active()) {
            clearState();
            if (wasActive) {
                pendingExit = true;
            }
            return;
        }
        active = true;
        battleGeneration = msg.battleGeneration();
        if (!wasActive || battleGeneration != lastSeenGeneration) {
            lastSeenGeneration = battleGeneration;
            pendingEnterOrRecenter = true;
        }
        phase = msg.phase();
        enemyNameIndex = msg.enemyNameIndex();
        enemyThLevel = msg.enemyThLevel();
        centerX = msg.centerX();
        groundY = msg.groundY();
        centerZ = msg.centerZ();
        phaseEndTick = msg.phaseEndTick();
        syncedServerTick = msg.serverGameTime();
        syncedAtMillis = System.currentTimeMillis();
        totalGoldAvailable = msg.totalGoldAvailable();
        totalElixirAvailable = msg.totalElixirAvailable();
        goldLooted = msg.goldLooted();
        elixirLooted = msg.elixirLooted();
        destructionPercent = msg.destructionPercent();
        stars = msg.stars();
        townHallDestroyed = msg.townHallDestroyed();
        nextSearchCost = msg.nextSearchCost();
        deployedTroops = msg.deployedTroops().clone();
        buildings = new ArrayList<>(msg.buildings());
    }

    public static void clear() {
        clearState();
        pendingEnterOrRecenter = false;
        pendingExit = false;
        lastSeenGeneration = 0;
    }

    private static void clearState() {
        active = false;
        phase = BattlePhase.NONE;
        buildings = new ArrayList<>();
        deployedTroops = new int[TroopType.values().length];
        goldLooted = 0;
        elixirLooted = 0;
        totalGoldAvailable = 0;
        totalElixirAvailable = 0;
        destructionPercent = 0;
        stars = 0;
        townHallDestroyed = false;
    }

    public static boolean consumePendingEnterOrRecenter() {
        if (pendingEnterOrRecenter) {
            pendingEnterOrRecenter = false;
            return true;
        }
        return false;
    }

    public static boolean consumePendingExit() {
        if (pendingExit) {
            pendingExit = false;
            return true;
        }
        return false;
    }

    public static boolean isActive() {
        return active;
    }

    public static BattlePhase getPhase() {
        return phase;
    }

    public static int getEnemyNameIndex() {
        return enemyNameIndex;
    }

    public static int getEnemyThLevel() {
        return enemyThLevel;
    }

    public static int getCenterX() {
        return centerX;
    }

    public static int getGroundY() {
        return groundY;
    }

    public static int getCenterZ() {
        return centerZ;
    }

    public static Vec3 getCenter() {
        return new Vec3(centerX + 0.5, groundY + 1.0, centerZ + 0.5);
    }

    public static Vec3 getTownHallAudioAnchor() {
        return new Vec3(centerX + 0.5, groundY + 8.0, centerZ + 0.5);
    }

    public static int getRemainingSeconds() {
        if (!active || phase == BattlePhase.ENDED || phase == BattlePhase.NONE) return 0;
        long elapsedMs = Math.max(0L, System.currentTimeMillis() - syncedAtMillis);
        long estTick = syncedServerTick + Math.min(200L, elapsedMs / 50L);
        long remTicks = Math.max(0L, phaseEndTick - estTick);
        return (int) Math.ceil(remTicks / 20.0);
    }

    public static int getTotalGoldAvailable() {
        return totalGoldAvailable;
    }

    public static int getTotalElixirAvailable() {
        return totalElixirAvailable;
    }

    public static int getGoldLooted() {
        return goldLooted;
    }

    public static int getElixirLooted() {
        return elixirLooted;
    }

    public static int getDestructionPercent() {
        return destructionPercent;
    }

    public static int getStars() {
        return stars;
    }

    public static boolean isTownHallDestroyed() {
        return townHallDestroyed;
    }

    public static int getNextSearchCost() {
        return nextSearchCost;
    }

    public static int getDeployedCount(TroopType type) {
        int i = type.ordinal();
        return i < deployedTroops.length ? deployedTroops[i] : 0;
    }

    public static List<BattleBuilding> getBuildings() {
        return Collections.unmodifiableList(buildings);
    }

    public static boolean canDeployAt(double x, double z) {
        if (!active || (phase != BattlePhase.SCOUTING && phase != BattlePhase.FIGHTING)) return false;
        if (Math.abs(x - (centerX + 0.5)) > BattleSession.DEPLOY_HALF_EXTENT
                || Math.abs(z - (centerZ + 0.5)) > BattleSession.DEPLOY_HALF_EXTENT) {
            return false;
        }
        for (BattleBuilding b : buildings) {
            if (b.blocksDeploy(x, z, BattleSession.DEPLOY_MARGIN)) {
                return false;
            }
        }
        return true;
    }
}
