package com.zottaks.clashcraft.client;

import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.building.ShopCategory;
import com.zottaks.clashcraft.config.ClashCraftConfig;
import com.zottaks.clashcraft.network.SyncVillagePayload;
import com.zottaks.clashcraft.village.BaseSkin;
import com.zottaks.clashcraft.village.VillageAchievement;
import com.zottaks.clashcraft.village.VillageTerritory;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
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
    private static String homeDimensionId = "minecraft:overworld";
    private static long gold;
    private static long elixir;
    private static long darkElixir;
    private static long emeralds;
    private static long goldCapacity = 1000L;
    private static long elixirCapacity = 1000L;
    private static long darkElixirCapacity;
    private static int buildersTotal = 2;
    private static int buildersBusy = 0;
    private static long syncedServerTick = 0L;
    private static long syncedAtMillis = 0L;
    private static long totalGoldCollected = 0L;
    private static long totalElixirCollected = 0L;
    private static int totalUpgradesCompleted = 0;
    private static int totalDefenseKills = 0;
    private static int totalTroopsTrained = 0;
    private static int totalBattlesWon = 0;
    private static int totalBattleStars = 0;
    private static Set<String> claimedAchievements = new HashSet<>();
    private static boolean synced = false;
    private static List<BuildingInstance> buildings = new ArrayList<>();
    private static String baseSkinId = BaseSkin.CLASSIC.getId();
    private static Set<String> unlockedBaseSkinIds = new HashSet<>(Set.of(BaseSkin.CLASSIC.getId()));

    private static int[] armyCounts = new int[TroopType.values().length];
    private static int[] troopLevels = new int[TroopType.values().length];
    private static List<TroopType> trainingQueue = new ArrayList<>();
    private static long trainingStartTick = 0L;
    private static long trainingEndTick = 0L;
    private static TroopType researchTroop = null;
    private static long researchStartTick = 0L;
    private static long researchEndTick = 0L;

    static {
        Arrays.fill(troopLevels, 1);
    }

    private static Component toastMessage = null;
    private static boolean toastIsError = false;
    private static long toastExpiresAtMillis = 0L;
    private static Component pendingActionbarMessage = null;

    private ClientVillageData() {
    }

    public static void applySync(SyncVillagePayload payload) {
        homeDimensionId = payload.homeDimensionId() != null ? payload.homeDimensionId() : "minecraft:overworld";
        gold = payload.gold();
        elixir = payload.elixir();
        darkElixir = payload.darkElixir();
        emeralds = payload.emeralds();
        goldCapacity = Math.max(1L, payload.goldCapacity());
        elixirCapacity = Math.max(1L, payload.elixirCapacity());
        darkElixirCapacity = Math.max(0L, payload.darkElixirCapacity());
        buildersTotal = Math.max(1, payload.buildersTotal());
        buildersBusy = Math.max(0, payload.buildersBusy());
        syncedServerTick = payload.serverGameTime();
        syncedAtMillis = System.currentTimeMillis();
        totalGoldCollected = payload.totalGoldCollected();
        totalElixirCollected = payload.totalElixirCollected();
        totalUpgradesCompleted = payload.totalUpgradesCompleted();
        totalDefenseKills = payload.totalDefenseKills();
        totalTroopsTrained = payload.totalTroopsTrained();
        totalBattlesWon = payload.totalBattlesWon();
        totalBattleStars = payload.totalBattleStars();
        claimedAchievements = new HashSet<>(payload.claimedAchievements());
        buildings = new ArrayList<>(payload.buildings());
        baseSkinId = BaseSkin.byId(payload.baseSkinId()).getId();
        unlockedBaseSkinIds = new HashSet<>(payload.unlockedBaseSkinIds());
        unlockedBaseSkinIds.add(BaseSkin.CLASSIC.getId());
        if (!unlockedBaseSkinIds.contains(baseSkinId)) baseSkinId = BaseSkin.CLASSIC.getId();
        int n = TroopType.values().length;
        armyCounts = new int[n];
        troopLevels = new int[n];
        for (int i = 0; i < n; i++) {
            armyCounts[i] = i < payload.armyCounts().length ? Math.max(0, payload.armyCounts()[i]) : 0;
            troopLevels[i] = i < payload.troopLevels().length ? Math.max(1, payload.troopLevels()[i]) : 1;
        }
        trainingQueue = new ArrayList<>(payload.trainingQueue());
        trainingStartTick = payload.trainingStartTick();
        trainingEndTick = payload.trainingEndTick();
        researchTroop = TroopType.byOrdinal(payload.researchTroopOrdinal());
        researchStartTick = payload.researchStartTick();
        researchEndTick = payload.researchEndTick();
        synced = true;
    }

    public static void clear() {
        gold = 0;
        elixir = 0;
        darkElixir = 0;
        emeralds = 0;
        goldCapacity = 1000L;
        elixirCapacity = 1000L;
        darkElixirCapacity = 0L;
        buildersTotal = 1;
        buildersBusy = 0;
        syncedServerTick = 0L;
        syncedAtMillis = 0L;
        totalGoldCollected = 0L;
        totalElixirCollected = 0L;
        totalUpgradesCompleted = 0;
        totalDefenseKills = 0;
        totalTroopsTrained = 0;
        totalBattlesWon = 0;
        totalBattleStars = 0;
        homeDimensionId = "minecraft:overworld";
        claimedAchievements.clear();
        synced = false;
        buildings.clear();
        baseSkinId = BaseSkin.CLASSIC.getId();
        unlockedBaseSkinIds.clear();
        unlockedBaseSkinIds.add(BaseSkin.CLASSIC.getId());
        Arrays.fill(armyCounts, 0);
        Arrays.fill(troopLevels, 1);
        trainingQueue.clear();
        trainingStartTick = 0L;
        trainingEndTick = 0L;
        researchTroop = null;
        researchStartTick = 0L;
        researchEndTick = 0L;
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

    public static long getDarkElixir() {
        return darkElixir;
    }

    public static long getDarkElixirCapacity() {
        return darkElixirCapacity;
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

    public static BaseSkin getBaseSkin() {
        return BaseSkin.byId(baseSkinId);
    }

    public static boolean hasBaseSkin(String id) {
        return unlockedBaseSkinIds.contains(BaseSkin.byId(id).getId());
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
        return overlapsAny(origin, type, null);
    }

    public static boolean overlapsAny(BlockPos origin, BuildingType type, UUID ignoredBuildingId) {
        for (BuildingInstance b : buildings) {
            if (ignoredBuildingId != null && ignoredBuildingId.equals(b.getId())) continue;
            if (b.overlapsFootprint(origin, type.getSizeX(), type.getSizeZ())) return true;
        }
        return false;
    }

    public static boolean violatesSpacing(BlockPos origin, BuildingType type) {
        return violatesSpacing(origin, type, null);
    }

    public static boolean violatesSpacing(BlockPos origin, BuildingType type, UUID ignoredBuildingId) {
        for (BuildingInstance b : buildings) {
            if (ignoredBuildingId != null && ignoredBuildingId.equals(b.getId())) continue;
            int margin = type.isWall() && b.getType().isWall()
                    ? 0 : BuildingInstance.MIN_BUILDING_SPACING;
            if (b.overlapsFootprint(origin, type.getSizeX(), type.getSizeZ(), margin)) return true;
        }
        return false;
    }

    public static boolean canAfford(long goldCost, long elixirCost) {
        return canAfford(goldCost, elixirCost, 0L);
    }

    public static boolean canAfford(long goldCost, long elixirCost, long emeraldCost) {
        return canAfford(goldCost, elixirCost, emeraldCost, 0L);
    }

    public static boolean canAfford(long goldCost, long elixirCost, long emeraldCost, long darkElixirCost) {
        return gold >= goldCost && elixir >= elixirCost && emeralds >= emeraldCost && darkElixir >= darkElixirCost;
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
                totalDefenseKills,
                totalTroopsTrained,
                getMaxTroopLevel(),
                totalBattlesWon,
                totalBattleStars
        );
    }

    public static String getHomeDimensionId() {
        return homeDimensionId;
    }

    public static int getTotalBattlesWon() {
        return totalBattlesWon;
    }

    public static int getTotalBattleStars() {
        return totalBattleStars;
    }

    public static int getTotalArmyCount() {
        int sum = 0;
        for (int c : armyCounts) sum += c;
        return sum;
    }

    public static boolean isInsideOwnVillage(String currentDimensionId, double x, double z) {
        BuildingInstance th = getTownHall();
        if (th == null || currentDimensionId == null || !currentDimensionId.equals(homeDimensionId)) {
            return false;
        }
        return VillageTerritory.isInsideVillageBorder(th, x, z);
    }

    public static boolean isInsideOwnVillage(String currentDimensionId, double x, double y, double z) {
        BuildingInstance th = getTownHall();
        if (th == null || currentDimensionId == null || !currentDimensionId.equals(homeDimensionId)) {
            return false;
        }
        return VillageTerritory.isInsideVillageBorder(th, x, y, z);
    }

    public static int getTroopCount(TroopType type) {
        int i = type.ordinal();
        return i < armyCounts.length ? armyCounts[i] : 0;
    }

    public static int getTroopLevel(TroopType type) {
        int i = type.ordinal();
        return i < troopLevels.length ? Math.max(1, troopLevels[i]) : 1;
    }

    public static int getMaxTroopLevel() {
        int max = 1;
        for (int lv : troopLevels) max = Math.max(max, lv);
        return max;
    }

    public static List<TroopType> getTrainingQueue() {
        return Collections.unmodifiableList(trainingQueue);
    }

    public static int getQueuedCount(TroopType type) {
        int c = 0;
        for (TroopType t : trainingQueue) {
            if (t == type) c++;
        }
        return c;
    }

    public static int getArmyCapacity() {
        int cap = 0;
        for (BuildingInstance b : buildings) {
            if (b.getType().isArmyCamp() && b.getLevel() > 0) {
                cap += b.getCurrentStats().housingCapacity();
            }
        }
        return cap;
    }

    public static int getArmyUsed() {
        int used = 0;
        for (TroopType t : TroopType.values()) {
            used += getTroopCount(t) * t.getHousingSpace();
        }
        return used;
    }

    public static int getQueueHousing() {
        int used = 0;
        for (TroopType t : trainingQueue) {
            used += t.getHousingSpace();
        }
        return used;
    }

    public static int getHighestBarracksLevel() {
        int max = 0;
        for (BuildingInstance b : buildings) {
            if (b.getType().isBarracks() && b.getLevel() > 0) {
                max = Math.max(max, b.getLevel());
            }
        }
        return max;
    }

    public static int getCompletedBarracksCount() {
        return countCompletedByType(BuildingType.BARRACKS);
    }

    public static boolean hasArmyBuilding() {
        return getCompletedBarracksCount() > 0 || getArmyCapacity() > 0;
    }

    public static BuildingInstance getLaboratory() {
        for (BuildingInstance b : buildings) {
            if (b.getType().isLaboratory()) return b;
        }
        return null;
    }

    public static int getLaboratoryLevel() {
        BuildingInstance lab = getLaboratory();
        return lab == null ? 0 : lab.getLevel();
    }

    public static int getScaledTrainingSeconds(TroopType type) {
        int baseTicks = ClashCraftConfig.scaledBuildTicks(type.getBaseTrainSeconds());
        int barracks = Math.max(1, getCompletedBarracksCount());
        double speedMult = 1.0 + 0.5 * (barracks - 1);
        int ticks = Math.max(20, (int) Math.round(baseTicks / speedMult));
        return Math.max(1, (ticks + 19) / 20);
    }

    public static float getTrainingProgress(long nowTick) {
        if (trainingQueue.isEmpty() || trainingEndTick <= trainingStartTick) return 0.0F;
        return Math.max(0.0F, Math.min(1.0F, (float) (nowTick - trainingStartTick) / (float) (trainingEndTick - trainingStartTick)));
    }

    public static long getTrainingRemainingTicks(long nowTick) {
        if (trainingQueue.isEmpty() || trainingEndTick <= nowTick) return 0L;
        return trainingEndTick - nowTick;
    }

    public static TroopType getResearchTroop() {
        return researchTroop;
    }

    public static float getResearchProgress(long nowTick) {
        if (researchTroop == null || researchEndTick <= researchStartTick) return 0.0F;
        return Math.max(0.0F, Math.min(1.0F, (float) (nowTick - researchStartTick) / (float) (researchEndTick - researchStartTick)));
    }

    public static long getResearchRemainingTicks(long nowTick) {
        if (researchTroop == null || researchEndTick <= nowTick) return 0L;
        return researchEndTick - nowTick;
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
