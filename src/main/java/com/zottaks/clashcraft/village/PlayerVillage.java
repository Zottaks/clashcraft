package com.zottaks.clashcraft.village;

import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.config.ClashCraftConfig;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class PlayerVillage {
    public static final long DEFAULT_BASE_CAPACITY = 1000L;

    private final UUID ownerId;
    private long gold;
    private long elixir;
    private int builderCount;
    private final List<BuildingInstance> buildings = new ArrayList<>();

    public PlayerVillage(UUID ownerId) {
        this.ownerId = ownerId;
        this.gold = ClashCraftConfig.COMMON.startingGold.get();
        this.elixir = ClashCraftConfig.COMMON.startingElixir.get();
        this.builderCount = ClashCraftConfig.COMMON.startingBuilders.get();
    }

    public PlayerVillage(UUID ownerId, long gold, long elixir, int builderCount) {
        this.ownerId = ownerId;
        this.gold = Math.max(0L, gold);
        this.elixir = Math.max(0L, elixir);
        this.builderCount = Math.max(1, builderCount);
    }

    public UUID getOwnerId() {
        return ownerId;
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

    public int getBuilderCount() {
        return builderCount + countCompletedByType(BuildingType.BUILDER_HUT);
    }

    public int getBaseBuilderCount() {
        return builderCount;
    }

    public void setBuilderCount(int builderCount) {
        this.builderCount = Math.max(1, builderCount);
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

    public boolean canAfford(long goldCost, long elixirCost) {
        return gold >= goldCost && elixir >= elixirCost;
    }

    public void spend(long goldCost, long elixirCost) {
        this.gold = Math.max(0L, this.gold - goldCost);
        this.elixir = Math.max(0L, this.elixir - elixirCost);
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
        tag.putInt("Builders", builderCount);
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
                Math.max(1, tag.getInt("Builders"))
        );
        ListTag list = tag.getList("Buildings", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            BuildingInstance instance = BuildingInstance.load(list.getCompound(i));
            if (instance != null) {
                village.addBuilding(instance);
            }
        }
        return village;
    }
}
