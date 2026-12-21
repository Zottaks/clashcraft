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
 * Procedural Clash of Clans-style block blueprints for all buildings, plus construction scaffolding.
 *
 * <p>Designed around a gradual, long-runway material ladder so many future levels (Lv 5–12+) can
 * escalate cleanly while every building keeps its classic Clash of Clans silhouette from Lv 1:
 * <ul>
 *   <li>Lv 1: humble starter — coarse dirt / sparse cobble, rough oak wood, fences, torches.</li>
 *   <li>Lv 2: neatened & reinforced — full cobblestone base, tidy oak walls, basic trim.</li>
 *   <li>Lv 3: timber & stone craft — spruce framing, taller stone/cobble waist, modest iron-bar/lantern detail.</li>
 *   <li>Lv 4: masonry upgrade — stone bricks, smooth stone, terracotta/brick trim, first modest crest.</li>
 *   <li>Reserved for future Lv 5–12+: polished andesite/copper, iron blocks, deepslate, blackstone,
 *       gold/emerald/amethyst blocks, obsidian, prismarine, diamond, netherite, glowing froglights/beacons.</li>
 * </ul>
 *
 * <p>Any level can be overridden via a Structure Block file at
 * {@code data/clashcraft/structure/<type>_lv<level>.nbt}.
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
            this.sizeZ = sizeZ;
            this.maxY = maxY;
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

        public int getSizeX() {
            return sizeX;
        }

        public int getSizeZ() {
            return sizeZ;
        }

        public int getMaxY() {
            return maxY;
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

        public void torch(int x, int y, int z) {
            set(x, y, z, Blocks.TORCH);
        }

        public void lantern(int x, int y, int z, boolean hanging) {
            set(x, y, z, Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, hanging));
        }

        /**
         * Builds a symmetric hip/pyramid roof ring from x0..x1, z0..z1 at height y.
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
        int clamped = Math.max(1, Math.min(level, type.getMaxLevel()));
        Canvas canvas = switch (type) {
            case TOWN_HALL -> buildTownHall(clamped);
            case GOLD_MINE -> buildGoldMine(clamped);
            case ELIXIR_COLLECTOR -> buildElixirCollector(clamped);
            case DARK_ELIXIR_DRILL -> buildDarkElixirDrill(clamped);
            case GOLD_STORAGE -> buildGoldStorage(clamped);
            case ELIXIR_STORAGE -> buildElixirStorage(clamped);
            case DARK_ELIXIR_STORAGE -> buildDarkElixirStorage(clamped);
            case BARBARIAN_KING_ALTAR -> buildHeroAltar(false);
            case ARCHER_QUEEN_ALTAR -> buildHeroAltar(true);
            case BUILDER_HUT -> buildBuilderHut();
            case BARRACKS -> buildBarracks(clamped);
            case ARMY_CAMP -> buildArmyCamp(clamped);
            case LABORATORY -> buildLaboratory(clamped);
            case WALL -> buildWall(clamped);
            case CANNON -> buildCannon(clamped);
            case ARCHER_TOWER -> buildArcherTower(clamped);
            case WIZARD_TOWER -> buildWizardTower(clamped);
            case MORTAR -> buildMortar(clamped);
            case AIR_DEFENSE -> buildAirDefense(clamped);
            case AIR_SWEEPER -> buildAirSweeper(clamped);
            case MINE -> buildMine();
        };
        if (clamped >= 4) addHighLevelCrest(canvas, type, clamped);
        return canvas;
    }

    private static void addHighLevelCrest(Canvas canvas, BuildingType type, int level) {
        Block crest = switch (level) {
            case 4 -> Blocks.CUT_COPPER;
            case 5 -> Blocks.GOLD_BLOCK;
            default -> Blocks.DIAMOND_BLOCK;
        };
        if (type.isTrap()) return;
        if (type.isWall()) {
            canvas.set(0, 0, 0, crest);
            return;
        }
        int x = canvas.getSizeX() / 2;
        int z = canvas.getSizeZ() / 2;
        int y = Math.min(canvas.getMaxY() - 1, Math.max(1, type.getStats(level).height() - 1));
        canvas.set(x, y, z, crest);
        if (canvas.getSizeX() >= 3 && canvas.getSizeZ() >= 3) {
            Block trim = level >= 6 ? Blocks.EMERALD_BLOCK : (level == 5 ? Blocks.GOLD_BLOCK : Blocks.COPPER_BLOCK);
            canvas.set(Math.max(0, x - 1), 0, z, trim);
            canvas.set(Math.min(canvas.getSizeX() - 1, x + 1), 0, z, trim);
            canvas.set(x, 0, Math.max(0, z - 1), trim);
            canvas.set(x, 0, Math.min(canvas.getSizeZ() - 1, z + 1), trim);
        }
    }

    public static Canvas buildScaffolding(BuildingType type, int currentLevel, int targetLevel) {
        int sx = type.getSizeX();
        int sz = type.getSizeZ();
        int height = type.getStats(targetLevel).height();
        Canvas c = new Canvas(sx, height + 3, sz);

        if (currentLevel > 0) {
            Canvas existing = build(type, currentLevel);
            c.getBlocks().putAll(existing.getBlocks());
        } else {
            c.fill(0, 0, 0, sx - 1, 0, sz - 1, Blocks.COARSE_DIRT);
            c.walls(0, 0, 0, sx - 1, 0, sz - 1, Blocks.COBBLESTONE);
            if (sx >= 3 && sz >= 3) {
                c.fill(1, 0, 1, sx - 2, 0, sz - 2, Blocks.OAK_PLANKS);
                c.set(1, 1, 1, Blocks.CRAFTING_TABLE);
                c.set(sx - 2, 1, sz - 2, Blocks.BARREL);
                c.set(sx / 2, 1, sz / 2, Blocks.OAK_LOG);
            }
        }

        int scaffoldTop = Math.min(height, Math.max(2, height - 1));
        for (int y = 1; y <= scaffoldTop; y++) {
            c.set(0, y, 0, Blocks.SCAFFOLDING);
            c.set(sx - 1, y, 0, Blocks.SCAFFOLDING);
            c.set(0, y, sz - 1, Blocks.SCAFFOLDING);
            c.set(sx - 1, y, sz - 1, Blocks.SCAFFOLDING);
        }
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
        c.fill(0, scaffoldTop, 0, sx - 1, scaffoldTop, 0, Blocks.SCAFFOLDING);
        c.fill(0, scaffoldTop, sz - 1, sx - 1, scaffoldTop, sz - 1, Blocks.SCAFFOLDING);
        c.torch(0, scaffoldTop + 1, 0);
        c.torch(sx - 1, scaffoldTop + 1, sz - 1);
        return c;
    }

    // =========================================================================
    // 1. TOWN HALL (7x7) — classic CoC red-roofed village hall
    // =========================================================================
    private static Canvas buildTownHall(int level) {
        Canvas c = new Canvas(7, 10, 7);
        if (level == 1) {
            // Lv1: Humble rustic wooden village hall (just oak, dirt, sparse cobble & simple red roof)
            c.fill(0, 0, 0, 6, 0, 6, Blocks.COARSE_DIRT);
            c.corners(0, 0, 0, 6, 0, 6, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 5, 0, 5, Blocks.OAK_PLANKS);
            c.set(3, 0, 6, Blocks.COBBLESTONE);
            // Simple 5x5 wooden hall
            c.walls(1, 1, 1, 5, 2, 5, Blocks.OAK_PLANKS);
            c.corners(1, 1, 1, 5, 2, 5, Blocks.OAK_LOG);
            c.set(1, 2, 3, Blocks.OAK_FENCE);
            c.set(5, 2, 3, Blocks.OAK_FENCE);
            c.set(3, 2, 1, Blocks.OAK_FENCE);
            // Modest doorway facing south (+Z)
            c.clearBox(3, 1, 5, 3, 2, 5);
            c.door(3, 1, 5, Blocks.OAK_DOOR, Direction.NORTH);
            c.set(2, 1, 6, Blocks.OAK_FENCE);
            c.torch(2, 2, 6);
            // Low pitched red-terracotta & oak-stair roof
            c.roofRing(1, 1, 5, 5, 3, Blocks.OAK_STAIRS, Blocks.OAK_PLANKS);
            c.fill(2, 3, 2, 4, 3, 4, Blocks.RED_TERRACOTTA);
            c.fill(2, 4, 2, 4, 4, 4, Blocks.RED_TERRACOTTA);
            c.slab(3, 5, 3, Blocks.OAK_SLAB, SlabType.BOTTOM);
        } else if (level == 2) {
            // Lv2: Full cobble foundation, stone waist, taller oak walls, fuller red roof & chimney
            c.fill(0, 0, 0, 6, 0, 6, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 5, 0, 5, Blocks.OAK_PLANKS);
            c.set(3, 0, 6, Blocks.SMOOTH_STONE);
            // Walls (3 tall, cobble bottom + oak above)
            c.walls(1, 1, 1, 5, 1, 5, Blocks.COBBLESTONE);
            c.walls(1, 2, 1, 5, 3, 5, Blocks.OAK_PLANKS);
            c.corners(1, 1, 1, 5, 3, 5, Blocks.OAK_LOG);
            c.set(1, 2, 3, Blocks.GLASS_PANE);
            c.set(5, 2, 3, Blocks.GLASS_PANE);
            c.set(3, 2, 1, Blocks.GLASS_PANE);
            // Small porch with 2 torches
            c.clearBox(3, 1, 5, 3, 2, 5);
            c.door(3, 1, 5, Blocks.OAK_DOOR, Direction.NORTH);
            c.set(2, 1, 6, Blocks.OAK_FENCE);
            c.set(4, 1, 6, Blocks.OAK_FENCE);
            c.torch(2, 2, 6);
            c.torch(4, 2, 6);
            // Overhanging roof with red terracotta tiers + tiny brick chimney
            c.roofRing(0, 0, 6, 6, 4, Blocks.OAK_STAIRS, Blocks.OAK_SLAB);
            c.fill(1, 4, 1, 5, 4, 5, Blocks.RED_TERRACOTTA);
            c.fill(2, 5, 2, 4, 5, 4, Blocks.RED_TERRACOTTA);
            c.slab(2, 6, 3, Blocks.OAK_SLAB, SlabType.BOTTOM);
            c.set(3, 6, 3, Blocks.RED_TERRACOTTA);
            c.slab(4, 6, 3, Blocks.OAK_SLAB, SlabType.BOTTOM);
            c.set(4, 5, 2, Blocks.BRICKS);
            c.set(4, 6, 2, Blocks.BRICKS);
        } else {
            // Lv3: Spruce-framed hall, plastered smooth-stone upper walls, brick-trimmed red roof & modest porch
            c.fill(0, 0, 0, 6, 0, 6, Blocks.COBBLESTONE);
            c.walls(0, 0, 0, 6, 0, 6, Blocks.STONE_BRICKS);
            c.fill(1, 0, 1, 5, 0, 5, Blocks.SPRUCE_PLANKS);
            c.set(3, 0, 6, Blocks.SMOOTH_STONE);
            c.corners(0, 1, 0, 6, 1, 6, Blocks.OAK_FENCE);
            // Walls
            c.walls(1, 1, 1, 5, 1, 5, Blocks.COBBLESTONE);
            c.walls(1, 2, 1, 5, 3, 5, Blocks.BIRCH_PLANKS);
            c.corners(1, 1, 1, 5, 3, 5, Blocks.SPRUCE_LOG);
            c.set(1, 2, 3, Blocks.GLASS_PANE);
            c.set(5, 2, 3, Blocks.GLASS_PANE);
            c.set(3, 2, 1, Blocks.GLASS_PANE);
            c.set(2, 2, 5, Blocks.GLASS_PANE);
            c.set(4, 2, 5, Blocks.GLASS_PANE);
            // Entrance porch with warm orange-terracotta crest (saving gold blocks for high levels!)
            c.clearBox(3, 1, 5, 3, 2, 5);
            c.door(3, 1, 5, Blocks.SPRUCE_DOOR, Direction.NORTH);
            c.set(2, 1, 6, Blocks.SPRUCE_FENCE);
            c.set(4, 1, 6, Blocks.SPRUCE_FENCE);
            c.set(2, 2, 6, Blocks.SPRUCE_FENCE);
            c.set(4, 2, 6, Blocks.SPRUCE_FENCE);
            c.set(3, 3, 5, Blocks.YELLOW_TERRACOTTA);
            c.set(3, 1, 6, Blocks.RED_CARPET);
            c.lantern(2, 3, 6, false);
            c.lantern(4, 3, 6, false);
            // Stepped red terracotta & brick-stair roof with small ridge
            c.roofRing(0, 0, 6, 6, 4, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS);
            c.fill(1, 4, 1, 5, 4, 5, Blocks.RED_TERRACOTTA);
            c.roofRing(1, 1, 5, 5, 5, Blocks.BRICK_STAIRS, Blocks.RED_TERRACOTTA);
            c.fill(2, 5, 2, 4, 5, 4, Blocks.RED_TERRACOTTA);
            c.fill(2, 6, 2, 4, 6, 4, Blocks.RED_WOOL);
            c.set(3, 7, 3, Blocks.YELLOW_TERRACOTTA);
            c.slab(3, 7, 2, Blocks.BRICK_SLAB, SlabType.BOTTOM);
            c.slab(3, 7, 4, Blocks.BRICK_SLAB, SlabType.BOTTOM);
            c.slab(2, 7, 3, Blocks.BRICK_SLAB, SlabType.BOTTOM);
            c.slab(4, 7, 3, Blocks.BRICK_SLAB, SlabType.BOTTOM);
            c.set(4, 6, 2, Blocks.BRICKS);
            c.set(4, 7, 2, Blocks.BRICKS);
        }
        return c;
    }

    // =========================================================================
    // 2. GOLD MINE (5x5) — simple mine shaft opening with rails & raw ore
    // =========================================================================
    private static Canvas buildGoldMine(int level) {
        Canvas c = new Canvas(5, 7, 5);
        if (level == 1) {
            // Lv1: Tiny prospect pit — gravel, dirt, low cobble bank & oak portal
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COARSE_DIRT);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.GRAVEL);
            c.fill(0, 1, 0, 4, 1, 1, Blocks.COBBLESTONE);
            c.fill(1, 2, 0, 3, 2, 0, Blocks.STONE);
            c.clear(2, 1, 1);
            c.set(2, 1, 0, Blocks.GOLD_ORE);
            c.set(1, 1, 1, Blocks.OAK_LOG);
            c.set(3, 1, 1, Blocks.OAK_LOG);
            c.set(1, 2, 1, Blocks.OAK_LOG);
            c.set(3, 2, 1, Blocks.OAK_LOG);
            c.fill(1, 3, 1, 3, 3, 1, Blocks.OAK_PLANKS);
            c.set(2, 1, 2, Blocks.RAIL);
            c.set(0, 1, 3, Blocks.BARREL);
            c.torch(0, 2, 3);
        } else if (level == 2) {
            // Lv2: Cobble border, slightly taller rock mound, lean-to timber awning & raw ore stack
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COARSE_DIRT);
            c.walls(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 2, Blocks.GRAVEL);
            c.fill(0, 1, 0, 4, 2, 1, Blocks.COBBLESTONE);
            c.set(1, 3, 0, Blocks.COBBLESTONE);
            c.set(2, 3, 0, Blocks.GOLD_ORE);
            c.set(3, 3, 0, Blocks.STONE);
            c.clearBox(2, 1, 1, 2, 2, 1);
            c.set(2, 1, 0, Blocks.RAW_GOLD_BLOCK);
            c.set(1, 1, 1, Blocks.OAK_LOG);
            c.set(3, 1, 1, Blocks.OAK_LOG);
            c.set(1, 2, 1, Blocks.OAK_LOG);
            c.set(3, 2, 1, Blocks.OAK_LOG);
            c.fill(1, 3, 1, 3, 3, 1, Blocks.OAK_PLANKS);
            // Front oak awning
            c.set(1, 1, 3, Blocks.OAK_FENCE);
            c.set(3, 1, 3, Blocks.OAK_FENCE);
            c.set(1, 2, 3, Blocks.OAK_FENCE);
            c.set(3, 2, 3, Blocks.OAK_FENCE);
            c.fill(1, 3, 2, 3, 3, 3, Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            c.set(2, 1, 2, Blocks.RAIL);
            c.set(2, 1, 3, Blocks.RAIL);
            c.set(0, 1, 3, Blocks.BARREL);
            c.set(4, 1, 2, Blocks.GOLD_ORE);
            c.torch(0, 2, 3);
        } else {
            // Lv3: Spruce-framed hoist with hanging chain, stone walls & richer raw gold pile
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.COARSE_DIRT);
            c.fill(0, 1, 0, 4, 2, 0, Blocks.STONE);
            c.set(1, 2, 0, Blocks.GOLD_ORE);
            c.set(2, 2, 0, Blocks.RAW_GOLD_BLOCK);
            c.set(3, 2, 0, Blocks.GOLD_ORE);
            c.walls(0, 1, 0, 4, 1, 4, Blocks.COBBLESTONE_WALL);
            c.clear(2, 1, 4);
            c.clear(2, 1, 0);
            c.set(2, 1, 0, Blocks.STONE);
            // Spruce hoist gantry
            c.corners(1, 1, 1, 3, 4, 3, Blocks.SPRUCE_LOG);
            c.fill(1, 4, 1, 3, 4, 3, Blocks.SPRUCE_PLANKS);
            c.clear(2, 4, 2);
            c.set(2, 5, 2, Blocks.SMOOTH_STONE);
            c.set(2, 4, 2, Blocks.CHAIN);
            c.set(2, 3, 2, Blocks.CHAIN);
            c.set(2, 2, 2, Blocks.CHAIN);
            c.set(2, 1, 2, Blocks.RAW_GOLD_BLOCK);
            c.set(2, 1, 3, Blocks.RAIL);
            c.set(2, 1, 4, Blocks.RAIL);
            c.set(0, 1, 2, Blocks.GOLD_ORE);
            c.set(4, 1, 2, Blocks.RAW_GOLD_BLOCK);
            c.set(4, 1, 3, Blocks.GOLD_ORE);
            c.set(0, 1, 3, Blocks.BARREL);
            c.slab(1, 5, 1, Blocks.SPRUCE_SLAB, SlabType.BOTTOM);
            c.slab(3, 5, 1, Blocks.SPRUCE_SLAB, SlabType.BOTTOM);
            c.lantern(1, 5, 3, false);
        }
        return c;
    }

    // =========================================================================
    // 3. ELIXIR COLLECTOR (5x5) — pink/magenta glass pump tube
    // =========================================================================
    private static Canvas buildElixirCollector(int level) {
        Canvas c = new Canvas(5, 7, 5);
        if (level == 1) {
            // Lv1: Slim wooden-braced glass tube with simple fence pump handle
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COARSE_DIRT);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.COBBLESTONE);
            c.set(1, 1, 2, Blocks.OAK_FENCE);
            c.set(3, 1, 2, Blocks.OAK_FENCE);
            c.set(2, 1, 1, Blocks.OAK_FENCE);
            c.set(2, 1, 3, Blocks.OAK_FENCE);
            c.set(1, 2, 2, Blocks.OAK_FENCE);
            c.set(3, 2, 2, Blocks.OAK_FENCE);
            c.set(2, 1, 2, Blocks.MAGENTA_CONCRETE);
            c.set(2, 2, 2, Blocks.MAGENTA_STAINED_GLASS);
            c.fill(1, 3, 1, 3, 3, 3, Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            c.set(2, 3, 2, Blocks.OAK_PLANKS);
            c.set(2, 4, 2, Blocks.OAK_FENCE);
        } else if (level == 2) {
            // Lv2: Wider cross-shaped glass cylinder on cobble pad with stone cap & iron pump rod
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.SMOOTH_STONE);
            c.corners(1, 1, 1, 3, 2, 3, Blocks.OAK_FENCE);
            for (int y = 1; y <= 2; y++) {
                c.set(2, y, 1, Blocks.MAGENTA_STAINED_GLASS);
                c.set(2, y, 3, Blocks.MAGENTA_STAINED_GLASS);
                c.set(1, y, 2, Blocks.MAGENTA_STAINED_GLASS);
                c.set(3, y, 2, Blocks.MAGENTA_STAINED_GLASS);
                c.set(2, y, 2, y == 1 ? Blocks.MAGENTA_CONCRETE : Blocks.PINK_CONCRETE);
            }
            c.set(2, 1, 0, Blocks.COBBLESTONE);
            c.set(2, 1, 4, Blocks.COBBLESTONE);
            c.fill(1, 3, 1, 3, 3, 3, Blocks.COBBLESTONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            c.set(2, 3, 2, Blocks.SMOOTH_STONE);
            c.set(2, 4, 2, Blocks.IRON_BARS);
            c.torch(0, 1, 4);
        } else {
            // Lv3: Taller 3x3 glass cylinder braced by spruce/cobble struts & smooth stone ring
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.SMOOTH_STONE);
            c.corners(0, 1, 0, 4, 2, 4, Blocks.COBBLESTONE_WALL);
            c.set(2, 1, 0, Blocks.ANDESITE);
            c.set(2, 1, 4, Blocks.ANDESITE);
            for (int y = 1; y <= 3; y++) {
                c.walls(1, y, 1, 3, y, 3, y == 2 ? Blocks.PINK_STAINED_GLASS : Blocks.MAGENTA_STAINED_GLASS);
                c.set(2, y, 2, y == 2 ? Blocks.PINK_CONCRETE : Blocks.MAGENTA_CONCRETE);
            }
            c.corners(1, 1, 1, 3, 3, 3, Blocks.SPRUCE_FENCE);
            c.fill(1, 4, 1, 3, 4, 3, Blocks.SMOOTH_STONE);
            c.set(2, 4, 2, Blocks.POLISHED_ANDESITE);
            c.set(2, 5, 2, Blocks.IRON_BARS);
            c.lantern(0, 3, 4, false);
        }
        return c;
    }

    // =========================================================================
    // Dark Elixir Drill — restored original deep-slate bore with a sealed violet reservoir.
    // =========================================================================
    private static Canvas buildDarkElixirDrill(int level) {
        Canvas c = new Canvas(5, 7, 5);
        Block stone = level >= 4 ? Blocks.POLISHED_BLACKSTONE_BRICKS : Blocks.DEEPSLATE_BRICKS;
        Block glass = level >= 5 ? Blocks.PURPLE_STAINED_GLASS : Blocks.TINTED_GLASS;
        c.fill(0, 0, 0, 4, 0, 4, Blocks.DEEPSLATE_TILES);
        c.fill(1, 0, 1, 3, 0, 3, Blocks.BLACKSTONE);
        // squat industrial pump housing with a visible dark-elixir reservoir
        c.walls(0, 1, 0, 4, 2, 4, stone);
        c.corners(0, 1, 0, 4, 2, 4, Blocks.POLISHED_BLACKSTONE);
        c.fill(1, 1, 1, 3, 2, 3, glass);
        c.clearBox(1, 1, 1, 3, 1, 3);
        c.fill(1, 1, 1, 3, 1, 3, Blocks.PURPLE_CONCRETE);
        c.set(2, 2, 2, Blocks.AMETHYST_BLOCK);
        // raised drill derrick, crossbar and hanging bore
        c.set(2, 3, 2, Blocks.CRYING_OBSIDIAN);
        c.set(2, 4, 2, Blocks.CHAIN);
        c.set(2, 5, 2, Blocks.POINTED_DRIPSTONE);
        c.set(1, 3, 2, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        c.set(3, 3, 2, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        c.set(1, 4, 2, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        c.set(3, 4, 2, Blocks.POLISHED_BLACKSTONE_BRICK_WALL);
        c.set(0, 2, 2, Blocks.SOUL_LANTERN);
        c.set(4, 2, 2, Blocks.SOUL_LANTERN);
        if (level >= 3) {
            c.set(0, 3, 2, Blocks.CHAIN);
            c.set(4, 3, 2, Blocks.CHAIN);
            c.set(2, 6, 2, Blocks.IRON_BLOCK);
        }
        if (level >= 5) {
            c.set(0, 1, 0, Blocks.CRYING_OBSIDIAN);
            c.set(4, 1, 4, Blocks.CRYING_OBSIDIAN);
            c.set(2, 2, 0, Blocks.PURPLE_STAINED_GLASS);
            c.set(2, 2, 4, Blocks.PURPLE_STAINED_GLASS);
        }
        return c;
    }

    private static Canvas buildHeroAltar(boolean queen) {
        // Low, walkable ceremonial platform: an unmistakable altar silhouette, not a tower.
        Canvas c = new Canvas(3, 3, 3);
        Block stone = queen ? Blocks.POLISHED_DEEPSLATE : Blocks.STONE_BRICKS;
        Block trim = queen ? Blocks.PURPLE_TERRACOTTA : Blocks.CHISELED_STONE_BRICKS;
        Block accent = queen ? Blocks.MAGENTA_CONCRETE : Blocks.YELLOW_TERRACOTTA;
        c.fill(0, 0, 0, 2, 0, 2, stone);
        c.fill(0, 1, 0, 2, 1, 2, queen ? Blocks.PURPLE_CONCRETE : Blocks.GOLD_BLOCK);
        c.corners(0, 1, 0, 2, 1, 2, trim);
        c.set(1, 1, 1, accent);
        // Open tile border with corner markers surrounds the raised hero emblem.
        c.set(1, 1, 0, queen ? Blocks.PINK_TERRACOTTA : Blocks.YELLOW_TERRACOTTA);
        c.set(1, 1, 2, queen ? Blocks.PINK_TERRACOTTA : Blocks.YELLOW_TERRACOTTA);
        c.set(0, 1, 1, queen ? Blocks.PINK_TERRACOTTA : Blocks.YELLOW_TERRACOTTA);
        c.set(2, 1, 1, queen ? Blocks.PINK_TERRACOTTA : Blocks.YELLOW_TERRACOTTA);
        // Small, recognizable crown/bow emblems rise only one block above the platform.
        c.set(1, 2, 1, queen ? Blocks.AMETHYST_BLOCK : Blocks.GOLD_BLOCK);
        c.set(1, 2, 0, queen ? Blocks.PINK_CANDLE : Blocks.YELLOW_CANDLE);
        c.set(1, 2, 2, queen ? Blocks.PINK_CANDLE : Blocks.YELLOW_CANDLE);
        return c;
    }

    // =========================================================================
    // 4. GOLD STORAGE (5x5) — open wooden tub heaped with raw gold
    // =========================================================================
    private static Canvas buildGoldStorage(int level) {
        Canvas c = new Canvas(5, 6, 5);
        if (level == 1) {
            // Lv1: Small 3x3 wooden crate holding a humble pile of raw gold
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COARSE_DIRT);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.OAK_PLANKS);
            c.walls(0, 1, 0, 4, 1, 4, Blocks.OAK_PLANKS);
            c.corners(0, 1, 0, 4, 1, 4, Blocks.OAK_LOG);
            c.fill(1, 1, 1, 3, 1, 3, Blocks.OAK_PLANKS);
            c.set(2, 1, 2, Blocks.RAW_GOLD_BLOCK);
            c.set(1, 1, 2, Blocks.RAW_GOLD_BLOCK);
            c.set(2, 1, 1, Blocks.GOLD_ORE);
            c.set(3, 1, 3, Blocks.GOLD_ORE);
            c.set(2, 2, 2, Blocks.RAW_GOLD_BLOCK);
        } else if (level == 2) {
            // Lv2: Deeper cobble-backed oak tub with fuller raw gold mound
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.OAK_PLANKS);
            c.walls(0, 1, 0, 4, 2, 4, Blocks.OAK_PLANKS);
            c.corners(0, 1, 0, 4, 2, 4, Blocks.OAK_LOG);
            c.fill(1, 1, 1, 3, 2, 3, Blocks.RAW_GOLD_BLOCK);
            c.set(1, 2, 1, Blocks.GOLD_ORE);
            c.set(3, 2, 3, Blocks.GOLD_ORE);
            c.set(2, 3, 2, Blocks.RAW_GOLD_BLOCK);
            c.torch(0, 3, 0);
            c.torch(4, 3, 4);
        } else {
            // Lv3: Spruce tub with iron-bar side bands & single gold-block peak (saving full vaults for Lv4+!)
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.walls(0, 0, 0, 4, 0, 4, Blocks.STONE_BRICKS);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.SPRUCE_PLANKS);
            c.walls(0, 1, 0, 4, 2, 4, Blocks.SPRUCE_PLANKS);
            c.corners(0, 1, 0, 4, 3, 4, Blocks.SPRUCE_LOG);
            c.set(2, 2, 0, Blocks.IRON_BARS);
            c.set(2, 2, 4, Blocks.IRON_BARS);
            c.set(0, 2, 2, Blocks.IRON_BARS);
            c.set(4, 2, 2, Blocks.IRON_BARS);
            c.fill(1, 1, 1, 3, 2, 3, Blocks.RAW_GOLD_BLOCK);
            c.set(1, 3, 2, Blocks.RAW_GOLD_BLOCK);
            c.set(3, 3, 2, Blocks.RAW_GOLD_BLOCK);
            c.set(2, 3, 1, Blocks.RAW_GOLD_BLOCK);
            c.set(2, 3, 3, Blocks.RAW_GOLD_BLOCK);
            c.set(2, 3, 2, Blocks.GOLD_BLOCK);
            c.set(2, 4, 2, Blocks.RAW_GOLD_BLOCK);
            c.lantern(0, 4, 0, false);
            c.lantern(4, 4, 4, false);
        }
        return c;
    }

    // =========================================================================
    // 5. ELIXIR STORAGE (5x5) — rounded glass tank of purple/pink elixir
    // =========================================================================
    // Dark Elixir Storage — squat dark-violet tank, beveled lid, and timber support feet.
    private static Canvas buildDarkElixirStorage(int level) {
        Canvas c = new Canvas(5, 6, 5);
        Block tank = level >= 4 ? Blocks.PURPLE_STAINED_GLASS : Blocks.TINTED_GLASS;
        Block trim = level >= 5 ? Blocks.CRYING_OBSIDIAN : Blocks.POLISHED_BLACKSTONE;
        Block wood = level >= 3 ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS;

        // Short timber skid and four feet support the squat, rounded vault silhouette.
        c.fill(0, 0, 0, 4, 0, 4, Blocks.POLISHED_BLACKSTONE_BRICKS);
        c.fill(1, 0, 1, 3, 0, 3, wood);
        c.set(0, 0, 0, Blocks.SPRUCE_LOG);
        c.set(4, 0, 0, Blocks.SPRUCE_LOG);
        c.set(0, 0, 4, Blocks.SPRUCE_LOG);
        c.set(4, 0, 4, Blocks.SPRUCE_LOG);
        c.set(0, 1, 0, Blocks.SPRUCE_FENCE);
        c.set(4, 1, 0, Blocks.SPRUCE_FENCE);
        c.set(0, 1, 4, Blocks.SPRUCE_FENCE);
        c.set(4, 1, 4, Blocks.SPRUCE_FENCE);

        // A dark, near-cylindrical glass tank: black corner casing, violet windows, liquid core.
        c.corners(1, 1, 1, 3, 3, 3, trim);
        c.set(2, 1, 1, tank);
        c.set(2, 1, 3, tank);
        c.set(1, 1, 2, tank);
        c.set(3, 1, 2, tank);
        c.set(2, 2, 1, tank);
        c.set(2, 2, 3, tank);
        c.set(1, 2, 2, tank);
        c.set(3, 2, 2, tank);
        c.set(2, 3, 1, tank);
        c.set(2, 3, 3, tank);
        c.set(1, 3, 2, tank);
        c.set(3, 3, 2, tank);
        c.fill(2, 1, 2, 2, 2, 2, Blocks.PURPLE_CONCRETE);
        c.set(2, 3, 2, Blocks.PURPLE_STAINED_GLASS);

        // Heavy domed lid with the characteristic square fill hatch.
        c.fill(1, 4, 1, 3, 4, 3, trim);
        c.set(2, 4, 2, Blocks.PURPLE_STAINED_GLASS);
        c.slab(1, 4, 2, Blocks.POLISHED_BLACKSTONE_SLAB, SlabType.BOTTOM);
        c.slab(3, 4, 2, Blocks.POLISHED_BLACKSTONE_SLAB, SlabType.BOTTOM);
        c.slab(2, 4, 1, Blocks.POLISHED_BLACKSTONE_SLAB, SlabType.BOTTOM);
        c.slab(2, 4, 3, Blocks.POLISHED_BLACKSTONE_SLAB, SlabType.BOTTOM);
        if (level >= 3) {
            c.set(0, 2, 2, Blocks.CHAIN);
            c.set(4, 2, 2, Blocks.CHAIN);
            c.set(2, 5, 2, Blocks.IRON_TRAPDOOR);
        } else {
            c.set(2, 5, 2, Blocks.POLISHED_BLACKSTONE);
        }
        return c;
    }

    private static Canvas buildElixirStorage(int level) {
        Canvas c = new Canvas(5, 6, 5);
        if (level == 1) {
            // Lv1: Compact 3x3 glass jar capped with an oak lid
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COARSE_DIRT);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.COBBLESTONE);
            c.walls(1, 1, 1, 3, 2, 3, Blocks.MAGENTA_STAINED_GLASS);
            c.set(2, 1, 2, Blocks.MAGENTA_WOOL);
            c.set(2, 2, 2, Blocks.PINK_STAINED_GLASS);
            c.fill(1, 3, 1, 3, 3, 3, Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            c.set(2, 3, 2, Blocks.OAK_PLANKS);
        } else if (level == 2) {
            // Lv2: Wider 5x5 rounded glass basin with oak corner posts & stone cap
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.SMOOTH_STONE);
            c.walls(0, 1, 0, 4, 2, 4, Blocks.MAGENTA_STAINED_GLASS);
            c.corners(0, 1, 0, 4, 2, 4, Blocks.AIR);
            c.corners(0, 1, 0, 4, 2, 4, Blocks.OAK_FENCE);
            c.fill(1, 1, 1, 3, 2, 3, Blocks.MAGENTA_CONCRETE);
            c.fill(1, 3, 1, 3, 3, 3, Blocks.PINK_STAINED_GLASS);
            c.set(2, 3, 2, Blocks.MAGENTA_CONCRETE);
            c.slab(2, 4, 2, Blocks.SMOOTH_STONE_SLAB, SlabType.BOTTOM);
            c.torch(0, 3, 0);
        } else {
            // Lv3: Taller glass tank with cobble-wall corner struts & smooth stone collar
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.SMOOTH_STONE);
            c.walls(0, 1, 0, 4, 2, 4, Blocks.PURPLE_STAINED_GLASS);
            c.walls(0, 2, 0, 4, 2, 4, Blocks.MAGENTA_STAINED_GLASS);
            c.corners(0, 1, 0, 4, 2, 4, Blocks.AIR);
            c.corners(0, 1, 0, 4, 2, 4, Blocks.COBBLESTONE_WALL);
            c.fill(1, 1, 1, 3, 2, 3, Blocks.MAGENTA_CONCRETE);
            c.set(2, 2, 2, Blocks.PINK_CONCRETE);
            c.fill(1, 3, 1, 3, 3, 3, Blocks.MAGENTA_STAINED_GLASS);
            c.set(2, 3, 2, Blocks.PINK_CONCRETE);
            c.slab(1, 4, 2, Blocks.SMOOTH_STONE_SLAB, SlabType.BOTTOM);
            c.slab(3, 4, 2, Blocks.SMOOTH_STONE_SLAB, SlabType.BOTTOM);
            c.slab(2, 4, 1, Blocks.SMOOTH_STONE_SLAB, SlabType.BOTTOM);
            c.slab(2, 4, 3, Blocks.SMOOTH_STONE_SLAB, SlabType.BOTTOM);
            c.set(2, 4, 2, Blocks.POLISHED_ANDESITE);
            c.lantern(0, 3, 0, false);
            c.lantern(4, 3, 4, false);
        }
        return c;
    }

    // =========================================================================
    // 6. BUILDER'S HUT (3x3, Lv1 only) — cozy iconic starter workshop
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
        c.clear(1, 1, 2);
        c.clear(1, 2, 2);
        c.set(1, 1, 1, Blocks.CRAFTING_TABLE);
        c.slab(1, 2, 2, Blocks.OAK_SLAB, SlabType.TOP);
        c.roofRing(0, 0, 2, 2, 3, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_SLAB);
        c.set(1, 3, 1, Blocks.OAK_PLANKS);
        c.slab(1, 4, 1, Blocks.SPRUCE_SLAB, SlabType.BOTTOM);
        return c;
    }

    // =========================================================================
    // 7. BARRACKS (5x5, Lv1-4) — CoC training hall (Barb -> Arch -> Gob -> Giant)
    // =========================================================================
    private static Canvas buildBarracks(int level) {
        Canvas c = new Canvas(5, 8, 5);
        if (level == 1) {
            // Lv1 (Barbarian): Simple rustic oak shed & training post
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COARSE_DIRT);
            c.corners(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.OAK_PLANKS);
            c.walls(1, 1, 1, 3, 2, 3, Blocks.OAK_PLANKS);
            c.corners(1, 1, 1, 3, 2, 3, Blocks.OAK_LOG);
            c.clearBox(2, 1, 3, 2, 2, 3);
            c.set(2, 1, 2, Blocks.BARREL);
            c.set(0, 1, 3, Blocks.OAK_FENCE);
            c.set(0, 2, 3, Blocks.HAY_BLOCK); // humble sparring dummy
            c.torch(4, 1, 3);
            c.roofRing(1, 1, 3, 3, 3, Blocks.OAK_STAIRS, Blocks.OAK_SLAB);
            c.set(2, 3, 2, Blocks.OAK_PLANKS);
            c.slab(2, 4, 2, Blocks.OAK_SLAB, SlabType.BOTTOM);
        } else if (level == 2) {
            // Lv2 (Archer + Goblin): Cobble pad, target and small loot accents under a terracotta roof
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.OAK_PLANKS);
            c.walls(1, 1, 1, 3, 2, 3, Blocks.OAK_PLANKS);
            c.corners(1, 1, 1, 3, 3, 3, Blocks.OAK_LOG);
            c.set(1, 3, 2, Blocks.OAK_PLANKS);
            c.set(3, 3, 2, Blocks.OAK_PLANKS);
            c.set(2, 3, 1, Blocks.OAK_PLANKS);
            c.clearBox(2, 1, 3, 2, 2, 3);
            c.set(2, 3, 3, Blocks.BROWN_TERRACOTTA);
            c.set(0, 1, 2, Blocks.TARGET); // iconic archery target!
            c.set(4, 1, 2, Blocks.BARREL);
            c.set(0, 1, 4, Blocks.OAK_FENCE);
            c.set(4, 1, 4, Blocks.OAK_FENCE);
            c.torch(0, 2, 4);
            c.torch(4, 2, 4);
            c.roofRing(0, 0, 4, 4, 3, Blocks.OAK_STAIRS, Blocks.OAK_SLAB);
            c.fill(1, 4, 1, 3, 4, 3, Blocks.BROWN_TERRACOTTA);
            c.slab(2, 5, 2, Blocks.OAK_SLAB, SlabType.BOTTOM);
        } else if (level == 3) {
            // Lv3 (Giant + Wall Breaker): reinforced spruce-and-cobble hall; TNT/shield badge added below
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.SPRUCE_PLANKS);
            c.walls(1, 1, 1, 3, 1, 3, Blocks.COBBLESTONE);
            c.walls(1, 2, 1, 3, 3, 3, Blocks.OAK_PLANKS);
            c.corners(1, 1, 1, 3, 3, 3, Blocks.SPRUCE_LOG);
            c.set(1, 2, 2, Blocks.IRON_BARS);
            c.set(3, 2, 2, Blocks.IRON_BARS);
            c.clearBox(2, 1, 3, 2, 2, 3);
            c.set(2, 3, 3, Blocks.ORANGE_TERRACOTTA);
            c.set(0, 1, 2, Blocks.TARGET);
            c.set(4, 1, 2, Blocks.BARREL);
            c.set(4, 1, 1, Blocks.HAY_BLOCK);
            c.set(1, 1, 4, Blocks.SPRUCE_FENCE);
            c.set(3, 1, 4, Blocks.SPRUCE_FENCE);
            c.lantern(1, 2, 4, false);
            c.torch(3, 2, 4);
            c.roofRing(0, 0, 4, 4, 4, Blocks.SPRUCE_STAIRS, Blocks.SPRUCE_PLANKS);
            c.fill(1, 4, 1, 3, 4, 3, Blocks.BROWN_TERRACOTTA);
            c.fill(1, 5, 1, 3, 5, 3, Blocks.RED_TERRACOTTA);
            c.set(2, 5, 2, Blocks.SPRUCE_PLANKS);
        } else {
            // Lv4+ high-tier hall; per-level trophy below marks Wizard, Barbarian King or Archer Queen
            c.fill(0, 0, 0, 4, 0, 4, Blocks.STONE_BRICKS);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.SPRUCE_PLANKS);
            c.set(2, 0, 4, Blocks.SMOOTH_STONE);
            c.walls(1, 1, 1, 3, 1, 3, Blocks.STONE_BRICKS);
            c.walls(1, 2, 1, 3, 3, 3, Blocks.SMOOTH_STONE);
            c.corners(1, 1, 1, 3, 4, 3, Blocks.SPRUCE_LOG);
            c.corners(0, 1, 0, 4, 1, 4, Blocks.COBBLESTONE_WALL);
            c.set(1, 2, 2, Blocks.IRON_BARS);
            c.set(3, 2, 2, Blocks.IRON_BARS);
            c.clearBox(2, 1, 3, 2, 2, 3);
            c.set(2, 3, 3, Blocks.CHISELED_STONE_BRICKS);
            c.set(0, 1, 2, Blocks.TARGET);
            c.set(4, 1, 2, Blocks.SMITHING_TABLE);
            c.set(1, 1, 4, Blocks.SPRUCE_FENCE);
            c.set(3, 1, 4, Blocks.SPRUCE_FENCE);
            c.lantern(1, 2, 4, false);
            c.lantern(3, 2, 4, false);
            c.roofRing(0, 0, 4, 4, 4, Blocks.SPRUCE_STAIRS, Blocks.STONE_BRICKS);
            c.fill(1, 4, 1, 3, 4, 3, Blocks.BROWN_TERRACOTTA);
            c.roofRing(1, 1, 3, 3, 5, Blocks.BRICK_STAIRS, Blocks.RED_TERRACOTTA);
            c.set(2, 5, 2, Blocks.RED_TERRACOTTA);
            c.set(2, 6, 2, Blocks.STONE_BRICK_WALL);
        }
        addBarracksTroopBadge(c, level);
        return c;
    }

    /** A small front-facing trophy that makes the newly unlocked troop readable at a glance. */
    private static void addBarracksTroopBadge(Canvas canvas, int level) {
        Block pedestal = switch (level) {
            case 1 -> Blocks.OAK_PLANKS;
            case 2 -> Blocks.COBBLESTONE;
            case 3 -> Blocks.STONE_BRICKS;
            case 4 -> Blocks.POLISHED_ANDESITE;
            case 5 -> Blocks.GILDED_BLACKSTONE;
            default -> Blocks.POLISHED_BLACKSTONE_BRICKS;
        };
        Block emblem = switch (level) {
            case 1 -> Blocks.HAY_BLOCK; // Barbarian sparring dummy
            case 2 -> Blocks.TARGET; // Archer target (Goblin loot accents are already nearby)
            case 3 -> Blocks.TNT; // Wall Breaker, paired with the fortified Giant barracks
            case 4 -> Blocks.AMETHYST_BLOCK; // Wizard focus crystal
            case 5 -> Blocks.GOLD_BLOCK; // Barbarian King's crown and armor
            default -> Blocks.PURPLE_GLAZED_TERRACOTTA; // Archer Queen's royal colors
        };
        canvas.set(2, 0, 0, pedestal);
        canvas.set(2, 1, 0, emblem);
        if (level == 3) canvas.set(2, 2, 0, Blocks.IRON_BLOCK); // Giant's heavy shield
        if (level == 4) canvas.set(2, 2, 0, Blocks.ENCHANTING_TABLE);
        if (level == 5) canvas.set(2, 2, 0, Blocks.GOLD_BLOCK);
        if (level == 6) canvas.set(2, 2, 0, Blocks.AMETHYST_BLOCK);
    }

    // =========================================================================
    // 8. ARMY CAMP (5x5, Lv1-3) — iconic open yard & glowing campfire for troops
    // =========================================================================
    private static Canvas buildArmyCamp(int level) {
        Canvas c = new Canvas(5, 5, 5);
        if (level == 1) {
            // Lv1: Open dirt gathering ring, 4 oak fence stakes & warm campfire
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COARSE_DIRT);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.DIRT_PATH);
            c.set(2, 0, 2, Blocks.COBBLESTONE);
            c.corners(0, 1, 0, 4, 1, 4, Blocks.OAK_FENCE);
            c.set(2, 1, 2, Blocks.CAMPFIRE);
        } else if (level == 2) {
            // Lv2: Cobble border accents, oak-log corner posts, torches & log benches
            c.fill(0, 0, 0, 4, 0, 4, Blocks.DIRT_PATH);
            c.corners(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.set(2, 0, 1, Blocks.COBBLESTONE);
            c.set(2, 0, 3, Blocks.COBBLESTONE);
            c.set(1, 0, 2, Blocks.COBBLESTONE);
            c.set(3, 0, 2, Blocks.COBBLESTONE);
            c.set(2, 0, 2, Blocks.COBBLESTONE);
            c.corners(0, 1, 0, 4, 1, 4, Blocks.OAK_LOG);
            c.torch(0, 2, 0);
            c.torch(4, 2, 4);
            c.slab(0, 1, 2, Blocks.OAK_SLAB, SlabType.BOTTOM);
            c.slab(4, 1, 2, Blocks.OAK_SLAB, SlabType.BOTTOM);
            c.set(2, 1, 0, Blocks.BARREL);
            c.set(2, 1, 2, Blocks.CAMPFIRE);
        } else {
            // Lv3: Paved camp rim, spruce corner posts with red-orange flags, hay-boosted campfire
            c.fill(0, 0, 0, 4, 0, 4, Blocks.DIRT_PATH);
            c.walls(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.DIRT_PATH);
            c.set(2, 0, 2, Blocks.HAY_BLOCK); // taller cozy CoC smoke plume!
            c.corners(0, 1, 0, 4, 1, 4, Blocks.SPRUCE_LOG);
            c.set(0, 2, 0, Blocks.SPRUCE_FENCE);
            c.set(4, 2, 0, Blocks.SPRUCE_FENCE);
            c.set(0, 3, 0, Blocks.ORANGE_WOOL);
            c.set(4, 3, 0, Blocks.RED_WOOL);
            c.lantern(0, 2, 4, false);
            c.lantern(4, 2, 4, false);
            c.slab(0, 1, 2, Blocks.SPRUCE_SLAB, SlabType.BOTTOM);
            c.slab(4, 1, 2, Blocks.SPRUCE_SLAB, SlabType.BOTTOM);
            c.set(2, 1, 0, Blocks.BARREL);
            c.set(3, 1, 0, Blocks.CRAFTING_TABLE);
            c.set(2, 1, 2, Blocks.CAMPFIRE);
        }
        return c;
    }

    // =========================================================================
    // 9. LABORATORY (5x5, Lv1-3) — CoC blue & elixir research workshop
    // =========================================================================
    private static Canvas buildLaboratory(int level) {
        Canvas c = new Canvas(5, 8, 5);
        if (level == 1) {
            // Lv1: Modest stone-and-oak alchemist workshop with brewing stand & blue skylight
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.SMOOTH_STONE);
            c.walls(1, 1, 1, 3, 2, 3, Blocks.OAK_PLANKS);
            c.walls(1, 1, 1, 3, 1, 3, Blocks.COBBLESTONE);
            c.corners(1, 1, 1, 3, 2, 3, Blocks.OAK_LOG);
            c.set(1, 2, 2, Blocks.LIGHT_BLUE_STAINED_GLASS);
            c.set(3, 2, 2, Blocks.MAGENTA_STAINED_GLASS);
            c.clearBox(2, 1, 3, 2, 2, 3);
            c.door(2, 1, 3, Blocks.OAK_DOOR, Direction.NORTH);
            c.set(0, 1, 3, Blocks.SMOOTH_STONE);
            c.set(0, 2, 3, Blocks.BREWING_STAND);
            c.torch(4, 1, 3);
            c.roofRing(1, 1, 3, 3, 3, Blocks.COBBLESTONE_STAIRS, Blocks.LIGHT_GRAY_TERRACOTTA);
            c.set(2, 3, 2, Blocks.LIGHT_BLUE_TERRACOTTA);
            c.set(2, 4, 2, Blocks.LIGHT_BLUE_STAINED_GLASS);
        } else if (level == 2) {
            // Lv2: Smooth stone walls, cyan-terracotta dome roof, cauldron & brewing stand
            c.fill(0, 0, 0, 4, 0, 4, Blocks.COBBLESTONE);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.SMOOTH_STONE);
            c.walls(1, 1, 1, 3, 3, 3, Blocks.SMOOTH_STONE);
            c.corners(1, 1, 1, 3, 3, 3, Blocks.SPRUCE_LOG);
            c.set(1, 2, 2, Blocks.LIGHT_BLUE_STAINED_GLASS);
            c.set(3, 2, 2, Blocks.MAGENTA_STAINED_GLASS);
            c.set(2, 2, 1, Blocks.LIGHT_BLUE_STAINED_GLASS);
            c.clearBox(2, 1, 3, 2, 2, 3);
            c.door(2, 1, 3, Blocks.SPRUCE_DOOR, Direction.NORTH);
            c.set(0, 1, 2, Blocks.CAULDRON);
            c.set(4, 1, 2, Blocks.BOOKSHELF);
            c.set(4, 2, 2, Blocks.BREWING_STAND);
            c.set(1, 1, 4, Blocks.SPRUCE_FENCE);
            c.set(3, 1, 4, Blocks.SPRUCE_FENCE);
            c.torch(1, 2, 4);
            c.torch(3, 2, 4);
            c.roofRing(0, 0, 4, 4, 4, Blocks.STONE_BRICK_STAIRS, Blocks.COBBLESTONE_SLAB);
            c.fill(1, 4, 1, 3, 4, 3, Blocks.CYAN_TERRACOTTA);
            c.set(2, 5, 2, Blocks.LIGHT_BLUE_STAINED_GLASS);
            c.slab(1, 5, 2, Blocks.SMOOTH_STONE_SLAB, SlabType.BOTTOM);
            c.slab(3, 5, 2, Blocks.SMOOTH_STONE_SLAB, SlabType.BOTTOM);
        } else {
            // Lv3: Stone-brick terraced lab with blue-and-elixir glass dome (saving prismarine/gold/beacon for Lv4+!)
            c.fill(0, 0, 0, 4, 0, 4, Blocks.STONE_BRICKS);
            c.fill(1, 0, 1, 3, 0, 3, Blocks.POLISHED_ANDESITE);
            c.corners(0, 1, 0, 4, 2, 4, Blocks.COBBLESTONE_WALL);
            c.walls(1, 1, 1, 3, 3, 3, Blocks.STONE_BRICKS);
            c.walls(1, 2, 1, 3, 2, 3, Blocks.SMOOTH_STONE);
            c.corners(1, 1, 1, 3, 4, 3, Blocks.SPRUCE_LOG);
            c.set(1, 2, 2, Blocks.LIGHT_BLUE_STAINED_GLASS);
            c.set(3, 2, 2, Blocks.MAGENTA_STAINED_GLASS);
            c.set(2, 2, 1, Blocks.MAGENTA_STAINED_GLASS);
            c.clearBox(2, 1, 3, 2, 2, 3);
            c.door(2, 1, 3, Blocks.SPRUCE_DOOR, Direction.NORTH);
            c.set(2, 3, 3, Blocks.LIGHT_BLUE_TERRACOTTA);
            c.set(0, 1, 2, Blocks.CAULDRON);
            c.set(4, 1, 2, Blocks.BOOKSHELF);
            c.set(4, 2, 2, Blocks.BREWING_STAND);
            c.set(0, 1, 3, Blocks.LECTERN);
            c.lantern(0, 3, 0, false);
            c.lantern(4, 3, 4, false);
            c.roofRing(0, 0, 4, 4, 4, Blocks.STONE_BRICK_STAIRS, Blocks.STONE_BRICKS);
            c.fill(1, 4, 1, 3, 4, 3, Blocks.LIGHT_BLUE_TERRACOTTA);
            c.walls(1, 5, 1, 3, 5, 3, Blocks.LIGHT_BLUE_STAINED_GLASS);
            c.corners(1, 5, 1, 3, 5, 3, Blocks.CYAN_TERRACOTTA);
            c.set(2, 5, 2, Blocks.MAGENTA_CONCRETE);
            c.set(2, 6, 2, Blocks.MAGENTA_STAINED_GLASS);
        }
        return c;
    }

    // =========================================================================
    // 10. WALL (1x1, Lv1-3) — true CoC early walls (wood -> cobble -> stone brick)
    // =========================================================================
    private static Canvas buildWall(int level) {
        Canvas c = new Canvas(1, 4, 1);
        if (level == 1) {
            // Lv1: Wooden palisade fence
            c.set(0, 0, 0, Blocks.COARSE_DIRT);
            c.set(0, 1, 0, Blocks.OAK_FENCE);
            c.set(0, 2, 0, Blocks.OAK_FENCE);
        } else if (level == 2) {
            // Lv2: Rough cobblestone wall
            c.set(0, 0, 0, Blocks.COBBLESTONE);
            c.set(0, 1, 0, Blocks.COBBLESTONE);
            c.set(0, 2, 0, Blocks.COBBLESTONE_WALL);
        } else {
            // Lv3: Neat stone-brick wall (reserving iron/gold/crystal/deepslate/blackstone for Lv4+!)
            c.set(0, 0, 0, Blocks.STONE_BRICKS);
            c.set(0, 1, 0, Blocks.STONE_BRICKS);
            c.set(0, 2, 0, Blocks.STONE_BRICK_WALL);
        }
        return c;
    }

    // =========================================================================
    // 11. CANNON (3x3, Lv1-3) — compact wooden/stone carriage & barrel
    // =========================================================================
    private static Canvas buildCannon(int level) {
        Canvas c = new Canvas(3, 4, 3);
        BlockState muzzle = Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.SOUTH);
        if (level == 1) {
            // Lv1: Tiny starter wooden stand & short stone barrel
            c.fill(0, 0, 0, 2, 0, 2, Blocks.COARSE_DIRT);
            c.set(1, 0, 1, Blocks.COBBLESTONE);
            c.set(1, 1, 1, Blocks.OAK_PLANKS);
            c.slab(0, 1, 1, Blocks.OAK_SLAB, SlabType.BOTTOM);
            c.slab(2, 1, 1, Blocks.OAK_SLAB, SlabType.BOTTOM);
            c.set(1, 2, 1, Blocks.COBBLESTONE);
            c.set(1, 2, 2, muzzle);
        } else if (level == 2) {
            // Lv2: Cobble pad, oak-log wheels & longer andesite barrel
            c.fill(0, 0, 0, 2, 0, 2, Blocks.COBBLESTONE);
            c.set(0, 1, 1, Blocks.OAK_LOG);
            c.set(2, 1, 1, Blocks.OAK_LOG);
            c.set(1, 1, 1, Blocks.OAK_PLANKS);
            c.slab(1, 1, 0, Blocks.OAK_SLAB, SlabType.BOTTOM);
            c.set(1, 2, 0, Blocks.ANDESITE);
            c.set(1, 2, 1, Blocks.POLISHED_ANDESITE);
            c.set(1, 2, 2, muzzle);
        } else {
            // Lv3: Corner cobble pegs, spruce wheels & darker polished stone barrel (saving iron/gold/obsidian!)
            c.fill(0, 0, 0, 2, 0, 2, Blocks.COBBLESTONE);
            c.corners(0, 1, 0, 2, 1, 2, Blocks.COBBLESTONE_WALL);
            c.set(0, 1, 1, Blocks.SPRUCE_LOG);
            c.set(2, 1, 1, Blocks.SPRUCE_LOG);
            c.set(1, 1, 1, Blocks.SPRUCE_PLANKS);
            c.slab(1, 1, 0, Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM);
            c.slab(1, 1, 2, Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM);
            c.set(1, 2, 0, Blocks.POLISHED_ANDESITE);
            c.set(1, 2, 1, Blocks.GRAY_CONCRETE);
            c.set(1, 2, 2, muzzle);
        }
        return c;
    }

    // =========================================================================
    // 12. ARCHER TOWER (3x3, Lv1-3) — CoC wooden stilt watchtower
    //     (Keep DefenseService.getArcherPerch synced: Lv1=4.06, Lv2=4.06, Lv3=5.06)
    // =========================================================================
    private static Canvas buildArcherTower(int level) {
        Canvas c = new Canvas(3, 7, 3);
        if (level == 1) {
            // Lv1: Humble thin oak-fence stilts & low oak deck
            c.fill(0, 0, 0, 2, 0, 2, Blocks.COARSE_DIRT);
            c.corners(0, 0, 0, 2, 0, 2, Blocks.COBBLESTONE);
            c.corners(0, 1, 0, 2, 2, 2, Blocks.OAK_FENCE);
            c.fill(0, 3, 0, 2, 3, 2, Blocks.OAK_PLANKS);
            c.walls(0, 4, 0, 2, 4, 2, Blocks.OAK_FENCE);
            c.set(1, 4, 1, Blocks.GREEN_CARPET);
        } else if (level == 2) {
            // Lv2: Sturdy oak-log corner posts, cobble pad & center brace
            c.fill(0, 0, 0, 2, 0, 2, Blocks.COBBLESTONE);
            c.corners(0, 1, 0, 2, 2, 2, Blocks.OAK_LOG);
            c.set(1, 1, 1, Blocks.OAK_FENCE);
            c.set(1, 2, 1, Blocks.OAK_FENCE);
            c.fill(0, 3, 0, 2, 3, 2, Blocks.OAK_PLANKS);
            c.walls(0, 4, 0, 2, 4, 2, Blocks.OAK_FENCE);
            c.corners(0, 4, 0, 2, 4, 2, Blocks.OAK_LOG);
            c.set(1, 4, 1, Blocks.GREEN_CARPET);
            c.torch(0, 5, 0);
        } else {
            // Lv3: Taller spruce timber tower with cobble footings & lime carpet deck
            c.fill(0, 0, 0, 2, 0, 2, Blocks.COBBLESTONE);
            c.corners(0, 1, 0, 2, 1, 2, Blocks.COBBLESTONE);
            c.corners(0, 2, 0, 2, 3, 2, Blocks.SPRUCE_LOG);
            c.walls(0, 1, 0, 2, 1, 2, Blocks.OAK_PLANKS);
            c.corners(0, 1, 0, 2, 1, 2, Blocks.COBBLESTONE);
            c.set(1, 2, 1, Blocks.SPRUCE_FENCE);
            c.set(1, 3, 1, Blocks.SPRUCE_FENCE);
            c.fill(0, 4, 0, 2, 4, 2, Blocks.SPRUCE_PLANKS);
            c.walls(0, 5, 0, 2, 5, 2, Blocks.SPRUCE_FENCE);
            c.corners(0, 5, 0, 2, 5, 2, Blocks.SPRUCE_LOG);
            c.set(1, 5, 1, Blocks.LIME_CARPET);
            c.torch(0, 6, 0);
            c.torch(2, 6, 2);
        }
        return c;
    }

    // =========================================================================
    // 13. WIZARD TOWER (3x3, Lv1-3) — CoC carved rock pillar with arcane orb
    // =========================================================================
    private static Canvas buildWizardTower(int level) {
        Canvas c = new Canvas(3, 7, 3);
        if (level == 1) {
            // Lv1: Rough cobblestone pillar with simple purple stained-glass focus
            c.fill(0, 0, 0, 2, 0, 2, Blocks.COBBLESTONE);
            c.walls(0, 1, 0, 2, 2, 2, Blocks.COBBLESTONE);
            c.fill(0, 3, 0, 2, 3, 2, Blocks.COBBLESTONE);
            c.corners(0, 1, 0, 2, 3, 2, Blocks.COBBLESTONE_WALL);
            c.set(1, 1, 1, Blocks.STONE);
            c.set(1, 2, 1, Blocks.PURPLE_WOOL);
            c.set(1, 3, 1, Blocks.COBBLESTONE);
            c.set(1, 4, 1, Blocks.PURPLE_STAINED_GLASS);
        } else if (level == 2) {
            // Lv2: Smoother stone pillar, cobble-wall corners, magenta focus & torch
            c.fill(0, 0, 0, 2, 0, 2, Blocks.COBBLESTONE);
            c.walls(0, 1, 0, 2, 3, 2, Blocks.STONE);
            c.corners(0, 1, 0, 2, 3, 2, Blocks.COBBLESTONE_WALL);
            c.set(1, 1, 1, Blocks.STONE);
            c.set(1, 2, 1, Blocks.PURPLE_STAINED_GLASS);
            c.set(1, 3, 1, Blocks.STONE);
            c.fill(0, 4, 0, 2, 4, 2, Blocks.STONE_BRICKS);
            c.corners(0, 4, 0, 2, 4, 2, Blocks.COBBLESTONE_WALL);
            c.set(1, 4, 1, Blocks.PURPLE_TERRACOTTA);
            c.set(1, 5, 1, Blocks.MAGENTA_STAINED_GLASS);
            c.torch(0, 5, 2);
        } else {
            // Lv3: Stone-brick arcane tower with side slits & single small amethyst crystal tip
            c.fill(0, 0, 0, 2, 0, 2, Blocks.STONE_BRICKS);
            c.walls(0, 1, 0, 2, 3, 2, Blocks.STONE_BRICKS);
            c.corners(0, 1, 0, 2, 4, 2, Blocks.STONE_BRICK_WALL);
            c.set(1, 2, 0, Blocks.PURPLE_STAINED_GLASS);
            c.set(1, 2, 2, Blocks.PURPLE_STAINED_GLASS);
            c.set(0, 2, 1, Blocks.PURPLE_STAINED_GLASS);
            c.set(2, 2, 1, Blocks.PURPLE_STAINED_GLASS);
            c.set(1, 2, 1, Blocks.PURPLE_TERRACOTTA);
            c.fill(0, 4, 0, 2, 4, 2, Blocks.STONE_BRICKS);
            c.set(1, 4, 1, Blocks.PURPLE_TERRACOTTA);
            c.set(1, 5, 1, Blocks.AMETHYST_CLUSTER);
            c.lantern(0, 5, 2, false);
        }
        return c;
    }

    // =========================================================================
    // 14. MORTAR (3x3, Lv1-3) — CoC heavy stone bowl & upward-facing iron tube
    // =========================================================================
    private static Canvas buildAirDefense(int level) {
        Canvas c = new Canvas(3, 7, 3);
        Block base = level >= 3 ? Blocks.CUT_COPPER : Blocks.STONE_BRICKS;
        for (int x = 0; x < 3; x++) {
            for (int z = 0; z < 3; z++) c.set(x, 0, z, base);
        }
        c.set(0, 1, 0, Blocks.IRON_BLOCK);
        c.set(2, 1, 0, Blocks.IRON_BLOCK);
        c.set(0, 1, 2, Blocks.IRON_BLOCK);
        c.set(2, 1, 2, Blocks.IRON_BLOCK);
        for (int y = 1; y <= 3; y++) c.set(1, y, 1, y == 3 ? Blocks.AMETHYST_BLOCK : Blocks.COPPER_BLOCK);
        c.set(1, 4, 1, Blocks.LIGHTNING_ROD);
        c.set(1, 5, 1, Blocks.LIGHTNING_ROD);
        c.set(0, 2, 1, Blocks.LIGHTNING_ROD);
        c.set(2, 2, 1, Blocks.LIGHTNING_ROD);
        return c;
    }

    // A compact CoC-style Air Sweeper: raised turntable, framed fan housing, and a directional nozzle.
    private static Canvas buildAirSweeper(int level) {
        Canvas c = new Canvas(3, 6, 3);
        Block base = level >= 3 ? Blocks.POLISHED_ANDESITE : (level == 2 ? Blocks.COBBLESTONE : Blocks.COARSE_DIRT);
        c.fill(0, 0, 0, 2, 0, 2, base);
        Block trim = level >= 3 ? Blocks.CUT_COPPER : (level == 2 ? Blocks.IRON_BLOCK : Blocks.COPPER_BLOCK);
        c.set(0, 0, 0, trim);
        c.set(2, 0, 0, trim);
        c.set(0, 0, 2, trim);
        c.set(2, 0, 2, trim);

        // Swivel pedestal and reinforced rear housing.
        c.set(1, 1, 1, level >= 3 ? Blocks.COPPER_BLOCK : Blocks.IRON_BLOCK);
        c.set(1, 2, 1, Blocks.POLISHED_ANDESITE);
        c.set(0, 1, 0, Blocks.IRON_BARS);
        c.set(2, 1, 0, Blocks.IRON_BARS);
        c.set(0, 2, 0, Blocks.CHAIN);
        c.set(2, 2, 0, Blocks.CHAIN);
        c.set(1, 2, 0, level >= 2 ? Blocks.COPPER_BLOCK : Blocks.OAK_PLANKS);

        // The front faces south at rotation zero; rotating the square blueprint turns the whole fan.
        c.set(0, 2, 2, level >= 3 ? Blocks.CUT_COPPER : Blocks.IRON_BLOCK);
        c.set(2, 2, 2, level >= 3 ? Blocks.CUT_COPPER : Blocks.IRON_BLOCK);
        c.set(0, 3, 2, Blocks.IRON_BARS);
        c.set(2, 3, 2, Blocks.IRON_BARS);
        c.set(1, 3, 1, level >= 2 ? Blocks.COPPER_BLOCK : Blocks.IRON_BLOCK);
        c.set(1, 3, 2, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.SOUTH));
        c.set(1, 4, 2, level >= 3 ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.CYAN_STAINED_GLASS);
        c.set(0, 4, 1, Blocks.COPPER_TRAPDOOR);
        c.set(2, 4, 1, Blocks.COPPER_TRAPDOOR);
        c.set(1, 4, 0, level >= 2 ? Blocks.LIGHTNING_ROD : Blocks.IRON_BARS);
        if (level >= 2) {
            c.set(0, 3, 1, Blocks.COPPER_BLOCK);
            c.set(2, 3, 1, Blocks.COPPER_BLOCK);
        }
        if (level >= 3) {
            c.set(1, 5, 2, Blocks.LIGHTNING_ROD);
            c.set(1, 1, 0, Blocks.CUT_COPPER);
            c.set(1, 1, 2, Blocks.CUT_COPPER);
        }
        return c;
    }

    private static Canvas buildMine() {
        Canvas c = new Canvas(1, 2, 1);
        c.set(0, 0, 0, Blocks.TNT);
        c.set(0, 1, 0, Blocks.STONE_PRESSURE_PLATE);
        return c;
    }

    private static Canvas buildMortar(int level) {
        Canvas c = new Canvas(3, 5, 3);
        if (level == 1) {
            // Lv1: Coarse dirt & cobble cross base, timber braces & open iron cauldron barrel
            c.fill(0, 0, 0, 2, 0, 2, Blocks.COARSE_DIRT);
            c.set(1, 0, 1, Blocks.COBBLESTONE);
            c.set(1, 0, 0, Blocks.COBBLESTONE);
            c.set(1, 0, 2, Blocks.COBBLESTONE);
            c.set(0, 0, 1, Blocks.COBBLESTONE);
            c.set(2, 0, 1, Blocks.COBBLESTONE);
            c.slab(1, 1, 0, Blocks.OAK_SLAB, SlabType.BOTTOM);
            c.slab(1, 1, 2, Blocks.OAK_SLAB, SlabType.BOTTOM);
            c.slab(0, 1, 1, Blocks.OAK_SLAB, SlabType.BOTTOM);
            c.slab(2, 1, 1, Blocks.OAK_SLAB, SlabType.BOTTOM);
            c.set(1, 1, 1, Blocks.COBBLESTONE);
            c.set(1, 2, 1, Blocks.CAULDRON);
        } else if (level == 2) {
            // Lv2: Full cobble pad, round sloped oak/cobble cradle & stone-brick barrel with cauldron muzzle
            c.fill(0, 0, 0, 2, 0, 2, Blocks.COBBLESTONE);
            c.slab(0, 1, 0, Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM);
            c.slab(2, 1, 0, Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM);
            c.slab(0, 1, 2, Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM);
            c.slab(2, 1, 2, Blocks.COBBLESTONE_SLAB, SlabType.BOTTOM);
            c.stairs(1, 1, 0, Blocks.OAK_STAIRS, Direction.SOUTH);
            c.stairs(1, 1, 2, Blocks.OAK_STAIRS, Direction.NORTH);
            c.stairs(0, 1, 1, Blocks.OAK_STAIRS, Direction.EAST);
            c.stairs(2, 1, 1, Blocks.OAK_STAIRS, Direction.WEST);
            c.set(1, 1, 1, Blocks.STONE_BRICKS);
            c.set(1, 2, 1, Blocks.CAULDRON);
        } else {
            // Lv3: Reinforced masonry cradle, corner cobble walls, taller barrel & heavy cauldron mouth
            c.fill(0, 0, 0, 2, 0, 2, Blocks.STONE_BRICKS);
            c.corners(0, 1, 0, 2, 1, 2, Blocks.COBBLESTONE_WALL);
            c.stairs(1, 1, 0, Blocks.STONE_BRICK_STAIRS, Direction.SOUTH);
            c.stairs(1, 1, 2, Blocks.STONE_BRICK_STAIRS, Direction.NORTH);
            c.stairs(0, 1, 1, Blocks.STONE_BRICK_STAIRS, Direction.EAST);
            c.stairs(2, 1, 1, Blocks.STONE_BRICK_STAIRS, Direction.WEST);
            c.set(1, 1, 1, Blocks.STONE_BRICKS);
            c.set(1, 2, 1, Blocks.GRAY_CONCRETE);
            c.set(1, 3, 1, Blocks.CAULDRON);
            c.torch(0, 2, 0);
        }
        return c;
    }
}
