package com.zottaks.clashcraft.village;

import com.zottaks.clashcraft.army.TroopLevelStats;
import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.config.ClashCraftConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class PlayerVillage {
    public static final long DEFAULT_BASE_CAPACITY = 1000L;

    private final UUID ownerId;
    private long gold;
    private long elixir;
    private long darkElixir;
    private long emeralds;
    private int builderCount;
    private long totalGoldCollected;
    private long totalElixirCollected;
    private int totalUpgradesCompleted;
    private int totalDefenseKills;
    private int totalTroopsTrained;
    private int totalBattlesWon;
    private int totalBattleStars;
    private final Set<String> claimedAchievements = new HashSet<>();
    private final Set<String> notifiedAchievements = new HashSet<>();
    private final List<BuildingInstance> buildings = new ArrayList<>();
    private String baseSkinId = BaseSkin.CLASSIC.getId();
    private final Set<String> unlockedBaseSkins = new HashSet<>(Set.of(BaseSkin.CLASSIC.getId()));

    private final EnumMap<TroopType, Integer> armyCounts = new EnumMap<>(TroopType.class);
    private final EnumMap<TroopType, Integer> troopLevels = new EnumMap<>(TroopType.class);
    private final List<TroopType> trainingQueue = new ArrayList<>();
    private long trainingStartTick;
    private long trainingEndTick;
    private TroopType researchTroop;
    private long researchStartTick;
    private long researchEndTick;

    public PlayerVillage(UUID ownerId) {
        this.ownerId = ownerId;
        this.gold = ClashCraftConfig.COMMON.startingGold.get();
        this.elixir = ClashCraftConfig.COMMON.startingElixir.get();
        this.emeralds = ClashCraftConfig.COMMON.startingEmeralds.get();
        this.builderCount = ClashCraftConfig.COMMON.startingBuilders.get();
    }

    public PlayerVillage(UUID ownerId, long gold, long elixir, long emeralds, int builderCount) {
        this.ownerId = ownerId;
        this.gold = Math.max(0L, gold);
        this.elixir = Math.max(0L, elixir);
        this.emeralds = Math.max(0L, emeralds);
        this.builderCount = Math.max(1, builderCount);
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public BaseSkin getBaseSkin() {
        return BaseSkin.byId(baseSkinId);
    }

    public boolean hasBaseSkin(String id) {
        return unlockedBaseSkins.contains(BaseSkin.byId(id).getId());
    }

    public Set<String> getUnlockedBaseSkins() {
        return Collections.unmodifiableSet(unlockedBaseSkins);
    }

    public boolean unlockBaseSkin(BaseSkin skin) {
        return unlockedBaseSkins.add(skin.getId());
    }

    public void setBaseSkin(BaseSkin skin) {
        if (hasBaseSkin(skin.getId())) {
            baseSkinId = skin.getId();
        }
    }

    public long getGold() {
        return gold;
    }

    public void setGold(long gold) {
        this.gold = Math.max(0L, gold);
    }

    public long getElixir() {
        return elixir;
    }

    public void setElixir(long elixir) {
        this.elixir = Math.max(0L, elixir);
    }

    public long getDarkElixir() {
        return darkElixir;
    }

    public void setDarkElixir(long darkElixir) {
        this.darkElixir = Math.max(0L, Math.min(getDarkElixirCapacity(), darkElixir));
    }

    public long getEmeralds() {
        return emeralds;
    }

    public void setEmeralds(long emeralds) {
        this.emeralds = Math.max(0L, emeralds);
    }

    public void addEmeraldsUncapped(long amount) {
        this.emeralds = Math.max(0L, Math.min(100_000_000L, this.emeralds + amount));
    }

    public int getBuilderCount() {
        return builderCount + countCompletedByType(BuildingType.BUILDER_HUT);
    }

    public int getBaseBuilderCount() {
        return builderCount;
    }

    public void setBuilderCount(int builderCount) {
        this.builderCount = Math.max(1, builderCount);
    }

    public long getTotalGoldCollected() {
        return totalGoldCollected;
    }

    public void addTotalGoldCollected(long amount) {
        if (amount > 0) {
            this.totalGoldCollected += amount;
        }
    }

    public long getTotalElixirCollected() {
        return totalElixirCollected;
    }

    public void addTotalElixirCollected(long amount) {
        if (amount > 0) {
            this.totalElixirCollected += amount;
        }
    }

    public int getTotalUpgradesCompleted() {
        return totalUpgradesCompleted;
    }

    public void incrementUpgradesCompleted() {
        this.totalUpgradesCompleted++;
    }

    public int getTotalDefenseKills() {
        return totalDefenseKills;
    }

    public void incrementDefenseKills() {
        this.totalDefenseKills++;
    }

    public int getTotalTroopsTrained() {
        return totalTroopsTrained;
    }

    public void incrementTroopsTrained() {
        this.totalTroopsTrained++;
    }

    public int getTotalBattlesWon() {
        return totalBattlesWon;
    }

    public void incrementBattlesWon() {
        this.totalBattlesWon++;
    }

    public int getTotalBattleStars() {
        return totalBattleStars;
    }

    public void addBattleStars(int stars) {
        if (stars > 0) this.totalBattleStars += stars;
    }

    public void addCollectedGoldStat(long amount) {
        if (amount > 0) this.totalGoldCollected += amount;
    }

    public void addCollectedElixirStat(long amount) {
        if (amount > 0) this.totalElixirCollected += amount;
    }

    public int getTroopCount(TroopType type) {
        return armyCounts.getOrDefault(type, 0);
    }

    public void setTroopCount(TroopType type, int count) {
        if (count <= 0) {
            armyCounts.remove(type);
        } else {
            armyCounts.put(type, count);
        }
    }

    public void addTroop(TroopType type, int delta) {
        setTroopCount(type, getTroopCount(type) + delta);
    }

    public Map<TroopType, Integer> getArmyCounts() {
        return Collections.unmodifiableMap(armyCounts);
    }

    public boolean hasCompletedHeroAltar(TroopType hero) {
        BuildingType altar = hero == TroopType.BARBARIAN_KING ? BuildingType.BARBARIAN_KING_ALTAR
                : hero == TroopType.ARCHER_QUEEN ? BuildingType.ARCHER_QUEEN_ALTAR : null;
        return altar != null && countCompletedByType(altar) > 0;
    }

    public int getTroopLevel(TroopType type) {
        return Math.max(1, Math.min(type.getMaxLevel(), troopLevels.getOrDefault(type, 1)));
    }

    public void setTroopLevel(TroopType type, int level) {
        int clamped = Math.max(1, Math.min(type.getMaxLevel(), level));
        troopLevels.put(type, clamped);
    }

    public int getMaxTroopLevel() {
        int max = 1;
        for (TroopType t : TroopType.values()) {
            max = Math.max(max, getTroopLevel(t));
        }
        return max;
    }

    public List<TroopType> getTrainingQueue() {
        return Collections.unmodifiableList(trainingQueue);
    }

    public List<TroopType> getMutableTrainingQueue() {
        return trainingQueue;
    }

    public long getTrainingStartTick() {
        return trainingStartTick;
    }

    public long getTrainingEndTick() {
        return trainingEndTick;
    }

    public void setTrainingWindow(long startTick, long endTick) {
        this.trainingStartTick = startTick;
        this.trainingEndTick = endTick;
    }

    public TroopType getResearchTroop() {
        return researchTroop;
    }

    public long getResearchStartTick() {
        return researchStartTick;
    }

    public long getResearchEndTick() {
        return researchEndTick;
    }

    public void startResearch(TroopType troop, long startTick, long endTick) {
        this.researchTroop = troop;
        this.researchStartTick = startTick;
        this.researchEndTick = endTick;
    }

    public void clearResearch() {
        this.researchTroop = null;
        this.researchStartTick = 0L;
        this.researchEndTick = 0L;
    }

    public void clearArmyState() {
        armyCounts.clear();
        trainingQueue.clear();
        trainingStartTick = 0L;
        trainingEndTick = 0L;
        clearResearch();
    }

    public int getArmyCapacity() {
        int cap = 0;
        for (BuildingInstance b : buildings) {
            if (b.getType().isArmyCamp() && b.getLevel() > 0) {
                cap += b.getCurrentStats().housingCapacity();
            }
        }
        return cap;
    }

    public int getArmyUsed() {
        int used = 0;
        for (TroopType t : TroopType.values()) {
            used += getTroopCount(t) * t.getHousingSpace();
        }
        return used;
    }

    public int getQueueHousing() {
        int used = 0;
        for (TroopType t : trainingQueue) {
            used += t.getHousingSpace();
        }
        return used;
    }

    public int getHighestBarracksLevel() {
        int max = 0;
        for (BuildingInstance b : buildings) {
            if (b.getType().isBarracks() && b.getLevel() > 0) {
                max = Math.max(max, b.getLevel());
            }
        }
        return max;
    }

    public int getCompletedBarracksCount() {
        return countCompletedByType(BuildingType.BARRACKS);
    }

    public BuildingInstance getLaboratory() {
        for (BuildingInstance b : buildings) {
            if (b.getType().isLaboratory()) {
                return b;
            }
        }
        return null;
    }

    public int getLaboratoryLevel() {
        BuildingInstance lab = getLaboratory();
        return lab == null ? 0 : lab.getLevel();
    }

    public int getScaledTrainingTicks(TroopType type) {
        int baseTicks = ClashCraftConfig.scaledBuildTicks(type.getBaseTrainSeconds());
        int barracks = Math.max(1, getCompletedBarracksCount());
        double speedMult = 1.0 + 0.5 * (barracks - 1);
        return Math.max(20, (int) Math.round(baseTicks / speedMult));
    }

    public long getActiveResearchRefund() {
        if (researchTroop == null) return 0L;
        TroopLevelStats next = researchTroop.getNextStats(getTroopLevel(researchTroop));
        return next != null ? next.researchElixirCost() : 0L;
    }

    public Set<String> getClaimedAchievements() {
        return Collections.unmodifiableSet(claimedAchievements);
    }

    public boolean isAchievementClaimed(VillageAchievement achievement) {
        return claimedAchievements.contains(achievement.getId());
    }

    public void markAchievementClaimed(VillageAchievement achievement) {
        claimedAchievements.add(achievement.getId());
        notifiedAchievements.add(achievement.getId());
    }

    public boolean isAchievementNotified(VillageAchievement achievement) {
        return notifiedAchievements.contains(achievement.getId());
    }

    public void markAchievementNotified(VillageAchievement achievement) {
        notifiedAchievements.add(achievement.getId());
    }

    public boolean isAchievementCompleted(VillageAchievement achievement) {
        return achievement.isCompleted(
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

    public int countDefenses() {
        int count = 0;
        for (BuildingInstance b : buildings) {
            if (b.getType().isDefense()) {
                count++;
            }
        }
        return count;
    }

    public List<BuildingInstance> getBuildings() {
        return Collections.unmodifiableList(buildings);
    }

    public void addBuilding(BuildingInstance building) {
        buildings.add(building);
    }

    public boolean removeBuilding(UUID buildingId) {
        return buildings.removeIf(b -> b.getId().equals(buildingId));
    }

    public void clearBuildings() {
        buildings.clear();
    }

    public BuildingInstance findBuilding(UUID buildingId) {
        for (BuildingInstance b : buildings) {
            if (b.getId().equals(buildingId)) {
                return b;
            }
        }
        return null;
    }

    public BuildingInstance getTownHall() {
        for (BuildingInstance b : buildings) {
            if (b.getType() == BuildingType.TOWN_HALL) {
                return b;
            }
        }
        return null;
    }

    public int getTownHallLevel() {
        BuildingInstance th = getTownHall();
        return th == null ? 0 : th.getLevel();
    }

    public boolean hasTownHall() {
        return getTownHall() != null;
    }

    public int countByType(BuildingType type) {
        int count = 0;
        for (BuildingInstance b : buildings) {
            if (b.getType() == type) {
                count++;
            }
        }
        return count;
    }

    public int countCompletedByType(BuildingType type) {
        int count = 0;
        for (BuildingInstance b : buildings) {
            if (b.getType() == type && b.getLevel() > 0) {
                count++;
            }
        }
        return count;
    }

    public int getBusyBuilders() {
        int busy = 0;
        for (BuildingInstance b : buildings) {
            if (b.isBusy()) {
                busy++;
            }
        }
        return busy;
    }

    public boolean hasFreeBuilder() {
        return getBusyBuilders() < getBuilderCount();
    }

    public long getGoldCapacity() {
        long cap = 0L;
        for (BuildingInstance b : buildings) {
            if (b.getLevel() > 0) {
                cap += b.getCurrentStats().goldCapacityBonus();
            }
        }
        return Math.max(DEFAULT_BASE_CAPACITY, cap);
    }

    public long getElixirCapacity() {
        long cap = 0L;
        for (BuildingInstance b : buildings) {
            if (b.getLevel() > 0) {
                cap += b.getCurrentStats().elixirCapacityBonus();
            }
        }
        return Math.max(DEFAULT_BASE_CAPACITY, cap);
    }

    public long getDarkElixirCapacity() {
        long capacity = 0L;
        for (BuildingInstance building : buildings) {
            if (building.getLevel() > 0) capacity += building.getCurrentStats().darkElixirCapacityBonus();
        }
        return capacity;
    }

    public long addDarkElixirClamped(long amount) {
        if (amount <= 0 || getDarkElixirCapacity() <= 0) return 0L;
        long added = Math.min(amount, Math.max(0L, getDarkElixirCapacity() - darkElixir));
        darkElixir += added;
        return added;
    }

    public void addDarkElixirUncapped(long amount) {
        darkElixir = Math.max(0L, Math.min(100_000_000L, darkElixir + amount));
    }

    public boolean canAfford(long goldCost, long elixirCost) {
        return canAfford(goldCost, elixirCost, 0L, 0L);
    }

    public boolean canAfford(long goldCost, long elixirCost, long emeraldCost) {
        return canAfford(goldCost, elixirCost, emeraldCost, 0L);
    }

    public boolean canAfford(long goldCost, long elixirCost, long emeraldCost, long darkElixirCost) {
        return gold >= goldCost && elixir >= elixirCost && emeralds >= emeraldCost && darkElixir >= darkElixirCost;
    }

    public void spend(long goldCost, long elixirCost) {
        spend(goldCost, elixirCost, 0L, 0L);
    }

    public void spend(long goldCost, long elixirCost, long emeraldCost) {
        spend(goldCost, elixirCost, emeraldCost, 0L);
    }

    public void spend(long goldCost, long elixirCost, long emeraldCost, long darkElixirCost) {
        this.gold = Math.max(0L, this.gold - goldCost);
        this.elixir = Math.max(0L, this.elixir - elixirCost);
        this.emeralds = Math.max(0L, this.emeralds - emeraldCost);
        this.darkElixir = Math.max(0L, this.darkElixir - darkElixirCost);
    }

    public long addGoldClamped(long amount) {
        if (amount <= 0) {
            return 0;
        }
        long cap = getGoldCapacity();
        long space = Math.max(0L, cap - gold);
        long added = Math.min(amount, space);
        gold += added;
        return added;
    }

    public long addElixirClamped(long amount) {
        if (amount <= 0) {
            return 0;
        }
        long cap = getElixirCapacity();
        long space = Math.max(0L, cap - elixir);
        long added = Math.min(amount, space);
        elixir += added;
        return added;
    }

    public void addGoldUncapped(long amount) {
        this.gold = Math.max(0L, Math.min(100_000_000L, this.gold + amount));
    }

    public void addElixirUncapped(long amount) {
        this.elixir = Math.max(0L, Math.min(100_000_000L, this.elixir + amount));
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Owner", ownerId);
        tag.putLong("Gold", gold);
        tag.putLong("Elixir", elixir);
        tag.putLong("DarkElixir", darkElixir);
        tag.putLong("Emeralds", emeralds);
        tag.putInt("Builders", builderCount);
        tag.putLong("TotalGoldCollected", totalGoldCollected);
        tag.putLong("TotalElixirCollected", totalElixirCollected);
        tag.putInt("TotalUpgrades", totalUpgradesCompleted);
        tag.putInt("TotalDefenseKills", totalDefenseKills);
        tag.putInt("TotalTroopsTrained", totalTroopsTrained);
        tag.putInt("TotalBattlesWon", totalBattlesWon);
        tag.putInt("TotalBattleStars", totalBattleStars);
        tag.putString("BaseSkin", getBaseSkin().getId());
        ListTag skinUnlocks = new ListTag();
        for (String id : unlockedBaseSkins) skinUnlocks.add(StringTag.valueOf(id));
        tag.put("UnlockedBaseSkins", skinUnlocks);

        CompoundTag armyTag = new CompoundTag();
        for (TroopType t : TroopType.values()) {
            int c = getTroopCount(t);
            if (c > 0) armyTag.putInt(t.getId(), c);
        }
        tag.put("Army", armyTag);

        CompoundTag levelsTag = new CompoundTag();
        for (TroopType t : TroopType.values()) {
            int lv = getTroopLevel(t);
            if (lv > 1) levelsTag.putInt(t.getId(), lv);
        }
        tag.put("TroopLevels", levelsTag);

        ListTag queueTag = new ListTag();
        for (TroopType t : trainingQueue) {
            queueTag.add(StringTag.valueOf(t.getId()));
        }
        tag.put("TrainingQueue", queueTag);
        tag.putLong("TrainingStart", trainingStartTick);
        tag.putLong("TrainingEnd", trainingEndTick);
        if (researchTroop != null) {
            tag.putString("ResearchTroop", researchTroop.getId());
            tag.putLong("ResearchStart", researchStartTick);
            tag.putLong("ResearchEnd", researchEndTick);
        }

        ListTag claimed = new ListTag();
        for (String id : claimedAchievements) {
            claimed.add(StringTag.valueOf(id));
        }
        tag.put("ClaimedAchievements", claimed);

        ListTag notified = new ListTag();
        for (String id : notifiedAchievements) {
            notified.add(StringTag.valueOf(id));
        }
        tag.put("NotifiedAchievements", notified);

        ListTag list = new ListTag();
        for (BuildingInstance b : buildings) {
            list.add(b.save());
        }
        tag.put("Buildings", list);
        return tag;
    }

    public static PlayerVillage load(CompoundTag tag) {
        if (!tag.hasUUID("Owner")) {
            return null;
        }
        PlayerVillage village = new PlayerVillage(
                tag.getUUID("Owner"),
                tag.getLong("Gold"),
                tag.getLong("Elixir"),
                tag.getLong("Emeralds"),
                Math.max(1, tag.getInt("Builders"))
        );
        village.darkElixir = Math.max(0L, tag.getLong("DarkElixir"));
        village.totalGoldCollected = Math.max(0L, tag.getLong("TotalGoldCollected"));
        village.totalElixirCollected = Math.max(0L, tag.getLong("TotalElixirCollected"));
        village.totalUpgradesCompleted = Math.max(0, tag.getInt("TotalUpgrades"));
        village.totalDefenseKills = Math.max(0, tag.getInt("TotalDefenseKills"));
        village.totalTroopsTrained = Math.max(0, tag.getInt("TotalTroopsTrained"));
        village.totalBattlesWon = Math.max(0, tag.getInt("TotalBattlesWon"));
        village.totalBattleStars = Math.max(0, tag.getInt("TotalBattleStars"));
        village.baseSkinId = BaseSkin.byId(tag.getString("BaseSkin")).getId();
        ListTag unlockedSkins = tag.getList("UnlockedBaseSkins", Tag.TAG_STRING);
        for (int i = 0; i < unlockedSkins.size(); i++) {
            village.unlockedBaseSkins.add(BaseSkin.byId(unlockedSkins.getString(i)).getId());
        }
        village.unlockedBaseSkins.add(BaseSkin.CLASSIC.getId());
        if (!village.unlockedBaseSkins.contains(village.baseSkinId)) village.baseSkinId = BaseSkin.CLASSIC.getId();

        CompoundTag armyTag = tag.getCompound("Army");
        for (TroopType t : TroopType.values()) {
            int c = armyTag.getInt(t.getId());
            if (c > 0) village.setTroopCount(t, c);
        }
        CompoundTag levelsTag = tag.getCompound("TroopLevels");
        for (TroopType t : TroopType.values()) {
            if (levelsTag.contains(t.getId())) {
                village.setTroopLevel(t, levelsTag.getInt(t.getId()));
            }
        }
        ListTag queueTag = tag.getList("TrainingQueue", Tag.TAG_STRING);
        for (int i = 0; i < queueTag.size(); i++) {
            TroopType t = TroopType.byId(queueTag.getString(i));
            if (t != null) village.trainingQueue.add(t);
        }
        village.trainingStartTick = tag.getLong("TrainingStart");
        village.trainingEndTick = tag.getLong("TrainingEnd");
        if (tag.contains("ResearchTroop")) {
            TroopType rt = TroopType.byId(tag.getString("ResearchTroop"));
            if (rt != null) {
                village.researchTroop = rt;
                village.researchStartTick = tag.getLong("ResearchStart");
                village.researchEndTick = tag.getLong("ResearchEnd");
            }
        }

        ListTag claimed = tag.getList("ClaimedAchievements", Tag.TAG_STRING);
        for (int i = 0; i < claimed.size(); i++) {
            village.claimedAchievements.add(claimed.getString(i));
        }
        ListTag notified = tag.getList("NotifiedAchievements", Tag.TAG_STRING);
        for (int i = 0; i < notified.size(); i++) {
            village.notifiedAchievements.add(notified.getString(i));
        }

        ListTag list = tag.getList("Buildings", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            BuildingInstance instance = BuildingInstance.load(list.getCompound(i));
            if (instance != null) {
                village.addBuilding(instance);
            }
        }
        if (village.getDarkElixirCapacity() <= 0L) village.darkElixir = 0L;
        else village.darkElixir = Math.min(village.darkElixir, village.getDarkElixirCapacity());
        return village;
    }
}
