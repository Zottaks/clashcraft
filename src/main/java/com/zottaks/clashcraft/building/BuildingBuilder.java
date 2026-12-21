package com.zottaks.clashcraft.building;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.config.ClashCraftConfig;
import com.zottaks.clashcraft.village.VillageFx;
import com.zottaks.clashcraft.village.VillageTerritory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.Map;
import java.util.Optional;

public final class BuildingBuilder {
    private static final int SILENT_SET_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int CLEAR_MARGIN_Y = 5;
    private static final int FOUNDATION_DEPTH = 4;

    private BuildingBuilder() {
    }

    /**
     * Checks whether the terrain at {@code origin} is solid, dry, and within the configured slope tolerance.
     */
    public static boolean isTerrainSuitable(LevelReader level, BlockPos origin, BuildingType type) {
        int minY = level.getMinBuildHeight() + 1;
        int maxY = level.getMaxBuildHeight() - type.getMaxHeight() - CLEAR_MARGIN_Y - 1;
        if (origin.getY() < minY || origin.getY() > maxY) {
            return false;
        }

        int maxSlope = ClashCraftConfig.COMMON_SPEC.isLoaded() ? ClashCraftConfig.COMMON.maxTerrainSlope.get() : 2;
        int lowest = Integer.MAX_VALUE;
        int highest = Integer.MIN_VALUE;

        for (int dx = 0; dx < type.getSizeX(); dx++) {
            for (int dz = 0; dz < type.getSizeZ(); dz++) {
                int x = origin.getX() + dx;
                int z = origin.getZ() + dz;
                int surfaceY = findGroundY(level, x, origin.getY(), z);
                if (surfaceY == Integer.MIN_VALUE) {
                    return false;
                }
                BlockPos surfacePos = new BlockPos(x, surfaceY, z);
                BlockState surfaceState = level.getBlockState(surfacePos);
                if (!surfaceState.getFluidState().isEmpty()) {
                    return false;
                }
                BlockState aboveState = level.getBlockState(surfacePos.above());
                if (!aboveState.getFluidState().isEmpty()) {
                    return false;
                }
                if (Math.abs(surfaceY - origin.getY()) > maxSlope) {
                    return false;
                }
                lowest = Math.min(lowest, surfaceY);
                highest = Math.max(highest, surfaceY);
            }
        }
        return (highest - lowest) <= maxSlope;
    }

    /**
     * Finds the Y coordinate of the top solid terrain block around {@code hintY}, ignoring leaves/logs/grass.
     */
    public static int findGroundY(LevelReader level, int x, int hintY, int z) {
        int startY = Math.min(level.getMaxBuildHeight() - 2, Math.max(hintY + 6, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z)));
        int minSearch = Math.max(level.getMinBuildHeight(), hintY - 10);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos(x, startY, z);
        for (int y = startY; y >= minSearch; y--) {
            cursor.setY(y);
            BlockState state = level.getBlockState(cursor);
            if (!state.getFluidState().isEmpty()) {
                return y; // caller rejects fluids
            }
            if (isTerrainIgnored(state)) {
                continue;
            }
            if (!state.isAir() && !state.canBeReplaced()) {
                return y;
            }
        }
        return Integer.MIN_VALUE;
    }

    private static boolean isTerrainIgnored(BlockState state) {
        return state.isAir()
                || state.canBeReplaced()
                || state.is(BlockTags.LEAVES)
                || state.is(BlockTags.FLOWERS)
                || state.is(BlockTags.SAPLINGS)
                || state.is(BlockTags.CROPS)
                || state.is(BlockTags.REPLACEABLE_BY_TREES);
    }

    public static void placeScaffolding(ServerLevel level, BuildingInstance building) {
        clearBuildingVolume(level, building.getOrigin(), building.getType());
        fillFoundation(level, building.getOrigin(), building.getType());
        BuildingBlueprints.Canvas canvas = BuildingBlueprints.buildScaffolding(
                building.getType(),
                building.getLevel(),
                building.getTargetLevel()
        );
        applyCanvas(level, building.getOrigin(), canvas,
                isManuallyRotatable(building.getType()) ? building.getRotation() : 0);
        spawnParticlesAndSound(level, building, false);
    }

    public static void placeCompletedBuilding(ServerLevel level, BuildingInstance building) {
        placeCompletedBuildingInternal(level, building, true);
    }

    public static void placeCompletedBuildingSilent(ServerLevel level, BuildingInstance building) {
        placeCompletedBuildingInternal(level, building, false);
    }

    /**
     * Places a procedural blueprint directly at {@code origin} without needing a {@link BuildingInstance}.
     */
    public static void placeBlueprintDirect(ServerLevel level, BlockPos origin, BuildingType type, int levelNum) {
        placeBlueprintDirect(level, origin, type, levelNum, 0);
    }

    public static void placeBlueprintDirect(ServerLevel level, BlockPos origin, BuildingType type, int levelNum, int rotation) {
        BuildingBlueprints.Canvas canvas = BuildingBlueprints.build(type, levelNum);
        applyCanvas(level, origin, canvas, isManuallyRotatable(type) ? rotation : 0);
        if (type.isWall()) {
            updateAdjacentWalls(level, origin, type);
        }
    }

    public static boolean isManuallyRotatable(BuildingType type) {
        return type == BuildingType.CANNON || type == BuildingType.AIR_SWEEPER;
    }

    /**
     * Clears a destroyed enemy building and leaves Clash of Clans-style scorched rubble on the ground.
     */
    public static void placeRubble(ServerLevel level, BlockPos origin, BuildingType type) {
        clearBuildingVolume(level, origin, type);
        int sx = type.getSizeX();
        int sz = type.getSizeZ();
        for (int dx = 0; dx < sx; dx++) {
            for (int dz = 0; dz < sz; dz++) {
                BlockPos floor = origin.offset(dx, 0, dz);
                level.removeBlockEntity(floor);
                int h = (dx * 31 + dz * 17 + origin.getX() * 13 + origin.getZ() * 7) & 7;
                if (type.isWall()) {
                    level.setBlock(floor, Blocks.COARSE_DIRT.defaultBlockState(), SILENT_SET_FLAGS);
                } else if (dx == 0 || dz == 0 || dx == sx - 1 || dz == sz - 1) {
                    level.setBlock(floor, (h < 4 ? Blocks.COARSE_DIRT : Blocks.GRAVEL).defaultBlockState(), SILENT_SET_FLAGS);
                } else {
                    BlockState rub = switch (h) {
                        case 0, 1 -> Blocks.COBBLESTONE.defaultBlockState();
                        case 2, 3 -> Blocks.GRAVEL.defaultBlockState();
                        case 4 -> Blocks.COAL_BLOCK.defaultBlockState();
                        default -> Blocks.COARSE_DIRT.defaultBlockState();
                    };
                    level.setBlock(floor, rub, SILENT_SET_FLAGS);
                    if (h == 1 || h == 5) {
                        BlockPos above = floor.above();
                        level.removeBlockEntity(above);
                        level.setBlock(above, Blocks.COBBLESTONE_SLAB.defaultBlockState(), SILENT_SET_FLAGS);
                    }
                }
            }
        }
        if (type.isWall()) {
            updateAdjacentWalls(level, origin, type);
        }
    }

    private static void placeCompletedBuildingInternal(ServerLevel level, BuildingInstance building, boolean playEffects) {
        clearBuildingVolume(level, building.getOrigin(), building.getType());
        fillFoundation(level, building.getOrigin(), building.getType());

        ResourceLocation structureId = ClashCraftMod.id(building.getType().getId() + "_lv" + building.getLevel());
        Optional<StructureTemplate> customTemplate = level.getStructureManager().get(structureId);
        if (customTemplate.isPresent()) {
            customTemplate.get().placeInWorld(
                    level,
                    building.getOrigin(),
                    building.getOrigin(),
                    new StructurePlaceSettings(),
                    level.random,
                    SILENT_SET_FLAGS
            );
        } else {
            BuildingBlueprints.Canvas canvas = BuildingBlueprints.build(building.getType(), building.getLevel());
            applyCanvas(level, building.getOrigin(), canvas,
                    isManuallyRotatable(building.getType()) ? building.getRotation() : 0);
        }
        if (building.getType().isWall()) {
            updateAdjacentWalls(level, building.getOrigin(), building.getType());
        }
        if (playEffects) {
            spawnParticlesAndSound(level, building, true);
        }
    }

    public static void clearForDemolition(ServerLevel level, BuildingInstance building) {
        clearBuildingVolume(level, building.getOrigin(), building.getType());
        BlockPos origin = building.getOrigin();
        BuildingType type = building.getType();
        for (int dx = 0; dx < type.getSizeX(); dx++) {
            for (int dz = 0; dz < type.getSizeZ(); dz++) {
                BlockPos floor = origin.offset(dx, 0, dz);
                level.removeBlockEntity(floor);
                level.setBlock(floor, VillageTerritory.getLawnBlock(level, floor.getX(), floor.getZ()), SILENT_SET_FLAGS);
            }
        }
        if (type.isWall()) {
            updateAdjacentWalls(level, origin, type);
        }
        var center = building.getCenter();
        VillageFx.spawnParticles(level, ParticleTypes.CLOUD, center.x, origin.getY() + 1.5, center.z, type.isWall() ? 8 : 24,
                type.getSizeX() * 0.35, 0.8, type.getSizeZ() * 0.35, 0.04);
        VillageFx.playSound(level, center.x, center.y, center.z, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.9F, 0.85F);
    }

    public static void updateAdjacentWalls(ServerLevel level, BlockPos origin, BuildingType type) {
        int height = type.getMaxHeight() + 1;
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            for (int dy = 0; dy <= height; dy++) {
                BlockPos neighbor = origin.relative(dir).above(dy);
                if (!level.isLoaded(neighbor)) {
                    continue;
                }
                BlockState current = level.getBlockState(neighbor);
                if (current.isAir()) {
                    continue;
                }
                BlockState updated = Block.updateFromNeighbourShapes(current, level, neighbor);
                if (!updated.isAir() && updated != current) {
                    level.setBlock(neighbor, updated, SILENT_SET_FLAGS);
                }
            }
        }
    }

    private static void clearBuildingVolume(ServerLevel level, BlockPos origin, BuildingType type) {
        int maxClearY = type.getMaxHeight() + CLEAR_MARGIN_Y;
        // Clear top-down using immutable BlockPos to avoid falling/attached glitches or BlockEntity aliasing
        for (int dy = maxClearY; dy >= 0; dy--) {
            for (int dx = 0; dx < type.getSizeX(); dx++) {
                for (int dz = 0; dz < type.getSizeZ(); dz++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    if (!level.getBlockState(pos).isAir()) {
                        level.removeBlockEntity(pos);
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), SILENT_SET_FLAGS);
                    }
                }
            }
        }
    }

    private static void fillFoundation(ServerLevel level, BlockPos origin, BuildingType type) {
        for (int dx = 0; dx < type.getSizeX(); dx++) {
            for (int dz = 0; dz < type.getSizeZ(); dz++) {
                for (int dy = 1; dy <= FOUNDATION_DEPTH; dy++) {
                    int fy = origin.getY() - dy;
                    if (fy <= level.getMinBuildHeight()) {
                        break;
                    }
                    BlockPos pos = new BlockPos(origin.getX() + dx, fy, origin.getZ() + dz);
                    BlockState state = level.getBlockState(pos);
                    if (state.isAir() || state.canBeReplaced() || !state.getFluidState().isEmpty() || state.is(BlockTags.LEAVES)) {
                        level.setBlock(pos, (dy == 1 ? Blocks.COBBLESTONE : Blocks.DIRT).defaultBlockState(), SILENT_SET_FLAGS);
                    } else {
                        break;
                    }
                }
            }
        }
    }

    private static void applyCanvas(ServerLevel level, BlockPos origin, BuildingBlueprints.Canvas canvas) {
        applyCanvas(level, origin, canvas, 0);
    }

    /** Rotates every block state and cell inside a square footprint; never spills beyond the footprint. */
    private static void applyCanvas(ServerLevel level, BlockPos origin, BuildingBlueprints.Canvas canvas, int quarterTurns) {
        int turns = canvas.getSizeX() == canvas.getSizeZ() ? Math.floorMod(quarterTurns, 4) : 0;
        for (Map.Entry<Long, BlockState> entry : canvas.getBlocks().entrySet()) {
            long key = entry.getKey();
            int x = BuildingBlueprints.Canvas.unpackX(key);
            int y = BuildingBlueprints.Canvas.unpackY(key);
            int z = BuildingBlueprints.Canvas.unpackZ(key);
            BlockState state = entry.getValue();
            for (int i = 0; i < turns; i++) {
                int nextX = canvas.getSizeX() - 1 - z;
                z = x;
                x = nextX;
                state = state.rotate(Rotation.CLOCKWISE_90);
            }
            BlockPos pos = origin.offset(x, y, z);
            level.removeBlockEntity(pos);
            level.setBlock(pos, state, SILENT_SET_FLAGS);
        }
        // Update neighbor-dependent shapes (stairs, fences, walls, glass panes, rails) without dropping items
        for (Map.Entry<Long, BlockState> entry : canvas.getBlocks().entrySet()) {
            long key = entry.getKey();
            int x = BuildingBlueprints.Canvas.unpackX(key);
            int y = BuildingBlueprints.Canvas.unpackY(key);
            int z = BuildingBlueprints.Canvas.unpackZ(key);
            for (int i = 0; i < turns; i++) {
                int nextX = canvas.getSizeX() - 1 - z;
                z = x;
                x = nextX;
            }
            BlockPos pos = origin.offset(x, y, z);
            BlockState current = level.getBlockState(pos);
            BlockState updated = Block.updateFromNeighbourShapes(current, level, pos);
            if (!updated.isAir() && updated != current) {
                level.setBlock(pos, updated, SILENT_SET_FLAGS);
            }
        }
    }

    private static void spawnParticlesAndSound(ServerLevel level, BuildingInstance building, boolean completed) {
        var center = building.getCenter();
        BuildingType type = building.getType();
        if (type.isWall()) {
            VillageFx.spawnParticles(level, ParticleTypes.CLOUD, center.x, building.getOrigin().getY() + 1.4, center.z, 6,
                    0.28, 0.5, 0.28, 0.02);
            var sound = switch (building.getLevel()) {
                case 1 -> SoundEvents.WOOD_PLACE;
                case 2 -> SoundEvents.STONE_PLACE;
                default -> SoundEvents.DEEPSLATE_BRICKS_PLACE;
            };
            VillageFx.playSound(level, center.x, center.y, center.z, sound, SoundSource.BLOCKS, 0.85F, 1.05F);
            return;
        }
        if (completed) {
            VillageFx.spawnParticles(level, ParticleTypes.HAPPY_VILLAGER, center.x, building.getOrigin().getY() + 2.0, center.z, 35,
                    type.getSizeX() * 0.45, building.getCurrentHeight() * 0.35, type.getSizeZ() * 0.45, 0.08);
            VillageFx.spawnParticles(level, ParticleTypes.FIREWORK, center.x, building.getOrigin().getY() + building.getCurrentHeight() + 0.5, center.z, 18,
                    type.getSizeX() * 0.25, 0.5, type.getSizeZ() * 0.25, 0.08);
            VillageFx.playSound(level, center.x, center.y, center.z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.9F, 1.15F);
        } else {
            VillageFx.spawnParticles(level, ParticleTypes.CLOUD, center.x, building.getOrigin().getY() + 1.5, center.z, 20,
                    type.getSizeX() * 0.4, 0.8, type.getSizeZ() * 0.4, 0.03);
            VillageFx.playSound(level, center.x, center.y, center.z, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0F, 0.95F);
        }
    }

    public static void spawnCollectEffects(ServerLevel level, BuildingInstance building, boolean isGold) {
        var top = building.getTopCenter();
        VillageFx.spawnParticles(
                level,
                isGold ? ParticleTypes.WAX_ON : ParticleTypes.PORTAL,
                top.x, top.y - 0.5, top.z,
                16, 0.8, 0.5, 0.8, 0.05
        );
        VillageFx.playSound(level, top.x, top.y, top.z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.75F, isGold ? 1.25F : 0.95F);
    }
}
