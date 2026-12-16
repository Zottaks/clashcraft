package com.zottaks.clashcraft.building;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Procedural Clash of Clans-style block blueprints for all 5 buildings across levels 1-3,
 * plus construction scaffolding. Can be overridden per building/level by placing a Structure Block
 * file at {@code data/clashcraft/structure/<type>_lv<level>.nbt}.
 */
public final class BuildingBlueprints {

    private BuildingBlueprints() {
    }

    public static final class Canvas {
        private final int sizeX;
        private final int sizeZ;
        private final int maxY;
        private final Map<Long, BlockState> blocks = new LinkedHashMap<>();

        public Canvas(int sizeX, int maxY, int sizeZ) {
            this.sizeX = sizeX;
            this.maxY = maxY;
            this.sizeZ = sizeZ;
        }

        public static long pack(int x, int y, int z) {
            return ((long) (x & 0xFF)) | ((long) (y & 0xFF) << 8) | ((long) (z & 0xFF) << 16);
        }

        public static int unpackX(long key) {
            return (int) (key & 0xFF);
        }

        public static int unpackY(long key) {
            return (int) ((key >> 8) & 0xFF);
        }

        public static int unpackZ(long key) {
            return (int) ((key >> 16) & 0xFF);
        }

        public Map<Long, BlockState> getBlocks() {
            return blocks;
        }

        public void set(int x, int y, int z, Block block) {
            set(x, y, z, block.defaultBlockState());
        }

        public void set(int x, int y, int z, BlockState state) {
            if (x < 0 || x >= sizeX || y < 0 || y >= maxY || z < 0 || z >= sizeZ) {
                return;
            }
            if (state.isAir()) {
                blocks.remove(pack(x, y, z));
            } else {
                blocks.put(pack(x, y, z), state);
            }
        }

        public void clear(int x, int y, int z) {
            blocks.remove(pack(x, y, z));
        }

        public void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
            fill(x0, y0, z0, x1, y1, z1, block.defaultBlockState());
        }

        public void fill(int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    for (int z = z0; z <= z1; z++) {
                        set(x, y, z, state);
                    }
                }
            }
        }

        public void clearBox(int x0, int y0, int z0, int x1, int y1, int z1) {
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    for (int z = z0; z <= z1; z++) {
                        clear(x, y, z);
                    }
                }
            }
        }

        public void walls(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
            for (int y = y0; y <= y1; y++) {
                for (int x = x0; x <= x1; x++) {
                    for (int z = z0; z <= z1; z++) {
                        if (x == x0 || x == x1 || z == z0 || z == z1) {
                            set(x, y, z, block);
                        }
                    }
                }
            }
        }

        public void corners(int x0, int y0, int z0, int x1, int y1, int z1, Block block) {
            for (int y = y0; y <= y1; y++) {
                set(x0, y, z0, block);
                set(x1, y, z0, block);
                set(x0, y, z1, block);
                set(x1, y, z1, block);
            }
        }

        public void stairs(int x, int y, int z, Block block, Direction facing) {
            stairs(x, y, z, block, facing, Half.BOTTOM);
        }

        public void stairs(int x, int y, int z, Block block, Direction facing, Half half) {
            set(x, y, z, block.defaultBlockState()
                    .setValue(StairBlock.FACING, facing)
                    .setValue(StairBlock.HALF, half));
        }

        public void slab(int x, int y, int z, Block block, SlabType type) {
            set(x, y, z, block.defaultBlockState().setValue(SlabBlock.TYPE, type));
        }

        public void door(int x, int y, int z, Block block, Direction facing) {
            BlockState base = block.defaultBlockState().setValue(DoorBlock.FACING, facing);
            set(x, y, z, base.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
            set(x, y + 1, z, base.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }

        public void lantern(int x, int y, int z, boolean hanging) {
            set(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, hanging));
        }

        /**
         * Builds a symmetric pyramid/hip roof layer from x0..x1, z0..z1 at height y.
         */
        public void roofRing(int x0, int z0, int x1, int z1, int y, Block stairBlock, Block cornerBlock) {
            for (int x = x0; x <= x1; x++) {
                stairs(x, y, z0, stairBlock, Direction.SOUTH);
                stairs(x, y, z1, stairBlock, Direction.NORTH);
            }
            for (int z = z0; z <= z1; z++) {
                stairs(x0, y, z, stairBlock, Direction.EAST);
                stairs(x1, y, z, stairBlock, Direction.WEST);
            }
            set(x0, y, z0, cornerBlock);
            set(x1, y, z0, cornerBlock);
            set(x0, y, z1, cornerBlock);
            set(x1, y, z1, cornerBlock);
        }
    }

    public static Canvas build(BuildingType type, int level) {
        int clamped = Math.max(1, Math.min(level, BuildingType.MAX_LEVEL));
        return switch (type) {
            case TOWN_HALL -> buildTownHall(clamped);
            case GOLD_MINE -> buildGoldMine(clamped);
            case ELIXIR_COLLECTOR -> buildElixirCollector(clamped);
            case GOLD_STORAGE -> buildGoldStorage(clamped);
            case ELIXIR_STORAGE -> buildElixirStorage(clamped);
            case BUILDER_HUT -> buildBuilderHut();
            case WALL -> buildWall(clamped);
            case CANNON -> buildCannon(clamped);
            case ARCHER_TOWER -> buildArcherTower(clamped);
            case WIZARD_TOWER -> buildWizardTower(clamped);
        };
    }

    public static Canvas buildScaffolding(BuildingType type, int currentLevel, int targetLevel) {
        int sx = type.getSizeX();
        int sz = type.getSizeZ();
        int height = type.getStats(targetLevel).height();
        Canvas c = new Canvas(sx, height + 2, sz);

        if (currentLevel > 0) {
            Canvas existing = build(type, currentLevel);
            c.getBlocks().putAll(existing.getBlocks());
        } else {
            // Fresh construction pad
            c.fill(0, 0, 0, sx - 1, 0, sz - 1, Blocks.COARSE_DIRT);
            c.walls(0, 0, 0, sx - 1, 0, sz - 1, Blocks.COBBLESTONE);
            if (sx >= 3 && sz >= 3) {
                c.fill(1, 0, 1, sx - 2, 0, sz - 2, Blocks.OAK_PLANKS);
                c.set(1, 1, 1, Blocks.CRAFTING_TABLE);
                c.set(sx - 2, 1, sz - 2, Blocks.BARREL);
                c.set(sx / 2, 1, sz / 2, Blocks.OAK_LOG);
            }
        }

        int scaffoldTop = Math.min(height, Math.max(3, height - 1));
        for (int y = 1; y <= scaffoldTop; y++) {
            c.set(0, y, 0, Blocks.SCAFFOLDING);
            c.set(sx - 1, y, 0, Blocks.SCAFFOLDING);
            c.set(0, y, sz - 1, Blocks.SCAFFOLDING);
            c.set(sx - 1, y, sz - 1, Blocks.SCAFFOLDING);
        }
        // Horizontal wooden safety rails at base
        for (int x = 1; x < sx - 1; x++) {
            if (x % 2 == 1) {
                c.set(x, 1, 0, Blocks.OAK_FENCE);
                c.set(x, 1, sz - 1, Blocks.OAK_FENCE);
            }
        }
        for (int z = 1; z < sz - 1; z++) {
            if (z % 2 == 1) {
                c.set(0, 1, z, Blocks.OAK_FENCE);
                c.set(sx - 1, 1, z, Blocks.OAK_FENCE);
            }
        }
        // Top cross plank beam & work lanterns
        c.fill(0, scaffoldTop, 0, sx - 1, scaffoldTop, 0, Blocks.SCAFFOLDING);
        c.fill(0, scaffoldTop, sz - 1, sx - 1, scaffoldTop, sz - 1, Blocks.SCAFFOLDING);
        c.lantern(0, scaffoldTop + 1, 0, false);
        c.lantern(sx - 1, scaffoldTop + 1, sz - 1, false);
        return c;
    }

    // =========================================================================
    // 1. TOWN HALL (7x7) - iconic red-roofed Clash of Clans hall
    // =========================================================================
    private static Canvas buildTownHall(int level) {
        Canvas c = new Canvas(7, 11, 7);
        if (level == 1) {
            // Base platform
            c.fill(0, 0, 0, 6, 0, 6, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 5, 0, 5, Blocks.OAK_PLANKS);
            c.set(3, 0, 6, Blocks.SMOOTH_STONE);
            // Main hall walls (5x5 centered)
            c.walls(1, 1, 1, 5, 3, 5, Blocks.OAK_PLANKS);
            c.walls(1, 1, 1, 5, 1, 5, Blocks.COBBLESTONE);
            c.corners(1, 1, 1, 5, 3, 5, Blocks.OAK_LOG);
            // Windows
            c.set(1, 2, 3, Blocks.GLASS_PANE);
            c.set(5, 2, 3, Blocks.GLASS_PANE);
            c.set(3, 2, 1, Blocks.GLASS_PANE);
            // Entrance facing south (+Z)
            c.clearBox(3, 1, 5, 3, 2, 5);
            c.door(3, 1, 5, Blocks.OAK_DOOR, Direction.NORTH);
            c.set(3, 3, 5, Blocks.GOLD_BLOCK);
            c.set(2, 1, 6, Blocks.OAK_FENCE);
            c.set(4, 1, 6, Blocks.OAK_FENCE);
            c.lantern(2, 2, 6, false);
            c.lantern(4, 2, 6, false);
            // Corner fence posts
            c.set(0, 1, 0, Blocks.OAK_FENCE);
            c.set(6, 1, 0, Blocks.OAK_FENCE);
            c.set(0, 1, 6, Blocks.OAK_FENCE);
            c.set(6, 1, 6, Blocks.OAK_FENCE);
            // Warm red pitched roof
            c.roofRing(0, 0, 6, 6, 4, Blocks.OAK_STAIRS, Blocks.OAK_PLANKS);
            c.fill(1, 4, 1, 5, 4, 5, Blocks.RED_TERRACOTTA);
            c.fill(2, 5, 2, 4, 5, 4, Blocks.RED_TERRACOTTA);
            c.roofRing(1, 1, 5, 5, 5, Blocks.CRIMSON_STAIRS, Blocks.RED_TERRACOTTA);
            c.fill(2, 5, 2, 4, 5, 4, Blocks.RED_WOOL);
            c.set(3, 6, 3, Blocks.YELLOW_TERRACOTTA);
            c.slab(3, 6, 2, Blocks.CRIMSON_SLAB, SlabType.BOTTOM);
            c.slab(3, 6, 4, Blocks.CRIMSON_SLAB, SlabType.BOTTOM);
            c.slab(2, 6, 3, Blocks.CRIMSON_SLAB, SlabType.BOTTOM);
            c.slab(4, 6, 3, Blocks.CRIMSON_SLAB, SlabType.BOTTOM);
        } else if (level == 2) {
            // Stone brick terraced base
            c.fill(0, 0, 0, 6, 0, 6, Blocks.STONE_BRICKS);
            c.fill(1, 0, 1, 5, 0, 5, Blocks.SPRUCE_PLANKS);
            c.set(3, 0, 6, Blocks.RED_WOOL);
            // Walls
            c.walls(1, 1, 1, 5, 3, 5, Blocks.SMOOTH_STONE);
            c.walls(1, 1, 1, 5, 1, 5, Blocks.STONE_BRICKS);
            c.corners(1, 1, 1, 5, 4, 5, Blocks.SPRUCE_LOG);
            c.corners(0, 1, 0, 6, 2, 6, Blocks.STONE_BRICK_WALL);
            c.lantern(0, 3, 0, false);
            c.lantern(6, 3, 0, false);
            // Windows
            c.set(1, 2, 3, Blocks.IRON_BARS);
            c.set(5, 2, 3, Blocks.IRON_BARS);
            c.set(3, 2, 1, Blocks.IRON_BARS);
            c.set(2, 2, 5, Blocks.GLASS_PANE);
            c.set(4, 2, 5, Blocks.GLASS_PANE);
            // Entrance porch
            c.clearBox(3, 1, 5, 3, 2, 5);
            c.door(3, 1, 5, Blocks.SPRUCE_DOOR, Direction.NORTH);
            c.set(2, 1, 6, Blocks.SPRUCE_LOG);
            c.set(4, 1, 6, Blocks.SPRUCE_LOG);
            c.set(2, 2, 6, Blocks.SPRUCE_FENCE);
            c.set(4, 2, 6, Blocks.SPRUCE_FENCE);
            c.slab(2, 3, 6, Blocks.SPRUCE_SLAB, SlabType.TOP);
            c.slab(4, 3, 6, Blocks.SPRUCE_SLAB, SlabType.TOP);
            c.set(3, 3, 6, Blocks.GOLD_BLOCK);
            c.lantern(2, 3, 6, false);
            c.lantern(4, 3, 6, false);
            c.set(3, 1, 6, Blocks.RED_CARPET);
            // Roof
            c.roofRing(0, 0, 6, 6, 4, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS);
            c.fill(1, 4, 1, 5, 4, 5, Blocks.RED_NETHER_BRICKS);
            c.roofRing(1, 1, 5, 5, 5, Blocks.RED_NETHER_BRICK_STAIRS, Blocks.RED_CONCRETE);
            c.fill(2, 5, 2, 4, 5, 4, Blocks.RED_CONCRETE);
            c.roofRing(2, 2, 4, 4, 6, Blocks.CRIMSON_STAIRS, Blocks.RED_CONCRETE);
            c.set(3, 6, 3, Blocks.CHISELED_STONE_BRICKS);
            c.set(3, 7, 3, Blocks.GOLD_BLOCK);
            // Small golden trim on roof center
            c.slab(3, 7, 2, Blocks.RED_NETHER_BRICK_SLAB, SlabType.BOTTOM);
            c.slab(3, 7, 4, Blocks.RED_NETHER_BRICK_SLAB, SlabType.BOTTOM);
        } else {
            // Level 3: Fortified golden-crested Town Hall keep
            c.fill(0, 0, 0, 6, 0, 6, Blocks.POLISHED_DEEPSLATE);
            c.fill(1, 0, 1, 5, 0, 5, Blocks.STONE_BRICKS);
            c.fill(2, 0, 2, 4, 0, 4, Blocks.DARK_OAK_PLANKS);
            c.set(3, 0, 6, Blocks.CHISELED_DEEPSLATE);
            c.set(3, 1, 6, Blocks.RED_CARPET);
            // 4 reinforced corner turrets
            c.corners(0, 1, 0, 6, 4, 6, Blocks.DEEPSLATE_BRICKS);
            c.corners(0, 2, 0, 6, 2, 6, Blocks.POLISHED_DEEPSLATE);
            c.corners(0, 5, 0, 6, 5, 6, Blocks.GOLD_BLOCK);
            c.slab(0, 6, 0, Blocks.DEEPSLATE_BRICK_SLAB, SlabType.BOTTOM);
            c.slab(6, 6, 0, Blocks.DEEPSLATE_BRICK_SLAB, SlabType.BOTTOM);
            c.slab(0, 6, 6, Blocks.DEEPSLATE_BRICK_SLAB, SlabType.BOTTOM);
            c.slab(6, 6, 6, Blocks.DEEPSLATE_BRICK_SLAB, SlabType.BOTTOM);
            // Main fortified hall
            c.walls(1, 1, 1, 5, 4, 5, Blocks.STONE_BRICKS);
            c.walls(1, 1, 1, 5, 1, 5, Blocks.DEEPSLATE_BRICKS);
            c.corners(1, 1, 1, 5, 4, 5, Blocks.DARK_OAK_LOG);
            // Glowing recessed windows
            for (int y = 2; y <= 3; y++) {
                c.set(1, y, 3, Blocks.IRON_BARS);
                c.set(5, y, 3, Blocks.IRON_BARS);
                c.set(3, y, 1, Blocks.IRON_BARS);
            }
            c.set(2, 2, 3, Blocks.SHROOMLIGHT);
            c.set(4, 2, 3, Blocks.SHROOMLIGHT);
            c.set(3, 2, 2, Blocks.SHROOMLIGHT);
            // Grand entrance arch
            c.clearBox(3, 1, 5, 3, 3, 5);
            c.door(3, 1, 5, Blocks.DARK_OAK_DOOR, Direction.NORTH);
            c.set(2, 1, 6, Blocks.DEEPSLATE_BRICKS);
            c.set(4, 1, 6, Blocks.DEEPSLATE_BRICKS);
            c.set(2, 2, 6, Blocks.DEEPSLATE_BRICK_WALL);
            c.set(4, 2, 6, Blocks.DEEPSLATE_BRICK_WALL);
            c.lantern(2, 3, 6, false);
            c.lantern(4, 3, 6, false);
            c.set(3, 3, 5, Blocks.GOLD_BLOCK);
            c.set(3, 4, 5, Blocks.GOLD_BLOCK);
            c.set(2, 4, 5, Blocks.RED_CONCRETE);
            c.set(4, 4, 5, Blocks.RED_CONCRETE);
            // Lower crimson-red roof
            c.roofRing(1, 1, 5, 5, 5, Blocks.RED_NETHER_BRICK_STAIRS, Blocks.DARK_OAK_PLANKS);
            c.fill(2, 5, 2, 4, 5, 4, Blocks.RED_CONCRETE);
            // Upper royal spire
            c.walls(2, 6, 2, 4, 7, 4, Blocks.STONE_BRICKS);
            c.corners(2, 6, 2, 4, 7, 4, Blocks.DEEPSLATE_BRICKS);
            c.set(3, 6, 4, Blocks.GOLD_BLOCK);
            c.set(3, 7, 4, Blocks.IRON_BARS);
            c.set(3, 7, 2, Blocks.IRON_BARS);
            c.set(2, 7, 3, Blocks.IRON_BARS);
            c.set(4, 7, 3, Blocks.IRON_BARS);
            c.set(3, 7, 3, Blocks.SEA_LANTERN);
            c.roofRing(2, 2, 4, 4, 8, Blocks.CRIMSON_STAIRS, Blocks.GOLD_BLOCK);
            c.set(3, 8, 3, Blocks.RED_CONCRETE);
            c.set(3, 9, 3, Blocks.GOLD_BLOCK);
        }
        return c;
    }

    // =========================================================================
    // 2. GOLD MINE (5x5) - mine shaft with timber frame & glittering gold
    // =========================================================================
    private static Canvas buildGoldMine(int level) {
        Canvas c = new Canvas(5, 8, 5);
        if (level == 1) {
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COARSE_DIRT);
            c.walls(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 2, Blocks.GRAVEL);
            // Shaft mound at back
            c.fill(0, 1, 0, 4, 2, 1, Blocks.COBBLESTONE);
            c.set(1, 3, 0, Blocks.COBBLESTONE);
            c.set(2, 3, 0, Blocks.GOLD_ORE);
            c.set(3, 3, 0, Blocks.COBBLESTONE);
            // Tunnel opening with gold ore inside
            c.clearBox(2, 1, 1, 2, 2, 1);
            c.set(2, 1, 0, Blocks.RAW_GOLD_BLOCK);
            c.set(1, 1, 1, Blocks.OAK_LOG);
            c.set(3, 1, 1, Blocks.OAK_LOG);
            c.set(1, 2, 1, Blocks.OAK_LOG);
            c.set(3, 2, 1, Blocks.OAK_LOG);
            c.fill(1, 3, 1, 3, 3, 1, Blocks.OAK_PLANKS);
            // Timber canopy over front shaft
            c.set(1, 1, 3, Blocks.OAK_FENCE);
            c.set(3, 1, 3, Blocks.OAK_FENCE);
            c.set(1, 2, 3, Blocks.OAK_FENCE);
            c.set(3, 2, 3, Blocks.OAK_FENCE);
            c.fill(1, 3, 2, 3, 3, 3, Blocks.SPRUCE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            c.set(2, 3, 2, Blocks.CHAIN);
            // Rails & ore pile
            c.set(2, 1, 2, Blocks.RAIL);
            c.set(2, 1, 3, Blocks.RAIL);
            c.set(0, 1, 3, Blocks.BARREL);
            c.set(4, 1, 2, Blocks.GOLD_ORE);
            c.set(4, 1, 3, Blocks.RAW_GOLD_BLOCK);
            c.lantern(0, 2, 3, false);
            c.set(2, 4, 1, Blocks.RAW_GOLD_BLOCK);
        } else if (level == 2) {
            c.fill(0, 0, 0, 4, 0, 4, Blocks.STONE_BRICKS);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.COARSE_DIRT);
            c.walls(0, 1, 0, 4, 1, 4, Blocks.STONE_BRICK_WALL);
            c.clear(2, 1, 4);
            // Mine hoist tower
            c.corners(1, 1, 1, 3, 4, 3, Blocks.SPRUCE_LOG);
            c.fill(1, 4, 1, 3, 4, 3, Blocks.SPRUCE_PLANKS);
            c.clear(2, 4, 2);
            c.set(2, 5, 2, Blocks.IRON_BLOCK);
            c.set(2, 4, 2, Blocks.CHAIN);
            c.set(2, 3, 2, Blocks.CHAIN);
            c.set(2, 2, 2, Blocks.CHAIN);
            c.set(2, 1, 2, Blocks.RAW_GOLD_BLOCK);
            // Back rock & ore seams
            c.fill(0, 1, 0, 4, 2, 0, Blocks.STONE);
            c.set(1, 2, 0, Blocks.GOLD_ORE);
            c.set(2, 2, 0, Blocks.GOLD_BLOCK);
            c.set(3, 2, 0, Blocks.GOLD_ORE);
            // Gold cart & crates
            c.set(2, 1, 3, Blocks.RAIL);
            c.set(2, 1, 4, Blocks.RAIL);
            c.set(0, 1, 2, Blocks.GOLD_ORE);
            c.set(4, 1, 2, Blocks.RAW_GOLD_BLOCK);
            c.set(4, 1, 3, Blocks.GOLD_BLOCK);
            c.set(0, 1, 3, Blocks.BARREL);
            c.lantern(1, 5, 3, false);
            c.lantern(3, 5, 3, false);
            c.slab(1, 5, 1, Blocks.SPRUCE_SLAB, SlabType.BOTTOM);
            c.slab(3, 5, 1, Blocks.SPRUCE_SLAB, SlabType.BOTTOM);
        } else {
            // Level 3: Deep industrial gold mine with smelter & gleaming gantry
            c.fill(0, 0, 0, 4, 0, 4, Blocks.POLISHED_DEEPSLATE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.DEEPSLATE_BRICKS);
            c.set(2, 0, 2, Blocks.POLISHED_BLACKSTONE_BRICKS);
            // Reinforced hoist frame
            c.corners(0, 1, 0, 4, 4, 4, Blocks.DARK_OAK_LOG);
            c.corners(0, 1, 0, 4, 1, 4, Blocks.DEEPSLATE_BRICKS);
            c.fill(0, 4, 0, 4, 4, 0, Blocks.DARK_OAK_PLANKS);
            c.fill(0, 4, 4, 4, 4, 4, Blocks.DARK_OAK_PLANKS);
            c.fill(0, 4, 1, 0, 4, 3, Blocks.DARK_OAK_PLANKS);
            c.fill(4, 4, 1, 4, 4, 3, Blocks.DARK_OAK_PLANKS);
            // Roof & pulley crown
            c.roofRing(0, 0, 4, 4, 5, Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.GOLD_BLOCK);
            c.fill(1, 5, 1, 3, 5, 3, Blocks.POLISHED_DEEPSLATE);
            c.set(2, 6, 2, Blocks.GOLD_BLOCK);
            c.set(2, 5, 2, Blocks.IRON_BLOCK);
            c.set(2, 4, 2, Blocks.CHAIN);
            c.set(2, 3, 2, Blocks.CHAIN);
            c.set(2, 2, 2, Blocks.GOLD_BLOCK);
            // Glowing smelter & gold piles
            c.set(2, 1, 2, Blocks.RAW_GOLD_BLOCK);
            c.set(1, 1, 1, Blocks.DEEPSLATE_GOLD_ORE);
            c.set(3, 1, 1, Blocks.GOLD_BLOCK);
            c.set(2, 1, 1, Blocks.GOLD_BLOCK);
            c.set(2, 2, 1, Blocks.RAW_GOLD_BLOCK);
            c.set(0, 1, 2, Blocks.BLAST_FURNACE);
            c.set(4, 1, 2, Blocks.RAW_GOLD_BLOCK);
            c.set(1, 1, 3, Blocks.GOLD_BLOCK);
            c.set(3, 1, 3, Blocks.DEEPSLATE_GOLD_ORE);
            c.set(2, 1, 3, Blocks.RAIL);
            c.set(2, 1, 4, Blocks.RAIL);
            c.lantern(0, 3, 3, true);
            c.lantern(4, 3, 3, true);
            c.lantern(2, 3, 4, true);
        }
        return c;
    }

    // =========================================================================
    // 3. ELIXIR COLLECTOR (5x5) - magenta/purple glass pump tower
    // =========================================================================
    private static Canvas buildElixirCollector(int level) {
        Canvas c = new Canvas(5, 9, 5);
        if (level == 1) {
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.SMOOTH_STONE);
            // Corner wooden/iron struts
            c.corners(0, 1, 0, 4, 2, 4, Blocks.OAK_FENCE);
            c.set(2, 1, 0, Blocks.WAXED_COPPER_BLOCK);
            c.set(2, 1, 4, Blocks.WAXED_COPPER_BLOCK);
            // Glass cylinder (3x3 with chamfered corners = plus + core)
            for (int y = 1; y <= 3; y++) {
                c.walls(1, y, 1, 3, y, 3, Blocks.MAGENTA_STAINED_GLASS);
                c.set(2, y, 2, y == 2 ? Blocks.AMETHYST_BLOCK : Blocks.MAGENTA_CONCRETE);
            }
            c.corners(1, 1, 1, 3, 3, 3, Blocks.IRON_BARS);
            // Copper cap & pump rod
            c.fill(1, 4, 1, 3, 4, 3, Blocks.WAXED_CUT_COPPER);
            c.set(2, 4, 2, Blocks.IRON_BLOCK);
            c.set(2, 5, 2, Blocks.LIGHTNING_ROD);
            c.lantern(0, 3, 4, false);
        } else if (level == 2) {
            c.fill(0, 0, 0, 4, 0, 4, Blocks.STONE_BRICKS);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.POLISHED_ANDESITE);
            c.corners(0, 1, 0, 4, 3, 4, Blocks.STONE_BRICK_WALL);
            c.set(2, 1, 0, Blocks.WAXED_COPPER_BLOCK);
            c.set(2, 2, 0, Blocks.WAXED_CUT_COPPER);
            c.set(2, 1, 4, Blocks.WAXED_COPPER_BLOCK);
            c.set(2, 2, 4, Blocks.WAXED_CUT_COPPER);
            // Tall glowing glass vat
            for (int y = 1; y <= 4; y++) {
                c.walls(1, y, 1, 3, y, 3, y % 2 == 0 ? Blocks.PURPLE_STAINED_GLASS : Blocks.MAGENTA_STAINED_GLASS);
                c.set(2, y, 2, y == 2 ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.AMETHYST_BLOCK);
            }
            c.corners(1, 1, 1, 3, 4, 3, Blocks.IRON_BARS);
            // Piston ring & dome
            c.fill(1, 5, 1, 3, 5, 3, Blocks.WAXED_COPPER_BLOCK);
            c.set(2, 5, 2, Blocks.CRYING_OBSIDIAN);
            c.set(2, 6, 2, Blocks.IRON_BLOCK);
            c.lantern(0, 4, 0, false);
            c.lantern(4, 4, 4, false);
        } else {
            // Level 3: Grand glowing elixir pump with deepslate/gold frame
            c.fill(0, 0, 0, 4, 0, 4, Blocks.POLISHED_DEEPSLATE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.DEEPSLATE_BRICKS);
            c.corners(0, 1, 0, 4, 5, 4, Blocks.DEEPSLATE_BRICK_WALL);
            c.corners(0, 1, 0, 4, 1, 4, Blocks.DEEPSLATE_BRICKS);
            c.corners(0, 5, 0, 4, 5, 4, Blocks.GOLD_BLOCK);
            // Side pipes
            for (int y = 1; y <= 3; y++) {
                c.set(2, y, 0, Blocks.WAXED_COPPER_BLOCK);
                c.set(2, y, 4, Blocks.WAXED_COPPER_BLOCK);
                c.set(0, y, 2, Blocks.WAXED_COPPER_BLOCK);
                c.set(4, y, 2, Blocks.WAXED_COPPER_BLOCK);
            }
            // Towering crystal glass vat
            for (int y = 1; y <= 5; y++) {
                c.walls(1, y, 1, 3, y, 3, y == 3 ? Blocks.PINK_STAINED_GLASS : Blocks.MAGENTA_STAINED_GLASS);
                c.set(2, y, 2, (y == 2 || y == 4) ? Blocks.PEARLESCENT_FROGLIGHT : Blocks.AMETHYST_BLOCK);
            }
            c.corners(1, 1, 1, 3, 5, 3, Blocks.PURPLE_STAINED_GLASS);
            c.fill(1, 6, 1, 3, 6, 3, Blocks.POLISHED_DEEPSLATE);
            c.set(2, 6, 2, Blocks.GOLD_BLOCK);
            c.set(2, 7, 2, Blocks.LIGHTNING_ROD);
            c.slab(1, 6, 1, Blocks.WAXED_CUT_COPPER_SLAB, SlabType.BOTTOM);
            c.slab(3, 6, 1, Blocks.WAXED_CUT_COPPER_SLAB, SlabType.BOTTOM);
            c.slab(1, 6, 3, Blocks.WAXED_CUT_COPPER_SLAB, SlabType.BOTTOM);
            c.slab(3, 6, 3, Blocks.WAXED_CUT_COPPER_SLAB, SlabType.BOTTOM);
            c.lantern(0, 6, 0, false);
            c.lantern(4, 6, 4, false);
        }
        return c;
    }

    // =========================================================================
    // 4. GOLD STORAGE (5x5) - open banded basin overflowing with gold
    // =========================================================================
    private static Canvas buildGoldStorage(int level) {
        Canvas c = new Canvas(5, 8, 5);
        if (level == 1) {
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.OAK_PLANKS);
            // Wooden tub
            c.walls(0, 1, 0, 4, 2, 4, Blocks.OAK_PLANKS);
            c.corners(0, 1, 0, 4, 3, 4, Blocks.OAK_LOG);
            c.set(2, 2, 0, Blocks.IRON_BARS);
            c.set(2, 2, 4, Blocks.IRON_BARS);
            c.set(0, 2, 2, Blocks.IRON_BARS);
            c.set(4, 2, 2, Blocks.IRON_BARS);
            // Gold mound inside
            c.fill(1, 1, 1, 3, 2, 3, Blocks.RAW_GOLD_BLOCK);
            c.set(2, 2, 2, Blocks.GOLD_BLOCK);
            c.set(2, 3, 2, Blocks.GOLD_BLOCK);
            c.set(1, 3, 2, Blocks.RAW_GOLD_BLOCK);
            c.set(2, 3, 1, Blocks.RAW_GOLD_BLOCK);
            c.lantern(0, 4, 0, false);
            c.lantern(4, 4, 4, false);
        } else if (level == 2) {
            c.fill(0, 0, 0, 4, 0, 4, Blocks.STONE_BRICKS);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.SPRUCE_PLANKS);
            // Reinforced iron-banded vat
            c.walls(0, 1, 0, 4, 3, 4, Blocks.SPRUCE_PLANKS);
            c.walls(0, 2, 0, 4, 2, 4, Blocks.IRON_BARS);
            c.corners(0, 1, 0, 4, 4, 4, Blocks.STONE_BRICKS);
            c.corners(0, 3, 0, 4, 3, 4, Blocks.IRON_BLOCK);
            // Overflowing gold
            c.fill(1, 1, 1, 3, 3, 3, Blocks.RAW_GOLD_BLOCK);
            c.fill(1, 3, 1, 3, 3, 3, Blocks.GOLD_BLOCK);
            c.set(2, 4, 2, Blocks.GOLD_BLOCK);
            c.set(1, 4, 2, Blocks.RAW_GOLD_BLOCK);
            c.set(3, 4, 2, Blocks.GOLD_BLOCK);
            c.set(2, 4, 1, Blocks.GOLD_BLOCK);
            c.set(2, 4, 3, Blocks.RAW_GOLD_BLOCK);
            c.set(2, 5, 2, Blocks.GOLD_BLOCK);
            c.lantern(0, 5, 0, false);
            c.lantern(4, 5, 4, false);
        } else {
            // Level 3: Massive gilded treasury vault
            c.fill(0, 0, 0, 4, 0, 4, Blocks.POLISHED_DEEPSLATE);
            c.walls(0, 1, 0, 4, 3, 4, Blocks.DEEPSLATE_BRICKS);
            c.walls(0, 2, 0, 4, 2, 4, Blocks.IRON_BARS);
            c.walls(0, 3, 0, 4, 3, 4, Blocks.POLISHED_BLACKSTONE_BRICKS);
            c.corners(0, 1, 0, 4, 5, 4, Blocks.DEEPSLATE_BRICKS);
            c.corners(0, 4, 0, 4, 4, 4, Blocks.GOLD_BLOCK);
            c.corners(0, 2, 0, 4, 2, 4, Blocks.IRON_BLOCK);
            // Radiant gold pyramid
            c.fill(1, 1, 1, 3, 4, 3, Blocks.GOLD_BLOCK);
            c.set(1, 4, 1, Blocks.RAW_GOLD_BLOCK);
            c.set(3, 4, 3, Blocks.RAW_GOLD_BLOCK);
            c.set(2, 5, 2, Blocks.GLOWSTONE);
            c.set(1, 5, 2, Blocks.GOLD_BLOCK);
            c.set(3, 5, 2, Blocks.GOLD_BLOCK);
            c.set(2, 5, 1, Blocks.GOLD_BLOCK);
            c.set(2, 5, 3, Blocks.GOLD_BLOCK);
            c.set(2, 6, 2, Blocks.GOLD_BLOCK);
            c.set(2, 3, 0, Blocks.GOLD_BLOCK);
            c.set(2, 3, 4, Blocks.GOLD_BLOCK);
            c.lantern(0, 6, 0, false);
            c.lantern(4, 6, 0, false);
            c.lantern(0, 6, 4, false);
            c.lantern(4, 6, 4, false);
        }
        return c;
    }

    // =========================================================================
    // 5. ELIXIR STORAGE (5x5) - bulbous purple/pink glass tank
    // =========================================================================
    private static Canvas buildElixirStorage(int level) {
        Canvas c = new Canvas(5, 8, 5);
        if (level == 1) {
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.SMOOTH_STONE);
            // Rounded magenta glass dome
            c.walls(0, 1, 0, 4, 2, 4, Blocks.MAGENTA_STAINED_GLASS);
            c.corners(0, 1, 0, 4, 2, 4, Blocks.AIR);
            c.corners(0, 1, 0, 4, 1, 4, Blocks.COBBLESTONE);
            c.fill(1, 1, 1, 3, 2, 3, Blocks.MAGENTA_CONCRETE);
            c.set(2, 2, 2, Blocks.AMETHYST_BLOCK);
            c.fill(1, 3, 1, 3, 3, 3, Blocks.PINK_STAINED_GLASS);
            c.set(2, 3, 2, Blocks.MAGENTA_CONCRETE);
            c.set(2, 4, 2, Blocks.IRON_BLOCK);
            c.slab(1, 4, 2, Blocks.SMOOTH_STONE_SLAB, SlabType.BOTTOM);
            c.slab(3, 4, 2, Blocks.SMOOTH_STONE_SLAB, SlabType.BOTTOM);
            c.slab(2, 4, 1, Blocks.SMOOTH_STONE_SLAB, SlabType.BOTTOM);
            c.slab(2, 4, 3, Blocks.SMOOTH_STONE_SLAB, SlabType.BOTTOM);
        } else if (level == 2) {
            c.fill(0, 0, 0, 4, 0, 4, Blocks.STONE_BRICKS);
            c.walls(0, 1, 0, 4, 3, 4, Blocks.PURPLE_STAINED_GLASS);
            c.walls(0, 2, 0, 4, 2, 4, Blocks.MAGENTA_STAINED_GLASS);
            c.corners(0, 1, 0, 4, 3, 4, Blocks.IRON_BARS);
            c.corners(0, 1, 0, 4, 1, 4, Blocks.WAXED_COPPER_BLOCK);
            c.fill(1, 1, 1, 3, 3, 3, Blocks.AMETHYST_BLOCK);
            c.set(2, 2, 2, Blocks.PEARLESCENT_FROGLIGHT);
            c.fill(1, 4, 1, 3, 4, 3, Blocks.MAGENTA_STAINED_GLASS);
            c.set(2, 4, 2, Blocks.PEARLESCENT_FROGLIGHT);
            c.set(2, 5, 2, Blocks.WAXED_COPPER_BLOCK);
            c.lantern(0, 4, 0, false);
            c.lantern(4, 4, 4, false);
        } else {
            // Level 3: Ornate glowing crystal elixir sphere
            c.fill(0, 0, 0, 4, 0, 4, Blocks.POLISHED_DEEPSLATE);
            c.walls(0, 1, 0, 4, 4, 4, Blocks.MAGENTA_STAINED_GLASS);
            c.walls(0, 2, 0, 4, 3, 4, Blocks.PINK_STAINED_GLASS);
            c.corners(0, 1, 0, 4, 4, 4, Blocks.DEEPSLATE_BRICK_WALL);
            c.corners(0, 1, 0, 4, 1, 4, Blocks.DEEPSLATE_BRICKS);
            c.corners(0, 4, 0, 4, 4, 4, Blocks.GOLD_BLOCK);
            c.fill(1, 1, 1, 3, 4, 3, Blocks.AMETHYST_BLOCK);
            c.fill(2, 2, 2, 2, 3, 2, Blocks.PEARLESCENT_FROGLIGHT);
            c.set(1, 2, 2, Blocks.PEARLESCENT_FROGLIGHT);
            c.set(3, 2, 2, Blocks.PEARLESCENT_FROGLIGHT);
            c.set(2, 2, 1, Blocks.PEARLESCENT_FROGLIGHT);
            c.set(2, 2, 3, Blocks.PEARLESCENT_FROGLIGHT);
            c.fill(1, 5, 1, 3, 5, 3, Blocks.PURPLE_STAINED_GLASS);
            c.set(2, 5, 2, Blocks.PEARLESCENT_FROGLIGHT);
            c.set(2, 6, 2, Blocks.GOLD_BLOCK);
            c.slab(1, 6, 2, Blocks.WAXED_CUT_COPPER_SLAB, SlabType.BOTTOM);
            c.slab(3, 6, 2, Blocks.WAXED_CUT_COPPER_SLAB, SlabType.BOTTOM);
            c.slab(2, 6, 1, Blocks.WAXED_CUT_COPPER_SLAB, SlabType.BOTTOM);
            c.slab(2, 6, 3, Blocks.WAXED_CUT_COPPER_SLAB, SlabType.BOTTOM);
            c.lantern(0, 5, 0, false);
            c.lantern(4, 5, 0, false);
            c.lantern(0, 5, 4, false);
            c.lantern(4, 5, 4, false);
        }
        return c;
    }

    // =========================================================================
    // 6. BUILDER'S HUT (3x3, Lv1 only) - iconic cozy workshop (+1 builder each)
    // =========================================================================
    private static Canvas buildBuilderHut() {
        Canvas c = new Canvas(3, 6, 3);
        c.fill(0, 0, 0, 2, 0, 2, Blocks.COBBLESTONE);
        c.set(1, 0, 1, Blocks.OAK_PLANKS);
        c.walls(0, 1, 0, 2, 1, 2, Blocks.OAK_PLANKS);
        c.corners(0, 1, 0, 2, 2, 2, Blocks.OAK_LOG);
        c.set(1, 2, 0, Blocks.OAK_PLANKS);
        c.set(0, 2, 1, Blocks.OAK_PLANKS);
        c.set(2, 2, 1, Blocks.OAK_PLANKS);
        // Open doorway facing south (+Z) with workbench visible
        c.clear(1, 1, 2);
        c.clear(1, 2, 2);
        c.set(1, 1, 1, Blocks.CRAFTING_TABLE);
        c.slab(1, 2, 2, Blocks.OAK_SLAB, SlabType.TOP);
        // Warm pitched wooden roof
        c.roofRing(0, 0, 2, 2, 3, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB);
        c.set(1, 3, 1, Blocks.OAK_PLANKS);
        c.slab(1, 4, 1, Blocks.SPRUCE_SLAB, SlabType.BOTTOM);
        return c;
    }

    // =========================================================================
    // 7. WALL (1x1) - auto-connecting Clash of Clans perimeter wall
    // =========================================================================
    private static Canvas buildWall(int level) {
        Canvas c = new Canvas(1, 5, 1);
        if (level == 1) {
            // Lv1: Wooden palisade (connects horizontally via oak fence)
            c.set(0, 0, 0, Blocks.COBBLESTONE);
            c.set(0, 1, 0, Blocks.OAK_LOG);
            c.set(0, 2, 0, Blocks.OAK_FENCE);
        } else if (level == 2) {
            // Lv2: Stone brick wall (connects via stone brick wall)
            c.set(0, 0, 0, Blocks.STONE_BRICKS);
            c.set(0, 1, 0, Blocks.COBBLESTONE);
            c.set(0, 2, 0, Blocks.STONE_BRICKS);
            c.set(0, 3, 0, Blocks.STONE_BRICK_WALL);
        } else {
            // Lv3: Gilded obsidian/deepslate wall (iconic dark-and-gold CoC look)
            c.set(0, 0, 0, Blocks.POLISHED_DEEPSLATE);
            c.set(0, 1, 0, Blocks.DEEPSLATE_BRICKS);
            c.set(0, 2, 0, Blocks.GOLD_BLOCK);
            c.set(0, 3, 0, Blocks.DEEPSLATE_BRICK_WALL);
        }
        return c;
    }

    // =========================================================================
    // 8. CANNON (3x3, Lv1-3) - ground-targeting point defense
    // =========================================================================
    private static Canvas buildCannon(int level) {
        Canvas c = new Canvas(3, 5, 3);
        BlockState muzzle = Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.SOUTH);
        if (level == 1) {
            // Wooden carriage & cast-iron blackstone barrel
            c.fill(0, 0, 0, 2, 0, 2, Blocks.COBBLESTONE);
            c.set(0, 1, 1, Blocks.OAK_LOG);
            c.set(2, 1, 1, Blocks.OAK_LOG);
            c.slab(1, 1, 0, Blocks.OAK_SLAB, SlabType.BOTTOM);
            c.slab(1, 1, 2, Blocks.OAK_SLAB, SlabType.BOTTOM);
            c.set(1, 1, 1, Blocks.OAK_PLANKS);
            c.set(1, 2, 0, Blocks.POLISHED_BLACKSTONE);
            c.set(1, 2, 1, Blocks.POLISHED_BLACKSTONE);
            c.set(1, 2, 2, muzzle);
        } else if (level == 2) {
            // Reinforced stone brick & iron-banded turret
            c.fill(0, 0, 0, 2, 0, 2, Blocks.STONE_BRICKS);
            c.corners(0, 1, 0, 2, 1, 2, Blocks.COBBLESTONE_WALL);
            c.set(0, 1, 1, Blocks.IRON_BLOCK);
            c.set(2, 1, 1, Blocks.IRON_BLOCK);
            c.set(1, 1, 0, Blocks.SPRUCE_PLANKS);
            c.set(1, 1, 1, Blocks.ANVIL);
            c.set(1, 1, 2, Blocks.SPRUCE_PLANKS);
            c.set(1, 2, 0, Blocks.DEEPSLATE_BRICKS);
            c.set(1, 2, 1, Blocks.IRON_BLOCK);
            c.set(1, 2, 2, muzzle);
        } else {
            // Lv3: Gilded deepslate heavy cannon
            c.fill(0, 0, 0, 2, 0, 2, Blocks.POLISHED_DEEPSLATE);
            c.corners(0, 1, 0, 2, 1, 2, Blocks.DEEPSLATE_BRICK_WALL);
            c.set(0, 1, 1, Blocks.GOLD_BLOCK);
            c.set(2, 1, 1, Blocks.GOLD_BLOCK);
            c.set(1, 1, 0, Blocks.DEEPSLATE_BRICKS);
            c.set(1, 1, 1, Blocks.POLISHED_BLACKSTONE);
            c.set(1, 1, 2, Blocks.DEEPSLATE_BRICKS);
            c.set(1, 2, 0, Blocks.OBSIDIAN);
            c.set(1, 2, 1, Blocks.GOLD_BLOCK);
            c.set(1, 2, 2, muzzle);
            c.slab(1, 3, 1, Blocks.POLISHED_BLACKSTONE_SLAB, SlabType.BOTTOM);
        }
        return c;
    }

    // =========================================================================
    // 9. ARCHER TOWER (3x3, Lv1-3) - tall long-range ground & air watchtower
    // =========================================================================
    private static Canvas buildArcherTower(int level) {
        Canvas c = new Canvas(3, 9, 3);
        if (level == 1) {
            // Classic wooden stilt tower
            c.fill(0, 0, 0, 2, 0, 2, Blocks.COBBLESTONE);
            c.corners(0, 1, 0, 2, 3, 2, Blocks.OAK_LOG);
            c.set(1, 1, 1, Blocks.OAK_FENCE);
            c.set(1, 2, 1, Blocks.OAK_FENCE);
            c.fill(0, 3, 0, 2, 3, 2, Blocks.OAK_PLANKS);
            c.walls(0, 4, 0, 2, 4, 2, Blocks.OAK_FENCE);
            c.corners(0, 4, 0, 2, 4, 2, Blocks.OAK_LOG);
            c.set(1, 4, 1, Blocks.GREEN_CARPET);
            c.lantern(0, 5, 0, false);
        } else if (level == 2) {
            // Stone brick & spruce fortified watchtower
            c.fill(0, 0, 0, 2, 0, 2, Blocks.STONE_BRICKS);
            c.corners(0, 1, 0, 2, 4, 2, Blocks.STONE_BRICKS);
            c.walls(0, 1, 0, 2, 2, 2, Blocks.COBBLESTONE);
            c.walls(0, 3, 0, 2, 3, 2, Blocks.SPRUCE_PLANKS);
            c.fill(0, 4, 0, 2, 4, 2, Blocks.SPRUCE_PLANKS);
            c.walls(0, 5, 0, 2, 5, 2, Blocks.STONE_BRICK_WALL);
            c.corners(0, 5, 0, 2, 5, 2, Blocks.STONE_BRICKS);
            c.set(1, 5, 1, Blocks.LIME_CARPET);
            c.lantern(0, 6, 0, false);
            c.lantern(2, 6, 2, false);
        } else {
            // Lv3: Gilded deepslate & emerald sniper bastion
            c.fill(0, 0, 0, 2, 0, 2, Blocks.POLISHED_DEEPSLATE);
            c.walls(0, 1, 0, 2, 4, 2, Blocks.DEEPSLATE_BRICKS);
            c.corners(0, 1, 0, 2, 5, 2, Blocks.POLISHED_DEEPSLATE);
            c.set(1, 2, 2, Blocks.IRON_BARS);
            c.set(1, 3, 0, Blocks.IRON_BARS);
            c.set(0, 3, 1, Blocks.IRON_BARS);
            c.set(2, 3, 1, Blocks.IRON_BARS);
            c.fill(0, 5, 0, 2, 5, 2, Blocks.GOLD_BLOCK);
            c.walls(0, 6, 0, 2, 6, 2, Blocks.DEEPSLATE_BRICK_WALL);
            c.corners(0, 6, 0, 2, 6, 2, Blocks.GOLD_BLOCK);
            c.set(1, 6, 1, Blocks.EMERALD_BLOCK);
            c.lantern(0, 7, 0, false);
            c.lantern(2, 7, 0, false);
            c.lantern(0, 7, 2, false);
            c.lantern(2, 7, 2, false);
        }
        return c;
    }

    // =========================================================================
    // 10. WIZARD TOWER (3x3, Lv1-3) - splash arcane ground & air defense
    // =========================================================================
    private static Canvas buildWizardTower(int level) {
        Canvas c = new Canvas(3, 9, 3);
        if (level == 1) {
            // Carved stone pillar with magenta arcane focus
            c.fill(0, 0, 0, 2, 0, 2, Blocks.COBBLESTONE);
            c.walls(0, 1, 0, 2, 3, 2, Blocks.STONE);
            c.corners(0, 1, 0, 2, 3, 2, Blocks.COBBLESTONE_WALL);
            c.set(1, 1, 1, Blocks.STONE_BRICKS);
            c.set(1, 2, 1, Blocks.PURPLE_STAINED_GLASS);
            c.set(1, 3, 1, Blocks.STONE_BRICKS);
            c.fill(0, 4, 0, 2, 4, 2, Blocks.STONE_BRICKS);
            c.corners(0, 4, 0, 2, 4, 2, Blocks.STONE_BRICK_WALL);
            c.set(1, 4, 1, Blocks.AMETHYST_BLOCK);
            c.set(1, 5, 1, Blocks.AMETHYST_CLUSTER);
            c.lantern(0, 5, 2, false);
        } else if (level == 2) {
            // Amethyst & crying obsidian crystal spire
            c.fill(0, 0, 0, 2, 0, 2, Blocks.STONE_BRICKS);
            c.walls(0, 1, 0, 2, 4, 2, Blocks.STONE_BRICKS);
            c.corners(0, 1, 0, 2, 4, 2, Blocks.AMETHYST_BLOCK);
            c.set(1, 2, 2, Blocks.PURPLE_STAINED_GLASS);
            c.set(1, 3, 0, Blocks.PURPLE_STAINED_GLASS);
            c.set(0, 3, 1, Blocks.PURPLE_STAINED_GLASS);
            c.set(2, 3, 1, Blocks.PURPLE_STAINED_GLASS);
            c.fill(0, 5, 0, 2, 5, 2, Blocks.CRYING_OBSIDIAN);
            c.corners(0, 6, 0, 2, 6, 2, Blocks.AMETHYST_CLUSTER);
            c.set(1, 5, 1, Blocks.AMETHYST_BLOCK);
            c.set(1, 6, 1, Blocks.ENCHANTING_TABLE);
        } else {
            // Lv3: Gilded obsidian arcane citadel spire
            c.fill(0, 0, 0, 2, 0, 2, Blocks.OBSIDIAN);
            c.walls(0, 1, 0, 2, 4, 2, Blocks.POLISHED_BLACKSTONE_BRICKS);
            c.corners(0, 1, 0, 2, 5, 2, Blocks.CRYING_OBSIDIAN);
            c.set(1, 2, 0, Blocks.MAGENTA_STAINED_GLASS);
            c.set(1, 2, 2, Blocks.MAGENTA_STAINED_GLASS);
            c.set(0, 3, 1, Blocks.MAGENTA_STAINED_GLASS);
            c.set(2, 3, 1, Blocks.MAGENTA_STAINED_GLASS);
            c.set(1, 4, 1, Blocks.SEA_LANTERN);
            c.fill(0, 5, 0, 2, 5, 2, Blocks.GOLD_BLOCK);
            c.corners(0, 6, 0, 2, 6, 2, Blocks.AMETHYST_CLUSTER);
            c.set(1, 6, 1, Blocks.AMETHYST_BLOCK);
            c.set(1, 7, 1, Blocks.END_ROD);
        }
        return c;
    }
}
