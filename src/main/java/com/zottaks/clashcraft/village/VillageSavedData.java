package com.zottaks.clashcraft.village;

import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class VillageSavedData extends SavedData {
    private static final String DATA_NAME = "clashcraft_villages";
    private static final int PROTECT_MARGIN_Y = 1;

    public record BattleReturnRecord(ResourceKey<Level> dimension, Vec3 pos, float yaw, float pitch, GameType gameType) {
    }

    private final Map<UUID, PlayerVillage> villages = new HashMap<>();
    private final Set<Long> protectedBlocks = new HashSet<>();
    private final Map<UUID, BattleReturnRecord> battleReturns = new HashMap<>();

    public void putBattleReturn(UUID playerId, ResourceKey<Level> dim, Vec3 pos, float yaw, float pitch, GameType gameType) {
        battleReturns.put(playerId, new BattleReturnRecord(dim, pos, yaw, pitch, gameType));
        setDirty();
    }

    public BattleReturnRecord removeBattleReturn(UUID playerId) {
        BattleReturnRecord rec = battleReturns.remove(playerId);
        if (rec != null) setDirty();
        return rec;
    }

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
        return overlapsAnyBuilding(origin, type, null);
    }

    public boolean overlapsAnyBuilding(BlockPos origin, BuildingType type, UUID ignoredBuildingId) {
        for (PlayerVillage village : villages.values()) {
            for (BuildingInstance existing : village.getBuildings()) {
                if (ignoredBuildingId != null && ignoredBuildingId.equals(existing.getId())) continue;
                if (existing.overlapsFootprint(origin, type.getSizeX(), type.getSizeZ())) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Enforces the same clear gap around all buildings and walls. Wall segments may touch other
     * wall segments, but a wall must remain MIN_BUILDING_SPACING blocks clear of every structure.
     */
    public boolean violatesBuildingSpacing(BlockPos origin, BuildingType type) {
        return violatesBuildingSpacing(origin, type, null);
    }

    public boolean violatesBuildingSpacing(BlockPos origin, BuildingType type, UUID ignoredBuildingId) {
        for (PlayerVillage village : villages.values()) {
            for (BuildingInstance existing : village.getBuildings()) {
                if (ignoredBuildingId != null && ignoredBuildingId.equals(existing.getId())) continue;
                int margin = type.isWall() && existing.getType().isWall()
                        ? 0 : BuildingInstance.MIN_BUILDING_SPACING;
                if (existing.overlapsFootprint(origin, type.getSizeX(), type.getSizeZ(), margin)) {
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
        ListTag retList = new ListTag();
        for (Map.Entry<UUID, BattleReturnRecord> entry : battleReturns.entrySet()) {
            CompoundTag rt = new CompoundTag();
            BattleReturnRecord r = entry.getValue();
            rt.putUUID("Id", entry.getKey());
            rt.putString("Dim", r.dimension().location().toString());
            rt.putDouble("X", r.pos().x);
            rt.putDouble("Y", r.pos().y);
            rt.putDouble("Z", r.pos().z);
            rt.putFloat("Yaw", r.yaw());
            rt.putFloat("Pitch", r.pitch());
            rt.putInt("GM", r.gameType().getId());
            retList.add(rt);
        }
        tag.put("BattleReturns", retList);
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
        ListTag retList = tag.getList("BattleReturns", Tag.TAG_COMPOUND);
        for (int i = 0; i < retList.size(); i++) {
            CompoundTag rt = retList.getCompound(i);
            if (!rt.hasUUID("Id")) continue;
            ResourceLocation dimLoc = ResourceLocation.tryParse(rt.getString("Dim"));
            ResourceKey<Level> dim = dimLoc != null ? ResourceKey.create(Registries.DIMENSION, dimLoc) : Level.OVERWORLD;
            data.battleReturns.put(rt.getUUID("Id"), new BattleReturnRecord(
                    dim,
                    new Vec3(rt.getDouble("X"), rt.getDouble("Y"), rt.getDouble("Z")),
                    rt.getFloat("Yaw"),
                    rt.getFloat("Pitch"),
                    GameType.byId(rt.getInt("GM"))
            ));
        }
        data.rebuildProtectionIndex();
        return data;
    }
}
