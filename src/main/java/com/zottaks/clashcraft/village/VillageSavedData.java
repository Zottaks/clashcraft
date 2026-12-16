package com.zottaks.clashcraft.village;

import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class VillageSavedData extends SavedData {
    private static final String DATA_NAME = "clashcraft_villages";
    private static final int PROTECT_MARGIN_Y = 1;

    private final Map<UUID, PlayerVillage> villages = new HashMap<>();
    private final Set<Long> protectedBlocks = new HashSet<>();

    public static VillageSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new Factory<>(VillageSavedData::new, VillageSavedData::load, null),
                DATA_NAME
        );
    }

    public PlayerVillage getOrCreate(UUID ownerId) {
        return villages.computeIfAbsent(ownerId, id -> {
            setDirty();
            return new PlayerVillage(id);
        });
    }

    public PlayerVillage getIfPresent(UUID ownerId) {
        return villages.get(ownerId);
    }

    public Collection<PlayerVillage> getAllVillages() {
        return villages.values();
    }

    public boolean overlapsAnyBuilding(BlockPos origin, BuildingType type) {
        for (PlayerVillage village : villages.values()) {
            for (BuildingInstance existing : village.getBuildings()) {
                if (existing.overlapsFootprint(origin, type.getSizeX(), type.getSizeZ())) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Non-wall buildings must leave at least {@link BuildingInstance#MIN_BUILDING_SPACING} empty blocks
     * between each other; walls can connect flush to walls and buildings.
     */
    public boolean violatesBuildingSpacing(BlockPos origin, BuildingType type) {
        if (type.isWall()) {
            return false;
        }
        for (PlayerVillage village : villages.values()) {
            for (BuildingInstance existing : village.getBuildings()) {
                if (existing.getType().isWall()) {
                    continue;
                }
                if (existing.overlapsFootprint(origin, type.getSizeX(), type.getSizeZ(), BuildingInstance.MIN_BUILDING_SPACING)) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean isProtected(BlockPos pos) {
        return protectedBlocks.contains(pos.asLong());
    }

    public void rebuildProtectionIndex() {
        protectedBlocks.clear();
        for (PlayerVillage village : villages.values()) {
            for (BuildingInstance building : village.getBuildings()) {
                addProtectionFor(building);
            }
        }
    }

    public void addProtectionFor(BuildingInstance building) {
        BlockPos origin = building.getOrigin();
        BuildingType type = building.getType();
        int maxY = type.isWall()
                ? type.getMaxHeight() - 1
                : Math.max(building.getCurrentHeight(), type.getMaxHeight()) + PROTECT_MARGIN_Y;
        for (int dy = 0; dy <= maxY; dy++) {
            for (int dx = 0; dx < type.getSizeX(); dx++) {
                for (int dz = 0; dz < type.getSizeZ(); dz++) {
                    protectedBlocks.add(BlockPos.asLong(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz));
                }
            }
        }
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (PlayerVillage village : villages.values()) {
            list.add(village.save());
        }
        tag.put("Villages", list);
        return tag;
    }

    public static VillageSavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        VillageSavedData data = new VillageSavedData();
        ListTag list = tag.getList("Villages", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            PlayerVillage village = PlayerVillage.load(list.getCompound(i));
            if (village != null) {
                data.villages.put(village.getOwnerId(), village);
            }
        }
        data.rebuildProtectionIndex();
        return data;
    }
}
