package com.zottaks.clashcraft.battle;

import com.zottaks.clashcraft.building.BuildingBuilder;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.entity.ArcherGarrisonEntity;
import com.zottaks.clashcraft.entity.WizardGarrisonEntity;
import com.zottaks.clashcraft.registry.ModEntities;
import com.zottaks.clashcraft.village.VillageTerritory;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.UUID;

/**
 * Generates randomized Clash of Clans-style temporary enemy bases inside the flat battlefield
 * dimension (or an isolated fallback platform for legacy worlds) and cleans them up after the raid.
 */
public final class EnemyBaseGenerator {
    private static final int FAST_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int CHUNK_RADIUS = 3;

    private EnemyBaseGenerator() {
    }

    public static void setArenaChunksForced(ServerLevel level, int centerX, int centerZ, boolean forced) {
        int ccx = centerX >> 4;
        int ccz = centerZ >> 4;
        for (int ox = -CHUNK_RADIUS; ox <= CHUNK_RADIUS; ox++) {
            for (int oz = -CHUNK_RADIUS; oz <= CHUNK_RADIUS; oz++) {
                level.setChunkForced(ccx + ox, ccz + oz, forced);
            }
        }
    }

    public static void generate(ServerLevel level, BattleSession session, int enemyThLevel, long seed) {
        Random rng = new Random(seed);
        int cx = session.arenaCenterX;
        int cy = session.arenaGroundY;
        int cz = session.arenaCenterZ;
        BlockPos thOrigin = session.arenaThOrigin;

        setArenaChunksForced(level, cx, cz, true);

        // Ensure chunks are loaded before block placement
        int ccx = cx >> 4;
        int ccz = cz >> 4;
        for (int ox = -CHUNK_RADIUS; ox <= CHUNK_RADIUS; ox++) {
            for (int oz = -CHUNK_RADIUS; oz <= CHUNK_RADIUS; oz++) {
                level.getChunk(ccx + ox, ccz + oz);
            }
        }

        // Remove any lingering non-player entities inside the arena
        discardArenaEntities(level, cx, cy, cz);

        // Build solid flat floor + Clash of Clans meadow, border, and pine forest ring
        VillageTerritory.terraformAroundTownHall(level, thOrigin, null);

        int rot = rng.nextInt(4);
        int style = rng.nextInt(3); // 0 = compact square, 1 = cross fortress, 2 = scattered village

        List<BattleBuilding> placed = new ArrayList<>();

        // 1. Place enemy Town Hall at center (slight offset for style 2)
        int thOffX = (style == 2) ? (rng.nextInt(3) - 1) * 2 : 0;
        int thOffZ = (style == 2) ? (rng.nextInt(3) - 1) * 2 : 0;
        BlockPos actualTh = thOrigin.offset(thOffX, 0, thOffZ);
        BattleBuilding th = createBuilding(BuildingType.TOWN_HALL, enemyThLevel, actualTh);
        placed.add(th);

        // 2. Build core (defenses + storages) & outer (collectors + army + huts) lists
        List<BuildingType> core = new ArrayList<>();
        List<BuildingType> outer = new ArrayList<>();

        int cannons = Math.min(BuildingType.CANNON.getMaxCount(enemyThLevel), enemyThLevel == 1 ? 1 + rng.nextInt(2) : enemyThLevel + rng.nextInt(2));
        int archers = Math.min(BuildingType.ARCHER_TOWER.getMaxCount(enemyThLevel), enemyThLevel == 1 ? 1 : enemyThLevel - rng.nextInt(2));
        int wizards = enemyThLevel >= 2 ? Math.min(BuildingType.WIZARD_TOWER.getMaxCount(enemyThLevel), enemyThLevel == 2 ? 1 : 1 + rng.nextInt(2)) : 0;
        int mortars = enemyThLevel >= 2 ? Math.min(BuildingType.MORTAR.getMaxCount(enemyThLevel), enemyThLevel == 2 ? 1 : 1 + rng.nextInt(2)) : 0;
        int sweepers = enemyThLevel >= 2 ? BuildingType.AIR_SWEEPER.getMaxCount(enemyThLevel) : 0;
        int goldStor = BuildingType.GOLD_STORAGE.getMaxCount(enemyThLevel);
        int elixStor = BuildingType.ELIXIR_STORAGE.getMaxCount(enemyThLevel);

        for (int i = 0; i < cannons; i++) core.add(BuildingType.CANNON);
        for (int i = 0; i < archers; i++) core.add(BuildingType.ARCHER_TOWER);
        for (int i = 0; i < wizards; i++) core.add(BuildingType.WIZARD_TOWER);
        for (int i = 0; i < sweepers; i++) core.add(BuildingType.AIR_SWEEPER);
        for (int i = 0; i < goldStor; i++) core.add(BuildingType.GOLD_STORAGE);
        for (int i = 0; i < elixStor; i++) core.add(BuildingType.ELIXIR_STORAGE);
        Collections.shuffle(core, rng);
        // Place Mortars first so they sit near the heart of the enemy base like in Clash of Clans
        for (int i = 0; i < mortars; i++) core.add(0, BuildingType.MORTAR);

        int mines = Math.min(BuildingType.GOLD_MINE.getMaxCount(enemyThLevel), enemyThLevel);
        int colls = Math.min(BuildingType.ELIXIR_COLLECTOR.getMaxCount(enemyThLevel), enemyThLevel);
        int barracks = Math.min(BuildingType.BARRACKS.getMaxCount(enemyThLevel), enemyThLevel == 1 ? 1 : 1 + rng.nextInt(2));
        int camps = Math.min(BuildingType.ARMY_CAMP.getMaxCount(enemyThLevel), enemyThLevel == 1 ? 1 : enemyThLevel - rng.nextInt(2));
        int huts = 1 + rng.nextInt(Math.min(3, BuildingType.BUILDER_HUT.getMaxCount(enemyThLevel)));

        for (int i = 0; i < mines; i++) outer.add(BuildingType.GOLD_MINE);
        for (int i = 0; i < colls; i++) outer.add(BuildingType.ELIXIR_COLLECTOR);
        for (int i = 0; i < barracks; i++) outer.add(BuildingType.BARRACKS);
        for (int i = 0; i < camps; i++) outer.add(BuildingType.ARMY_CAMP);
        if (enemyThLevel >= 2 && rng.nextBoolean()) outer.add(BuildingType.LABORATORY);
        for (int i = 0; i < huts; i++) outer.add(BuildingType.BUILDER_HUT);
        Collections.shuffle(outer, rng);

        // Candidate core offsets (rotated around center)
        int[][] coreSlots = (style == 1)
                ? new int[][]{{0, -9}, {9, 0}, {0, 9}, {-9, 0}, {-8, -8}, {8, -8}, {8, 8}, {-8, 8}, {0, -14}, {14, 0}, {0, 14}, {-14, 0}}
                : new int[][]{{-7, -7}, {7, -7}, {7, 7}, {-7, 7}, {0, -9}, {9, 0}, {0, 9}, {-9, 0}, {-10, -2}, {10, 2}, {-2, 10}, {2, -10}};

        int slotIdx = 0;
        for (BuildingType bt : core) {
            boolean ok = false;
            int lv = pickBuildingLevel(bt, enemyThLevel, rng);
            while (slotIdx < coreSlots.length) {
                int[] off = rotate(coreSlots[slotIdx][0], coreSlots[slotIdx][1], rot);
                slotIdx++;
                int ox = cx + off[0] - bt.getSizeX() / 2 + rng.nextInt(3) - 1;
                int oz = cz + off[1] - bt.getSizeZ() / 2 + rng.nextInt(3) - 1;
                BlockPos pos = new BlockPos(ox, cy, oz);
                if (canPlaceNonWall(placed, pos, bt, cx, cz, BuildingInstance.MIN_BUILDING_SPACING)) {
                    placed.add(createBuilding(bt, lv, pos));
                    ok = true;
                    break;
                }
            }
            if (!ok) {
                placeRandomRing(placed, bt, lv, cx, cy, cz, 6, 15, BuildingInstance.MIN_BUILDING_SPACING, rng);
            }
        }

        // 3. Protective wall perimeter enclosing the core (with small gaps for style variety)
        int wallRadius = (enemyThLevel == 1) ? 10 : (enemyThLevel == 2 ? 12 : 14);
        int maxWalls = BuildingType.WALL.getMaxCount(enemyThLevel);
        int wallBudget = Math.min(maxWalls, 18 + enemyThLevel * 18);
        int wallCount = 0;
        List<BlockPos> wallCandidates = new ArrayList<>();
        for (int i = -wallRadius; i <= wallRadius; i++) {
            // Skip tiny scenic gaps on scattered/low-level bases
            if (style == 2 && Math.abs(i) <= 1) continue;
            wallCandidates.add(new BlockPos(cx + i, cy, cz - wallRadius));
            wallCandidates.add(new BlockPos(cx + i, cy, cz + wallRadius));
            if (i > -wallRadius && i < wallRadius) {
                wallCandidates.add(new BlockPos(cx - wallRadius, cy, cz + i));
                wallCandidates.add(new BlockPos(cx + wallRadius, cy, cz + i));
            }
        }
        // Keep a contiguous-looking wall when rotating; if over budget, prefer cardinal segments
        for (BlockPos wp : wallCandidates) {
            if (wallCount >= wallBudget) break;
            if (canPlaceWall(placed, wp, cx, cz)) {
                int wlv = Math.max(1, Math.min(BuildingType.WALL.getMaxLevel(), enemyThLevel - (rng.nextInt(3) == 0 ? 1 : 0)));
                placed.add(createBuilding(BuildingType.WALL, wlv, wp));
                wallCount++;
            }
        }

        // 4. Outer trash/resource/army buildings (outside walls, leaving wide margin for troop deployment!)
        for (BuildingType bt : outer) {
            int lv = pickBuildingLevel(bt, enemyThLevel, rng);
            if (bt == BuildingType.BUILDER_HUT && rng.nextInt(3) == 0) {
                // Classic Clash of Clans corner builder hut!
                int sx = rng.nextBoolean() ? -22 : 20;
                int sz = rng.nextBoolean() ? -22 : 20;
                BlockPos corner = new BlockPos(cx + sx, cy, cz + sz);
                if (canPlaceNonWall(placed, corner, bt, cx, cz, BuildingInstance.MIN_BUILDING_SPACING)) {
                    placed.add(createBuilding(bt, lv, corner));
                    continue;
                }
            }
            if (!placeRandomRing(placed, bt, lv, cx, cy, cz, wallRadius + 2, 22, BuildingInstance.MIN_BUILDING_SPACING, rng)) {
                placeRandomRing(placed, bt, lv, cx, cy, cz, 8, 23, BuildingInstance.MIN_BUILDING_SPACING, rng);
            }
        }

        // 5. Distribute juicy loot across TH, storages, and collectors
        int totalGold = switch (enemyThLevel) {
            case 1 -> 450 + rng.nextInt(400);
            case 2 -> 1050 + rng.nextInt(1050);
            default -> 2200 + rng.nextInt(2000);
        };
        int totalElixir = switch (enemyThLevel) {
            case 1 -> 450 + rng.nextInt(400);
            case 2 -> 1050 + rng.nextInt(1050);
            default -> 2200 + rng.nextInt(2000);
        };
        distributeLoot(placed, th, totalGold, totalElixir);

        // 6. Realize every building in the world + spawn garrison archers on enemy Archer Towers
        for (BattleBuilding b : placed) {
            if (b.getType() == BuildingType.AIR_SWEEPER) b.setRotation(rot);
            BuildingBuilder.placeBlueprintDirect(level, b.getOrigin(), b.getType(), b.getLevel(), b.getRotation());
            if (b.getType() == BuildingType.ARCHER_TOWER) {
                spawnEnemyArcher(level, b);
            } else if (b.getType() == BuildingType.WIZARD_TOWER) {
                spawnEnemyWizard(level, b);
            }
        }

        session.buildings.clear();
        session.buildings.addAll(placed);
        session.totalGoldAvailable = placed.stream().mapToInt(BattleBuilding::getTotalGoldLoot).sum();
        session.totalElixirAvailable = placed.stream().mapToInt(BattleBuilding::getTotalElixirLoot).sum();
        session.recomputeTotalsAndProgress();
    }

    public static void clearArena(ServerLevel level, int centerX, int groundY, int centerZ, boolean fallbackArena, boolean releaseChunks) {
        discardArenaEntities(level, centerX, groundY, centerZ);
        int half = VillageTerritory.BORDER_HALF + 1;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        int topY = Math.min(level.getMaxBuildHeight() - 1, groundY + 18);
        int minY = Math.max(level.getMinBuildHeight() + 1, groundY - 6);

        for (int dx = -half; dx <= half; dx++) {
            for (int dz = -half; dz <= half; dz++) {
                int x = centerX + dx;
                int z = centerZ + dz;
                if (!level.hasChunk(x >> 4, z >> 4)) continue;
                for (int y = minY; y <= topY; y++) {
                    pos.set(x, y, z);
                    BlockState target;
                    if (fallbackArena || y > groundY) {
                        target = air;
                    } else if (y == groundY) {
                        target = grass;
                    } else {
                        target = dirt;
                    }
                    BlockState cur = level.getBlockState(pos);
                    if (cur != target) {
                        level.removeBlockEntity(pos);
                        level.setBlock(pos.immutable(), target, FAST_FLAGS);
                    }
                }
            }
        }
        if (releaseChunks) {
            setArenaChunksForced(level, centerX, centerZ, false);
        }
    }

    public static void discardArenaEntities(ServerLevel level, int centerX, int groundY, int centerZ) {
        int r = VillageTerritory.BORDER_HALF + 20;
        AABB box = new AABB(centerX - r, groundY - 12, centerZ - r, centerX + r, groundY + 40, centerZ + r);
        for (Entity e : level.getEntities((Entity) null, box, ent -> !(ent instanceof Player))) {
            e.discard();
        }
    }

    private static void spawnEnemyArcher(ServerLevel level, BattleBuilding tower) {
        double yOff = (tower.getLevel() <= 2) ? 4.06 : 5.06;
        Vec3 perch = new Vec3(tower.getOrigin().getX() + 1.5, tower.getOrigin().getY() + yOff, tower.getOrigin().getZ() + 1.5);
        ArcherGarrisonEntity archer = ModEntities.ARCHER.get().create(level);
        if (archer != null) {
            archer.bindToBattleTower(tower.getId(), perch);
            level.addFreshEntity(archer);
        }
    }

    private static void spawnEnemyWizard(ServerLevel level, BattleBuilding tower) {
        Vec3 perch = new Vec3(tower.getOrigin().getX() + 1.5,
                tower.getOrigin().getY() + Math.max(4.8, tower.getHeight() - 0.9),
                tower.getOrigin().getZ() + 1.5);
        WizardGarrisonEntity mage = ModEntities.WIZARD_GARRISON.get().create(level);
        if (mage != null) {
            mage.bindToBattleTower(tower.getId(), perch);
            level.addFreshEntity(mage);
        }
    }

    private static BattleBuilding createBuilding(BuildingType type, int level, BlockPos origin) {
        return new BattleBuilding(UUID.randomUUID(), type, level, origin, BattleBuilding.getDefaultMaxHp(type, level));
    }

    private static int pickBuildingLevel(BuildingType type, int enemyThLevel, Random rng) {
        if (!type.isUpgradeable()) return 1;
        int maxAllowed = 1;
        for (int lv = 2; lv <= type.getMaxLevel(); lv++) {
            if (type.getStats(lv).requiredTownHallLevel() <= enemyThLevel) {
                maxAllowed = lv;
            }
        }
        return Math.max(1, maxAllowed - (rng.nextInt(3) == 0 ? 1 : 0));
    }

    private static boolean canPlaceNonWall(List<BattleBuilding> placed, BlockPos origin, BuildingType type, int cx, int cz, int margin) {
        int limit = VillageTerritory.BUILD_HALF - 3;
        if (origin.getX() < cx - limit || origin.getX() + type.getSizeX() - 1 > cx + limit
                || origin.getZ() < cz - limit || origin.getZ() + type.getSizeZ() - 1 > cz + limit) {
            return false;
        }
        for (BattleBuilding b : placed) {
            int m = margin;
            if (b.overlapsFootprint(origin, type.getSizeX(), type.getSizeZ(), m)) {
                return false;
            }
        }
        return true;
    }

    private static boolean canPlaceWall(List<BattleBuilding> placed, BlockPos origin, int cx, int cz) {
        int limit = VillageTerritory.BUILD_HALF - 4;
        if (origin.getX() < cx - limit || origin.getX() > cx + limit
                || origin.getZ() < cz - limit || origin.getZ() > cz + limit) {
            return false;
        }
        for (BattleBuilding b : placed) {
            int m = b.getType().isWall() ? 0 : BuildingInstance.MIN_BUILDING_SPACING;
            if (b.overlapsFootprint(origin, 1, 1, m)) {
                return false;
            }
        }
        return true;
    }

    private static boolean placeRandomRing(List<BattleBuilding> placed, BuildingType bt, int lv,
                                           int cx, int cy, int cz, int minR, int maxR, int margin, Random rng) {
        for (int attempt = 0; attempt < 90; attempt++) {
            double angle = rng.nextDouble() * Math.PI * 2.0;
            double rad = minR + rng.nextDouble() * Math.max(1, maxR - minR);
            int ox = cx + (int) Math.round(Math.cos(angle) * rad) - bt.getSizeX() / 2;
            int oz = cz + (int) Math.round(Math.sin(angle) * rad) - bt.getSizeZ() / 2;
            BlockPos pos = new BlockPos(ox, cy, oz);
            if (canPlaceNonWall(placed, pos, bt, cx, cz, margin)) {
                placed.add(createBuilding(bt, lv, pos));
                return true;
            }
        }
        return false;
    }

    private static int[] rotate(int x, int z, int rot) {
        return switch (rot & 3) {
            case 1 -> new int[]{-z, x};
            case 2 -> new int[]{-x, -z};
            case 3 -> new int[]{z, -x};
            default -> new int[]{x, z};
        };
    }

    private static void distributeLoot(List<BattleBuilding> placed, BattleBuilding th, int totalGold, int totalElixir) {
        int thGold = (int) Math.round(totalGold * 0.22);
        int thElix = (int) Math.round(totalElixir * 0.22);
        th.setLoot(thGold, thElix);

        List<BattleBuilding> gStor = new ArrayList<>();
        List<BattleBuilding> gMine = new ArrayList<>();
        List<BattleBuilding> eStor = new ArrayList<>();
        List<BattleBuilding> eColl = new ArrayList<>();
        for (BattleBuilding b : placed) {
            switch (b.getType()) {
                case GOLD_STORAGE -> gStor.add(b);
                case GOLD_MINE -> gMine.add(b);
                case ELIXIR_STORAGE -> eStor.add(b);
                case ELIXIR_COLLECTOR -> eColl.add(b);
                default -> { }
            }
        }
        splitAcross(gStor, gMine, th, totalGold - thGold, true);
        splitAcross(eStor, eColl, th, totalElixir - thElix, false);
    }

    private static void splitAcross(List<BattleBuilding> storages, List<BattleBuilding> collectors,
                                    BattleBuilding fallback, int pool, boolean gold) {
        if (pool <= 0) return;
        if (storages.isEmpty() && collectors.isEmpty()) {
            addLoot(fallback, pool, gold);
            return;
        }
        int storPool = storages.isEmpty() ? 0 : (collectors.isEmpty() ? pool : (int) Math.round(pool * 0.62));
        int collPool = pool - storPool;
        if (!storages.isEmpty()) {
            int each = storPool / storages.size();
            for (BattleBuilding b : storages) addLoot(b, each, gold);
            addLoot(storages.get(0), storPool - each * storages.size(), gold);
        }
        if (!collectors.isEmpty()) {
            int each = collPool / collectors.size();
            for (BattleBuilding b : collectors) addLoot(b, each, gold);
            addLoot(collectors.get(0), collPool - each * collectors.size(), gold);
        }
    }

    private static void addLoot(BattleBuilding b, int amount, boolean gold) {
        if (gold) {
            b.setLoot(b.getTotalGoldLoot() + amount, b.getTotalElixirLoot());
        } else {
            b.setLoot(b.getTotalGoldLoot(), b.getTotalElixirLoot() + amount);
        }
    }
}
