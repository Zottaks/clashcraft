package com.zottaks.clashcraft.building;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

public class BuildingInstance {
    /** Minimum clear gap (in blocks) required between any two non-wall buildings. */
    public static final int MIN_BUILDING_SPACING = 3;

    private final UUID id;
    private final UUID ownerId;
    private final BuildingType type;
    private BlockPos origin;
    private int level;
    private int targetLevel;
    private long taskStartTick;
    private long taskEndTick;
    private double storedResource;
    private int rotation;

    public BuildingInstance(
            UUID id,
            UUID ownerId,
            BuildingType type,
            BlockPos origin,
            int level,
            int targetLevel,
            long taskStartTick,
            long taskEndTick,
            double storedResource
    ) {
        this.id = id;
        this.ownerId = ownerId;
        this.type = type;
        this.origin = origin.immutable();
        this.level = level;
        this.targetLevel = targetLevel;
        this.taskStartTick = taskStartTick;
        this.taskEndTick = taskEndTick;
        this.storedResource = storedResource;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public BuildingType getType() {
        return type;
    }

    public BlockPos getOrigin() {
        return origin;
    }

    public void setOrigin(BlockPos origin) {
        this.origin = origin.immutable();
    }

    /** Quarter-turn clockwise orientation; used by the square cannon blueprint. */
    public int getRotation() {
        return rotation & 3;
    }

    public void setRotation(int rotation) {
        this.rotation = Math.floorMod(rotation, 4);
    }

    public int getLevel() {
        return level;
    }

    public void setLevel(int level) {
        this.level = level;
    }

    public int getTargetLevel() {
        return targetLevel;
    }

    public void setTargetLevel(int targetLevel) {
        this.targetLevel = targetLevel;
    }

    public long getTaskStartTick() {
        return taskStartTick;
    }

    public long getTaskEndTick() {
        return taskEndTick;
    }

    public boolean isBusy() {
        return targetLevel > 0;
    }

    public boolean isInitialConstruction() {
        return level == 0 && targetLevel == 1;
    }

    public void startTask(int nextLevel, long startTick, long durationTicks) {
        this.targetLevel = nextLevel;
        this.taskStartTick = startTick;
        this.taskEndTick = startTick + Math.max(1L, durationTicks);
    }

    public void completeTask() {
        if (this.targetLevel > 0) {
            this.level = this.targetLevel;
        }
        this.targetLevel = 0;
        this.taskStartTick = 0L;
        this.taskEndTick = 0L;
    }

    public double getStoredResource() {
        return storedResource;
    }

    public void setStoredResource(double storedResource) {
        this.storedResource = Math.max(0.0, storedResource);
    }

    public int getStoredWhole() {
        return (int) Math.floor(storedResource + 1e-6);
    }

    public int getCurrentHeight() {
        int refLevel = Math.max(1, isBusy() ? targetLevel : level);
        return type.getStats(refLevel).height();
    }

    public BuildingLevelStats getCurrentStats() {
        return type.getStats(Math.max(1, level));
    }

    public BuildingLevelStats getNextStats() {
        if (level >= type.getMaxLevel()) {
            return null;
        }
        return type.getStats(level + 1);
    }

    public float getProgress(long currentTick) {
        if (!isBusy()) {
            return 1.0F;
        }
        long total = Math.max(1L, taskEndTick - taskStartTick);
        long elapsed = currentTick - taskStartTick;
        return Math.max(0.0F, Math.min(1.0F, (float) elapsed / (float) total));
    }

    public long getRemainingTicks(long currentTick) {
        if (!isBusy()) {
            return 0L;
        }
        return Math.max(0L, taskEndTick - currentTick);
    }

    public AABB getBoundingBox() {
        return new AABB(
                origin.getX(),
                origin.getY(),
                origin.getZ(),
                origin.getX() + type.getSizeX(),
                origin.getY() + getCurrentHeight(),
                origin.getZ() + type.getSizeZ()
        );
    }

    public Vec3 getCenter() {
        return new Vec3(
                origin.getX() + type.getSizeX() * 0.5,
                origin.getY() + getCurrentHeight() * 0.5,
                origin.getZ() + type.getSizeZ() * 0.5
        );
    }

    public Vec3 getTopCenter() {
        return new Vec3(
                origin.getX() + type.getSizeX() * 0.5,
                origin.getY() + getCurrentHeight() + 1.0,
                origin.getZ() + type.getSizeZ() * 0.5
        );
    }

    public boolean overlapsFootprint(BlockPos otherOrigin, int otherSizeX, int otherSizeZ) {
        return overlapsFootprint(otherOrigin, otherSizeX, otherSizeZ, 0);
    }

    public boolean overlapsFootprint(BlockPos otherOrigin, int otherSizeX, int otherSizeZ, int margin) {
        int ax0 = origin.getX() - margin;
        int ax1 = origin.getX() + type.getSizeX() - 1 + margin;
        int az0 = origin.getZ() - margin;
        int az1 = origin.getZ() + type.getSizeZ() - 1 + margin;

        int bx0 = otherOrigin.getX();
        int bx1 = otherOrigin.getX() + otherSizeX - 1;
        int bz0 = otherOrigin.getZ();
        int bz1 = otherOrigin.getZ() + otherSizeZ - 1;

        return ax0 <= bx1 && ax1 >= bx0 && az0 <= bz1 && az1 >= bz0;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("Id", id);
        tag.putUUID("Owner", ownerId);
        tag.putString("Type", type.getId());
        tag.putInt("X", origin.getX());
        tag.putInt("Y", origin.getY());
        tag.putInt("Z", origin.getZ());
        tag.putInt("Level", level);
        tag.putInt("TargetLevel", targetLevel);
        tag.putLong("TaskStart", taskStartTick);
        tag.putLong("TaskEnd", taskEndTick);
        tag.putDouble("Stored", storedResource);
        tag.putInt("Rotation", getRotation());
        return tag;
    }

    public static BuildingInstance load(CompoundTag tag) {
        BuildingType type = BuildingType.byId(tag.getString("Type"));
        if (type == null || !tag.hasUUID("Id") || !tag.hasUUID("Owner")) {
            return null;
        }
        int loadedLevel = Math.min(Math.max(0, tag.getInt("Level")), type.getMaxLevel());
        int loadedTarget = tag.getInt("TargetLevel");
        long taskStart = tag.getLong("TaskStart");
        long taskEnd = tag.getLong("TaskEnd");
        if (loadedTarget > type.getMaxLevel()) {
            loadedLevel = Math.max(1, loadedLevel);
            loadedTarget = 0;
            taskStart = 0L;
            taskEnd = 0L;
        }
        BuildingInstance loaded = new BuildingInstance(
                tag.getUUID("Id"),
                tag.getUUID("Owner"),
                type,
                new BlockPos(tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z")),
                loadedLevel,
                loadedTarget,
                taskStart,
                taskEnd,
                tag.getDouble("Stored")
        );
        loaded.setRotation(tag.getInt("Rotation"));
        return loaded;
    }

    public void writeToBuf(FriendlyByteBuf buf) {
        buf.writeUUID(id);
        buf.writeUUID(ownerId);
        buf.writeVarInt(type.ordinal());
        buf.writeBlockPos(origin);
        buf.writeVarInt(level);
        buf.writeVarInt(targetLevel);
        buf.writeVarLong(taskStartTick);
        buf.writeVarLong(taskEndTick);
        buf.writeDouble(storedResource);
        buf.writeVarInt(getRotation());
    }

    public static BuildingInstance readFromBuf(FriendlyByteBuf buf) {
        UUID id = buf.readUUID();
        UUID ownerId = buf.readUUID();
        BuildingType type = BuildingType.byOrdinal(buf.readVarInt());
        if (type == null) {
            type = BuildingType.TOWN_HALL;
        }
        BlockPos origin = buf.readBlockPos();
        int level = buf.readVarInt();
        int targetLevel = buf.readVarInt();
        long taskStart = buf.readVarLong();
        long taskEnd = buf.readVarLong();
        double stored = buf.readDouble();
        BuildingInstance building = new BuildingInstance(id, ownerId, type, origin, level, targetLevel, taskStart, taskEnd, stored);
        building.setRotation(buf.readVarInt());
        return building;
    }
}
