package com.zottaks.clashcraft.village;

import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Random;

/**
 * Defines each village's square Clash of Clans buildable territory and terraforms the surrounding
 * meadow, perimeter border, pine forest ring, rocks, bushes, and flowers when a Town Hall is placed.
 */
public final class VillageTerritory {
    /** Half-width of the buildable square centered on the Town Hall (57x57 buildable tiles). */
    public static final int BUILD_HALF = 28;
    /** Outer half-width including the perimeter border path and decorative pine forest (73x73 total). */
    public static final int BORDER_HALF = 36;
    private static final int FILL_DEPTH = 6;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    private VillageTerritory() {
    }

    public static int centerX(BuildingInstance townHall) {
        return townHall.getOrigin().getX() + BuildingType.TOWN_HALL.getSizeX() / 2;
    }

    public static int centerZ(BuildingInstance townHall) {
        return townHall.getOrigin().getZ() + BuildingType.TOWN_HALL.getSizeZ() / 2;
    }

    public static int minBuildX(BuildingInstance townHall) {
        return centerX(townHall) - BUILD_HALF;
    }

    public static int maxBuildX(BuildingInstance townHall) {
        return centerX(townHall) + BUILD_HALF;
    }

    public static int minBuildZ(BuildingInstance townHall) {
        return centerZ(townHall) - BUILD_HALF;
    }

    public static int maxBuildZ(BuildingInstance townHall) {
        return centerZ(townHall) + BUILD_HALF;
    }

    public static boolean isInsideBuildArea(BuildingInstance townHall, BlockPos origin, BuildingType type) {
        if (townHall == null) {
            return type == BuildingType.TOWN_HALL;
        }
        int minX = minBuildX(townHall);
        int maxX = maxBuildX(townHall);
        int minZ = minBuildZ(townHall);
        int maxZ = maxBuildZ(townHall);
        return origin.getX() >= minX
                && origin.getX() + type.getSizeX() - 1 <= maxX
                && origin.getZ() >= minZ
                && origin.getZ() + type.getSizeZ() - 1 <= maxZ;
    }

    /**
     * Iconic subtle Clash of Clans 2x2 vibrant green grass/moss checkerboard.
     */
    public static BlockState getLawnBlock(int worldX, int worldZ) {
        boolean alt = ((Math.floorDiv(worldX, 2) + Math.floorDiv(worldZ, 2)) & 1) == 0;
        return alt ? Blocks.GRASS_BLOCK.defaultBlockState() : Blocks.MOSS_BLOCK.defaultBlockState();
    }

    /**
     * Flattens and decorates a Clash of Clans-style village clearing around {@code thOrigin}.
     * If {@code protectedData} is non-null, existing protected building columns are preserved.
     */
    public static void terraformAroundTownHall(ServerLevel level, BlockPos thOrigin, VillageSavedData protectedData) {
        int cx = thOrigin.getX() + BuildingType.TOWN_HALL.getSizeX() / 2;
        int cy = thOrigin.getY();
        int cz = thOrigin.getZ() + BuildingType.TOWN_HALL.getSizeZ() / 2;
        int minY = level.getMinBuildHeight() + 1;
        int maxY = level.getMaxBuildHeight() - 1;
        Random rng = new Random(BlockPos.asLong(cx, cy, cz) ^ 0x434C415348L);

        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        // 1. Flatten inner lawn + perimeter path + outer forest ground
        for (int dx = -BORDER_HALF; dx <= BORDER_HALF; dx++) {
            for (int dz = -BORDER_HALF; dz <= BORDER_HALF; dz++) {
                int x = cx + dx;
                int z = cz + dz;
                if (!level.hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                if (protectedData != null && isColumnProtected(protectedData, x, cy, z)) {
                    continue;
                }

                int cheb = Math.max(Math.abs(dx), Math.abs(dz));
                int surfaceHint = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                int clearTop = Math.min(maxY, Math.max(cy + 14, surfaceHint + 2));

                for (int y = cy + 1; y <= clearTop; y++) {
                    cursor.set(x, y, z);
                    BlockState st = level.getBlockState(cursor);
                    if (!st.isAir()) {
                        level.removeBlockEntity(cursor);
                        level.setBlock(cursor.immutable(), Blocks.AIR.defaultBlockState(), FLAGS);
                    }
                }

                // Fill hollows/water underneath so the clearing is completely solid
                int fillMin = Math.max(minY, cy - FILL_DEPTH);
                for (int y = cy - 1; y >= fillMin; y--) {
                    cursor.set(x, y, z);
                    BlockState st = level.getBlockState(cursor);
                    if (st.isAir() || st.canBeReplaced() || !st.getFluidState().isEmpty()) {
                        BlockState fill = (cy - y <= 3) ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState();
                        level.setBlock(cursor.immutable(), fill, FLAGS);
                    } else {
                        break;
                    }
                }

                BlockPos groundPos = new BlockPos(x, cy, z);
                BlockState ground;
                if (cheb <= 4 && protectedData == null) {
                    // Warm dirt-path courtyard hugging the Town Hall
                    ground = Blocks.DIRT_PATH.defaultBlockState();
                } else if (cheb <= BUILD_HALF) {
                    ground = getLawnBlock(x, z);
                } else if (cheb == BUILD_HALF + 1) {
                    // Crisp border trim path marking the buildable village edge
                    ground = Blocks.DIRT_PATH.defaultBlockState();
                } else {
                    int roll = rng.nextInt(10);
                    if (roll < 5) {
                        ground = Blocks.GRASS_BLOCK.defaultBlockState();
                    } else if (roll < 8) {
                        ground = Blocks.MOSS_BLOCK.defaultBlockState();
                    } else if (roll == 8) {
                        ground = Blocks.PODZOL.defaultBlockState();
                    } else {
                        ground = Blocks.COARSE_DIRT.defaultBlockState();
                    }
                }
                level.removeBlockEntity(groundPos);
                level.setBlock(groundPos, ground, FLAGS);
            }
        }

        // 2. Decorative boundary pillars along the border ring (cheb == BUILD_HALF + 1)
        int b = BUILD_HALF + 1;
        for (int sx : new int[]{-b, b}) {
            for (int sz : new int[]{-b, b}) {
                BlockPos corner = new BlockPos(cx + sx, cy, cz + sz);
                if (level.hasChunk(corner.getX() >> 4, corner.getZ() >> 4)) {
                    setSafe(level, corner, Blocks.STONE_BRICKS.defaultBlockState());
                    setSafe(level, corner.above(1), Blocks.STONE_BRICKS.defaultBlockState());
                    setSafe(level, corner.above(2), Blocks.LANTERN.defaultBlockState());
                }
            }
        }
        for (int i = -b + 7; i <= b - 7; i += 7) {
            if (Math.abs(i) <= 2) {
                continue; // keep cardinal entrances open
            }
            placeBorderPost(level, cx + i, cy, cz - b);
            placeBorderPost(level, cx + i, cy, cz + b);
            placeBorderPost(level, cx - b, cy, cz + i);
            placeBorderPost(level, cx + b, cy, cz + i);
        }

        // 3. Outer Clash of Clans pine forest, boulders, bushes, fallen trunks & wildflowers
        BlockState spruceLeaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        BlockState azaleaLeaves = Blocks.AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        BlockState flowerLeaves = Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        BlockState oakLeaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);

        // Place pine trees on a slightly jittered grid inside the outer ring
        for (int gx = -BORDER_HALF + 2; gx <= BORDER_HALF - 2; gx += 4) {
            for (int gz = -BORDER_HALF + 2; gz <= BORDER_HALF - 2; gz += 4) {
                int dx = gx + rng.nextInt(3) - 1;
                int dz = gz + rng.nextInt(3) - 1;
                int cheb = Math.max(Math.abs(dx), Math.abs(dz));
                if (cheb < BUILD_HALF + 3 || cheb > BORDER_HALF - 1) {
                    continue;
                }
                // Keep small scenic gaps on the 4 cardinal approaches
                if ((Math.abs(dx) <= 2 || Math.abs(dz) <= 2) && cheb <= BUILD_HALF + 4) {
                    continue;
                }
                if (rng.nextInt(100) < 62) {
                    placePineTree(level, cx + dx, cy + 1, cz + dz, 4 + rng.nextInt(3), spruceLeaves);
                }
            }
        }

        // Scatter rocks, bushes, logs & wildflowers across the outer clearing
        Block[] flowers = {Blocks.DANDELION, Blocks.POPPY, Blocks.OXEYE_DAISY, Blocks.AZURE_BLUET};
        for (int dx = -BORDER_HALF + 1; dx <= BORDER_HALF - 1; dx++) {
            for (int dz = -BORDER_HALF + 1; dz <= BORDER_HALF - 1; dz++) {
                int cheb = Math.max(Math.abs(dx), Math.abs(dz));
                if (cheb < BUILD_HALF + 2 || cheb > BORDER_HALF) {
                    continue;
                }
                int x = cx + dx;
                int z = cz + dz;
                if (!level.hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                BlockPos pos = new BlockPos(x, cy + 1, z);
                if (!level.getBlockState(pos).isAir()) {
                    continue;
                }
                int roll = rng.nextInt(100);
                if (roll < 3 && cheb >= BUILD_HALF + 3) {
                    // Classic CoC boulder
                    Block rock = switch (rng.nextInt(3)) {
                        case 0 -> Blocks.COBBLESTONE;
                        case 1 -> Blocks.MOSSY_COBBLESTONE;
                        default -> Blocks.ANDESITE;
                    };
                    setSafe(level, pos, rock.defaultBlockState());
                    if (rng.nextBoolean() && level.getBlockState(pos.above()).isAir()) {
                        setSafe(level, pos.above(), Blocks.COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
                    }
                } else if (roll < 9) {
                    // Lush bush
                    BlockState leaf = rng.nextInt(3) == 0 ? flowerLeaves : (rng.nextBoolean() ? azaleaLeaves : oakLeaves);
                    setSafe(level, pos, leaf);
                } else if (roll == 9 && cheb >= BUILD_HALF + 3) {
                    // Fallen mossy log
                    Direction.Axis axis = rng.nextBoolean() ? Direction.Axis.X : Direction.Axis.Z;
                    BlockState log = Blocks.SPRUCE_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, axis);
                    setSafe(level, pos, log);
                    BlockPos next = axis == Direction.Axis.X ? pos.east() : pos.south();
                    if (level.getBlockState(next).isAir() && Math.max(Math.abs(next.getX() - cx), Math.abs(next.getZ() - cz)) >= BUILD_HALF + 2) {
                        setSafe(level, next, log);
                    }
                } else if (roll < 18) {
                    // Wildflower
                    setSafe(level, pos, flowers[rng.nextInt(flowers.length)].defaultBlockState());
                } else if (roll < 20) {
                    // Forest mushroom
                    setSafe(level, pos, (rng.nextBoolean() ? Blocks.RED_MUSHROOM : Blocks.BROWN_MUSHROOM).defaultBlockState());
                } else if (roll < 28) {
                    // Short grass tuft
                    setSafe(level, pos, Blocks.SHORT_GRASS.defaultBlockState());
                }
            }
        }

        // 4. Gently reposition any players standing inside the Town Hall footprint or below the new ground level
        for (ServerPlayer player : level.players()) {
            double pdx = player.getX() - (cx + 0.5);
            double pdz = player.getZ() - (cz + 0.5);
            if (Math.abs(pdx) <= BORDER_HALF + 1 && Math.abs(pdz) <= BORDER_HALF + 1) {
                if (protectedData == null && Math.abs(pdx) <= 4.0 && Math.abs(pdz) <= 4.0) {
                    player.teleportTo(cx + 0.5, cy + 1.0, cz + 5.5);
                } else if (player.getY() < cy + 0.9) {
                    player.teleportTo(player.getX(), cy + 1.0, player.getZ());
                }
            }
        }
    }

    private static boolean isColumnProtected(VillageSavedData data, int x, int baseY, int z) {
        for (int dy = -2; dy <= 10; dy++) {
            if (data.isProtected(new BlockPos(x, baseY + dy, z))) {
                return true;
            }
        }
        return false;
    }

    private static void placeBorderPost(ServerLevel level, int x, int cy, int z) {
        if (!level.hasChunk(x >> 4, z >> 4)) {
            return;
        }
        setSafe(level, new BlockPos(x, cy, z), Blocks.COBBLESTONE.defaultBlockState());
        setSafe(level, new BlockPos(x, cy + 1, z), Blocks.MOSSY_COBBLESTONE_WALL.defaultBlockState());
    }

    private static void placePineTree(ServerLevel level, int x, int baseY, int z, int height, BlockState leaves) {
        if (!level.hasChunk(x >> 4, z >> 4)) {
            return;
        }
        BlockPos base = new BlockPos(x, baseY, z);
        if (!level.getBlockState(base).isAir()) {
            return;
        }
        setSafe(level, base.below(), Blocks.PODZOL.defaultBlockState());
        for (int y = 0; y < height; y++) {
            setSafe(level, base.above(y), Blocks.SPRUCE_LOG.defaultBlockState());
        }
        // Tapered spruce canopy
        int top = baseY + height;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                setIfAir(level, new BlockPos(x + dx, top - 2, z + dz), leaves);
                if (Math.abs(dx) + Math.abs(dz) <= 1) {
                    setIfAir(level, new BlockPos(x + dx, top - 1, z + dz), leaves);
                }
            }
        }
        if (height >= 5) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                    if (dx == 0 && dz == 0) continue;
                    setIfAir(level, new BlockPos(x + dx, top - 3, z + dz), leaves);
                }
            }
        }
        setIfAir(level, new BlockPos(x, top, z), leaves);
        setIfAir(level, new BlockPos(x, top + 1, z), leaves);
    }

    private static void setIfAir(ServerLevel level, BlockPos pos, BlockState state) {
        if (pos.getY() < level.getMaxBuildHeight() && level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)
                && level.getBlockState(pos).isAir()) {
            level.setBlock(pos, state, FLAGS);
        }
    }

    private static void setSafe(ServerLevel level, BlockPos pos, BlockState state) {
        if (pos.getY() >= level.getMinBuildHeight() && pos.getY() < level.getMaxBuildHeight()
                && level.hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) {
            level.setBlock(pos, state, FLAGS);
        }
    }
}
