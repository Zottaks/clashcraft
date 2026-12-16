package com.zottaks.clashcraft.client;

import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.building.ShopCategory;
import com.zottaks.clashcraft.network.SyncVillagePayload;
import com.zottaks.clashcraft.village.VillageAchievement;
import com.zottaks.clashcraft.village.VillageTerritory;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Client-side mirror of the local player's village state.
 * Intentionally avoids referencing {@code net.minecraft.client.*} classes so payload handlers stay server-safe.
 */
public final class ClientVillageData {
    private static long gold;
    private static long elixir;
    private static long emeralds;
    private static long goldCapacity = 1000L;
    private static long elixirCapacity = 1000L;
    private static int buildersTotal = 2;
    private static int buildersBusy = 0;
    private static long syncedServerTick = 0L;
    private static long syncedAtMillis = 0L;
    private static long totalGoldCollected = 0L;
    private static long totalElixirCollected = 0L;
    private static int totalUpgradesCompleted = 0;
    private static int totalDefenseKills = 0;
    private static Set<String> claimedAchievements = new HashSet<>();
    private static boolean synced = false;
    private static List<BuildingInstance> buildings = new ArrayList<>();

    private static Component toastMessage = null;
    private static boolean toastIsError = false;
    private static long toastExpiresAtMillis = 0L;
    private static Component pendingActionbarMessage = null;

    private ClientVillageData() {
    }

    public static void applySync(SyncVillagePayload payload) {
        gold = payload.gold();
        elixir = payload.elixir();
        emeralds = payload.emeralds();
        goldCapacity = Math.max(1L, payload.goldCapacity());
        elixirCapacity = Math.max(1L, payload.elixirCapacity());
        buildersTotal = Math.max(1, payload.buildersTotal());
        buildersBusy = Math.max(0, payload.buildersBusy());
        syncedServerTick = payload.serverGameTime();
        syncedAtMillis = System.currentTimeMillis();
        totalGoldCollected = payload.totalGoldCollected();
        totalElixirCollected = payload.totalElixirCollected();
        totalUpgradesCompleted = payload.totalUpgradesCompleted();
        totalDefenseKills = payload.totalDefenseKills();
        claimedAchievements = new HashSet<>(payload.claimedAchievements());
        buildings = new ArrayList<>(payload.buildings());
        synced = true;
    }

    public static void clear() {
        gold = 0;
        elixir = 0;
        emeralds = 0;
        goldCapacity = 1000L;
        elixirCapacity = 1000L;
        buildersTotal = 1;
        buildersBusy = 0;
        syncedServerTick = 0L;
        syncedAtMillis = 0L;
        totalGoldCollected = 0L;
        totalElixirCollected = 0L;
        totalUpgradesCompleted = 0;
        totalDefenseKills = 0;
        claimedAchievements.clear();
        synced = false;
        buildings.clear();
        toastMessage = null;
        toastExpiresAtMillis = 0L;
        pendingActionbarMessage = null;
    }

    public static void pushFeedback(String key, List<String> rawArgs, boolean isError) {
        Object[] resolved = new Object[rawArgs.size()];
        for (int i = 0; i < rawArgs.size(); i++) {
            resolved[i] = resolveArg(rawArgs.get(i));
        }
        Component message = Component.translatable(key, resolved);
        toastMessage = message;
        toastIsError = isError;
        toastExpiresAtMillis = System.currentTimeMillis() + (isError ? 3400L : 2900L);
        pendingActionbarMessage = message;
    }

    private static Object resolveArg(String raw) {
        if (raw.startsWith("key:")) {
            return Component.translatable(raw.substring(4));
        }
        if (raw.startsWith("time:")) {
            try {
                int seconds = Integer.parseInt(raw.substring(5));
                return formatDuration(seconds);
            } catch (NumberFormatException ignored) {
                return raw.substring(5);
            }
        }
        return raw;
    }

    public static Component formatDuration(int totalSeconds) {
        int clamped = Math.max(0, totalSeconds);
        if (clamped < 60) {
            return Component.translatable("gui.clashcraft.time_sec", clamped);
        }
        return Component.translatable("gui.clashcraft.time_min_sec", clamped / 60, clamped % 60);
    }

    public static Component consumePendingActionbar() {
        Component msg = pendingActionbarMessage;
        pendingActionbarMessage = null;
        return msg;
    }

    public static Component getActiveToast() {
        if (toastMessage != null && System.currentTimeMillis() < toastExpiresAtMillis) {
            return toastMessage;
        }
        return null;
    }

    public static boolean isToastError() {
        return toastIsError;
    }

    public static float getToastAlpha() {
        if (toastMessage == null) {
            return 0.0F;
        }
        long remaining = toastExpiresAtMillis - System.currentTimeMillis();
        if (remaining <= 0) {
            return 0.0F;
        }
        if (remaining < 400L) {
            return remaining / 400.0F;
        }
        return 1.0F;
    }

    public static boolean isSynced() {
        return synced;
    }

    public static long getGold() {
        return gold;
    }

    public static long getElixir() {
        return elixir;
    }

    public static long getEmeralds() {
        return emeralds;
    }

    public static long getGoldCapacity() {
        return goldCapacity;
    }

    public static long getElixirCapacity() {
        return elixirCapacity;
    }

    public static int getBuildersTotal() {
        return buildersTotal;
    }

    public static int getBuildersBusy() {
        return buildersBusy;
    }

    public static int getBuildersFree() {
        return Math.max(0, buildersTotal - buildersBusy);
    }

    public static long getEstimatedServerTick() {
        if (!synced) {
            return 0L;
        }
        long elapsedMs = Math.max(0L, System.currentTimeMillis() - syncedAtMillis);
        long extraTicks = Math.min(40L, elapsedMs / 50L);
        return syncedServerTick + extraTicks;
    }

    public static List<BuildingInstance> getBuildings() {
        return Collections.unmodifiableList(buildings);
    }

    public static BuildingInstance findBuilding(UUID id) {
        if (id == null) {
            return null;
        }
        for (BuildingInstance b : buildings) {
            if (b.getId().equals(id)) {
                return b;
            }
        }
        return null;
    }

    public static BuildingInstance getTownHall() {
        for (BuildingInstance b : buildings) {
            if (b.getType() == BuildingType.TOWN_HALL) {
                return b;
            }
        }
        return null;
    }

    public static int getTownHallLevel() {
        BuildingInstance th = getTownHall();
        return th == null ? 0 : th.getLevel();
    }

    public static int countByType(BuildingType type) {
        int count = 0;
        for (BuildingInstance b : buildings) {
            if (b.getType() == type) {
                count++;
            }
        }
        return count;
    }

    public static int countCompletedByType(BuildingType type) {
        int count = 0;
        for (BuildingInstance b : buildings) {
            if (b.getType() == type && b.getLevel() > 0) {
                count++;
            }
        }
        return count;
    }

    public static int countDefenses() {
        int count = 0;
        for (BuildingInstance b : buildings) {
            if (b.getType().isDefense()) {
                count++;
            }
        }
        return count;
    }

    public static boolean isInsideBorder(BlockPos origin, BuildingType type) {
        return VillageTerritory.isInsideBuildArea(getTownHall(), origin, type);
    }

    public static boolean isWallAt(BlockPos origin) {
        for (BuildingInstance b : buildings) {
            if (b.getType().isWall() && b.overlapsFootprint(origin, 1, 1)) {
                return true;
            }
        }
        return false;
    }

    public static boolean overlapsAny(BlockPos origin, BuildingType type) {
        for (BuildingInstance b : buildings) {
            if (b.overlapsFootprint(origin, type.getSizeX(), type.getSizeZ())) {
                return true;
            }
        }
        return false;
    }

    public static boolean violatesSpacing(BlockPos origin, BuildingType type) {
        if (type.isWall()) {
            return false;
        }
        for (BuildingInstance b : buildings) {
            if (b.getType().isWall()) {
                continue;
            }
            if (b.overlapsFootprint(origin, type.getSizeX(), type.getSizeZ(), BuildingInstance.MIN_BUILDING_SPACING)) {
                return true;
            }
        }
        return false;
    }

    public static boolean canAfford(long goldCost, long elixirCost) {
        return canAfford(goldCost, elixirCost, 0L);
    }

    public static boolean canAfford(long goldCost, long elixirCost, long emeraldCost) {
        return gold >= goldCost && elixir >= elixirCost && emeralds >= emeraldCost;
    }

    public static int getTotalCollectable() {
        int sum = 0;
        for (BuildingInstance b : buildings) {
            if (b.getType().isCollector()) {
                sum += b.getStoredWhole();
            }
        }
        return sum;
    }

    public static int getAvailableShopCount() {
        int thLevel = getTownHallLevel();
        int available = 0;
        for (BuildingType type : BuildingType.values()) {
            if (type == BuildingType.TOWN_HALL || thLevel < 1) {
                continue;
            }
            if (countByType(type) < type.getMaxCount(thLevel)) {
                available++;
            }
        }
        return available;
    }

    public static int getAvailableShopCount(ShopCategory category) {
        int thLevel = getTownHallLevel();
        int available = 0;
        for (BuildingType type : BuildingType.values()) {
            if (type == BuildingType.TOWN_HALL || !type.matchesCategory(category) || thLevel < 1) {
                continue;
            }
            if (countByType(type) < type.getMaxCount(thLevel)) {
                available++;
            }
        }
        return available;
    }

    public static long getAchievementProgress(VillageAchievement a) {
        return a.getProgress(
                getTownHallLevel(),
                countCompletedByType(BuildingType.BUILDER_HUT),
                countByType(BuildingType.WALL),
                countDefenses(),
                totalGoldCollected,
                totalElixirCollected,
                totalUpgradesCompleted,
                totalDefenseKills
        );
    }

    public static boolean isAchievementClaimed(VillageAchievement a) {
        return claimedAchievements.contains(a.getId());
    }

    public static boolean isAchievementCompleted(VillageAchievement a) {
        return getAchievementProgress(a) >= a.getTarget();
    }

    public static int getClaimedAchievementsCount() {
        int count = 0;
        for (VillageAchievement a : VillageAchievement.values()) {
            if (isAchievementClaimed(a)) {
                count++;
            }
        }
        return count;
    }

    public static int getUnclaimedAchievementsCount() {
        int count = 0;
        for (VillageAchievement a : VillageAchievement.values()) {
            if (isAchievementCompleted(a) && !isAchievementClaimed(a)) {
                count++;
            }
        }
        return count;
    }

    public static long getTotalUnclaimedEmeralds() {
        long sum = 0L;
        for (VillageAchievement a : VillageAchievement.values()) {
            if (isAchievementCompleted(a) && !isAchievementClaimed(a)) {
                sum += a.getEmeraldReward();
            }
        }
        return sum;
    }
}
