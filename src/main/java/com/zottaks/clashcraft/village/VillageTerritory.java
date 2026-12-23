package com.zottaks.clashcraft.village;

import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.entity.AlliedTroopEntity;
import com.zottaks.clashcraft.entity.ArcherGarrisonEntity;
import com.zottaks.clashcraft.entity.ClashTroopEntity;
import com.zottaks.clashcraft.entity.VillageCitizenEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.Random;
import java.util.UUID;

/**
 * Defines each village's square Clash of Clans buildable territory and terraforms the surrounding
 * meadow, perimeter border, pine forest ring, rocks, bushes, and flowers when a Town Hall is placed.
 */
public final class VillageTerritory {
    /** Half-width of the buildable square centered on the Town Hall (57x57 buildable tiles). */
    public static final int BUILD_HALF = 28;
    /**
     * Half-width of the visible gray village border (stone border posts at ±29 and RTS outline)
     * measured from the center {@code (centerX + 0.5, centerZ + 0.5)}.
     */
    public static final double VILLAGE_BORDER_HALF = BUILD_HALF + 1.5;
    /** Vertical span relative to the Town Hall floor where the invisible mob barrier applies. */
    public static final double BARRIER_MIN_Y_OFFSET = -4.0;
    public static final double BARRIER_MAX_Y_OFFSET = 64.0;
    /** Vertical half-span relative to the Town Hall floor where village audio/music applies. */
    public static final double AUDIO_MAX_Y_OFFSET = 48.0;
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

    /** Returns whether a block belongs to a village's protected base tiles or themed perimeter. */
    public static boolean isBaseSkinProtectedBlock(VillageSavedData data, BlockPos pos) {
        if (data == null || pos == null) return false;
        for (PlayerVillage village : data.getAllVillages()) {
            BuildingInstance townHall = village.getTownHall();
            if (townHall == null) continue;
            int dx = Math.abs(pos.getX() - centerX(townHall));
            int dz = Math.abs(pos.getZ() - centerZ(townHall));
            int edge = BUILD_HALF + 1;
            int cheb = Math.max(dx, dz);
            int floorY = townHall.getOrigin().getY();
            if (dx <= BUILD_HALF && dz <= BUILD_HALF && pos.getY() == floorY) return true;
            if (cheb == edge && pos.getY() >= floorY && pos.getY() <= floorY + 2) return true;
        }
        return false;
    }

    public static double borderChebyshevDistance(double centerX, double centerZ, double x, double z) {
        return Math.max(Math.abs(x - centerX), Math.abs(z - centerZ));
    }

    public static boolean isInsideVillageBorder(BuildingInstance townHall, double x, double z) {
        if (townHall == null) {
            return false;
        }
        double cx = centerX(townHall) + 0.5;
        double cz = centerZ(townHall) + 0.5;
        return Math.abs(x - cx) <= VILLAGE_BORDER_HALF && Math.abs(z - cz) <= VILLAGE_BORDER_HALF;
    }

    public static boolean isInsideVillageBorder(BuildingInstance townHall, double x, double y, double z) {
        return isInsideVillageBorder(townHall, x, z)
                && Math.abs(y - townHall.getOrigin().getY()) <= AUDIO_MAX_Y_OFFSET;
    }

    public static boolean isInsideBarrierHeight(BuildingInstance townHall, double y) {
        if (townHall == null) {
            return false;
        }
        double baseY = townHall.getOrigin().getY();
        return y >= baseY + BARRIER_MIN_Y_OFFSET && y <= baseY + BARRIER_MAX_Y_OFFSET;
    }

    /**
     * Returns whether a mob is permitted inside the village's invisible gray-border wall.
     * Friendly village entities, mounts actively ridden by a player, and active raid wave troops
     * targeting this village are allowed; all other mobs are kept outside.
     */
    public static boolean isMobAllowedInsideVillage(Mob mob, UUID villageOwnerId, boolean onServer) {
        if (mob instanceof AlliedTroopEntity
                || mob instanceof ArcherGarrisonEntity
                || mob instanceof VillageCitizenEntity) {
            return true;
        }
        if (mob instanceof ClashTroopEntity raidTroop) {
            if (!onServer) {
                return true; // raidOwnerId is server-only; let the server enforce raid ownership
            }
            return villageOwnerId != null && villageOwnerId.equals(raidTroop.getRaidOwnerId());
        }
        return mob.getControllingPassenger() instanceof Player;
    }

    /**
     * Enforces an invisible solid wall along the village's gray border for disallowed mobs.
     * Pushes only along the shallowest penetrating axis and cancels inward velocity so mobs
     * stop or slide cleanly along the perimeter instead of rubber-banding.
     */
    public static void enforceMobBarrierAt(BuildingInstance townHall, UUID villageOwnerId, Mob mob, boolean onServer) {
        if (townHall == null || mob == null || !mob.isAlive() || mob.isRemoved()) {
            return;
        }
        Mob subject = mob;
        if (mob.isPassenger()) {
            Entity root = mob.getRootVehicle();
            if (root instanceof Player) {
                return;
            }
            if (root instanceof Mob rootMob) {
                subject = rootMob;
            } else {
                return;
            }
        }
        if (isMobAllowedInsideVillage(subject, villageOwnerId, onServer)) {
            return;
        }
        if (!isInsideBarrierHeight(townHall, subject.getY())) {
            return;
        }

        double cx = centerX(townHall) + 0.5;
        double cz = centerZ(townHall) + 0.5;
        double halfW = subject.getBbWidth() * 0.5;
        double limit = VILLAGE_BORDER_HALF + halfW;
        double dx = subject.getX() - cx;
        double dz = subject.getZ() - cz;
        double absX = Math.abs(dx);
        double absZ = Math.abs(dz);

        if (absX < limit && absZ < limit) {
            double penX = limit - absX;
            double penZ = limit - absZ;
            double nx = subject.getX();
            double nz = subject.getZ();
            Vec3 vel = subject.getDeltaMovement();
            double vx = vel.x;
            double vz = vel.z;
            double pushLimit = limit + 0.02;

            if (penX <= penZ) {
                boolean pos = dx >= 0.0;
                nx = cx + (pos ? pushLimit : -pushLimit);
                if ((pos && vx < 0.0) || (!pos && vx > 0.0)) {
                    vx = 0.0;
                }
            } else {
                boolean pos = dz >= 0.0;
                nz = cz + (pos ? pushLimit : -pushLimit);
                if ((pos && vz < 0.0) || (!pos && vz > 0.0)) {
                    vz = 0.0;
                }
            }

            double ny = subject.getY();
            if (penX > 1.5 && penZ > 1.5) {
                ny = Math.max(ny, townHall.getOrigin().getY() + 1.0);
            }
            subject.setPos(nx, ny, nz);
            subject.setDeltaMovement(vx, vel.y, vz);
            if (onServer) {
                subject.hasImpulse = true;
                subject.hurtMarked = true;
                BlockPos navTarget = subject.getNavigation().getTargetPos();
                if (navTarget != null && isInsideVillageBorder(townHall, navTarget.getX() + 0.5, navTarget.getZ() + 0.5)) {
                    subject.getNavigation().stop();
                }
            }
        } else if (onServer && absX <= limit + 1.5 && absZ <= limit + 1.5) {
            BlockPos navTarget = subject.getNavigation().getTargetPos();
            if (navTarget != null && isInsideVillageBorder(townHall, navTarget.getX() + 0.5, navTarget.getZ() + 0.5)) {
                subject.getNavigation().stop();
            }
        }
    }

    /**
     * Iconic subtle Clash of Clans 2x2 vibrant green grass/moss checkerboard.
     */
    public static BlockState getLawnBlock(int worldX, int worldZ) {
        return BaseSkin.CLASSIC.cell(worldX, worldZ);
    }

    public static BlockState getLawnBlock(ServerLevel level, int worldX, int worldZ) {
        for (PlayerVillage village : VillageSavedData.get(level).getAllVillages()) {
            BuildingInstance th = village.getTownHall();
            if (th != null && isInsideVillageBorder(th, worldX + 0.5, worldZ + 0.5)) {
                return village.getBaseSkin().cell(worldX, worldZ);
            }
        }
        return getLawnBlock(worldX, worldZ);
    }

    /**
     * Flattens and decorates a Clash of Clans-style village clearing around {@code thOrigin}.
     * If {@code protectedData} is non-null, existing protected building columns are preserved.
     */
    public static void terraformAroundTownHall(ServerLevel level, BlockPos thOrigin, VillageSavedData protectedData) {
        terraformAroundTownHall(level, thOrigin, protectedData, BaseSkin.CLASSIC);
    }

    public static void terraformAroundTownHall(ServerLevel level, BlockPos thOrigin, VillageSavedData protectedData, BaseSkin skin) {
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
                if (cheb <= BUILD_HALF) {
                    ground = skin.cell(x, z);
                } else if (cheb == BUILD_HALF + 1) {
                    // Theme-specific border trim marks the buildable village edge
                    ground = skin.getBorderFloor().defaultBlockState();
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
                    setSafe(level, corner, skin.getCorner().defaultBlockState());
                    setSafe(level, corner.above(1), skin.getCorner().defaultBlockState());
                    setSafe(level, corner.above(2), skin.getLight().defaultBlockState());
                }
            }
        }
        for (int i = -b + 7; i <= b - 7; i += 7) {
            if (Math.abs(i) <= 2) {
                continue; // keep cardinal entrances open
            }
            placeBorderPost(level, cx + i, cy, cz - b, skin);
            placeBorderPost(level, cx + i, cy, cz + b, skin);
            placeBorderPost(level, cx - b, cy, cz + i, skin);
            placeBorderPost(level, cx + b, cy, cz + i, skin);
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

    /** Restyles the village tiles, perimeter, and generated outer scenery without touching buildings. */
    public static void applyBaseSkin(ServerLevel level, BuildingInstance townHall, VillageSavedData data, BaseSkin skin) {
        if (townHall == null || skin == null) return;
        int cx = centerX(townHall);
        int cy = townHall.getOrigin().getY();
        int cz = centerZ(townHall);
        int b = BUILD_HALF + 1;
        for (int dx = -BORDER_HALF; dx <= BORDER_HALF; dx++) {
            for (int dz = -BORDER_HALF; dz <= BORDER_HALF; dz++) {
                int cheb = Math.max(Math.abs(dx), Math.abs(dz));
                int x = cx + dx;
                int z = cz + dz;
                if (!level.hasChunk(x >> 4, z >> 4) || isColumnProtected(data, x, cy, z)) continue;
                BlockPos floor = new BlockPos(x, cy, z);
                if (cheb <= BUILD_HALF) {
                    level.setBlock(floor, skin.cell(x, z), FLAGS);
                } else if (cheb == b) {
                    level.setBlock(floor, skin.getBorderFloor().defaultBlockState(), FLAGS);
                } else {
                    BlockState ground = switch (skin) {
                        case CLASSIC -> Blocks.GRASS_BLOCK.defaultBlockState();
                        case DESERT -> Blocks.SAND.defaultBlockState();
                        case FROST -> Blocks.SNOW_BLOCK.defaultBlockState();
                        case VOLCANIC -> Blocks.BASALT.defaultBlockState();
                    };
                    level.setBlock(floor, ground, FLAGS);
                }

            }
        }

        // Remove the old theme's generated trees/props rather than recoloring their leaf blocks.
        // Each skin then builds its own recognizable perimeter silhouette below.
        clearGeneratedPerimeterScenery(level, cx, cy, cz, data);

        for (int sx : new int[]{-b, b}) {
            for (int sz : new int[]{-b, b}) {
                BlockPos corner = new BlockPos(cx + sx, cy, cz + sz);
                if (level.hasChunk(corner.getX() >> 4, corner.getZ() >> 4)) {
                    setSafe(level, corner, skin.getCorner().defaultBlockState());
                    setSafe(level, corner.above(), skin.getCorner().defaultBlockState());
                    setSafe(level, corner.above(2), skin.getLight().defaultBlockState());
                }
            }
        }
        for (int i = -b + 7; i <= b - 7; i += 7) {
            if (Math.abs(i) <= 2) continue;
            placeBorderPost(level, cx + i, cy, cz - b, skin);
            placeBorderPost(level, cx + i, cy, cz + b, skin);
            placeBorderPost(level, cx - b, cy, cz + i, skin);
            placeBorderPost(level, cx + b, cy, cz + i, skin);
        }
        applyThemedPerimeterScenery(level, cx, cy, cz, data, skin);
    }

    /** Clears only known generated decoration in the outer ring before rebuilding a skin. */
    private static void clearGeneratedPerimeterScenery(ServerLevel level, int cx, int cy, int cz,
                                                        VillageSavedData data) {
        for (int dx = -BORDER_HALF; dx <= BORDER_HALF; dx++) {
            for (int dz = -BORDER_HALF; dz <= BORDER_HALF; dz++) {
                int distance = Math.max(Math.abs(dx), Math.abs(dz));
                // Tree canopies extend two blocks inward from their trunks; include the inner edge.
                if (distance < BUILD_HALF + 1 || distance > BORDER_HALF) continue;
                int x = cx + dx;
                int z = cz + dz;
                if (!level.hasChunk(x >> 4, z >> 4) || isColumnProtected(data, x, cy, z)) continue;
                for (int y = cy + 1; y <= cy + 12; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (isGeneratedSceneryBlock(level.getBlockState(pos).getBlock())) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), FLAGS);
                    }
                }
            }
        }
    }

    /** Builds a distinct prop silhouette for each theme instead of recoloring the old tree canopy. */
    private static void applyThemedPerimeterScenery(ServerLevel level, int cx, int cy, int cz,
                                                     VillageSavedData data, BaseSkin skin) {
        for (int dx = -BORDER_HALF + 2; dx <= BORDER_HALF - 2; dx += 4) {
            for (int dz = -BORDER_HALF + 2; dz <= BORDER_HALF - 2; dz += 4) {
                int distance = Math.max(Math.abs(dx), Math.abs(dz));
                if (distance < BUILD_HALF + 2 || distance > BORDER_HALF - 2
                        || ((Math.abs(dx) <= 3 || Math.abs(dz) <= 3) && distance < BUILD_HALF + 8)) {
                    continue;
                }
                int x = cx + dx;
                int z = cz + dz;
                if (!level.hasChunk(x >> 4, z >> 4) || isColumnProtected(data, x, cy, z)) continue;

                int variant = Math.floorMod((x * 73428767) ^ (z * 912931), 5);
                BlockPos base = new BlockPos(x, cy + 1, z);
                if (!level.getBlockState(base).isAir()) continue;

                switch (skin) {
                    case CLASSIC -> {
                        if (variant <= 2) {
                            BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState()
                                    .setValue(LeavesBlock.PERSISTENT, true);
                            placePineTree(level, x, cy + 1, z, 4 + Math.floorMod(x - z, 3), leaves);
                        } else if (variant == 3) {
                            setSafe(level, base, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
                            setSafe(level, base.above(), Blocks.MOSSY_COBBLESTONE.defaultBlockState());
                        }
                    }
                    case DESERT -> {
                        if (variant <= 2 && cactusNeighborsClear(level, base)) {
                            int height = 1 + Math.floorMod(x + z, 3);
                            for (int y = 0; y < height; y++) {
                                setSafe(level, base.above(y), Blocks.CACTUS.defaultBlockState());
                            }
                        } else if (variant == 3) {
                            setSafe(level, base, Blocks.DEAD_BUSH.defaultBlockState());
                            setSafe(level, base.east(), Blocks.CUT_SANDSTONE.defaultBlockState());
                        } else {
                            setSafe(level, base, Blocks.SANDSTONE.defaultBlockState());
                            setSafe(level, base.above(), Blocks.SMOOTH_SANDSTONE.defaultBlockState());
                        }
                    }
                    case FROST -> {
                        if (variant != 0) {
                            int height = 2 + Math.floorMod(x - z, 4);
                            for (int y = 0; y < height; y++) {
                                setSafe(level, base.above(y), (y == height - 1 ? Blocks.ICE : Blocks.PACKED_ICE).defaultBlockState());
                            }
                            if (height >= 4 && level.getBlockState(base.west()).isAir()) {
                                setSafe(level, base.west(), Blocks.SNOW_BLOCK.defaultBlockState());
                            }
                        }
                    }
                    case VOLCANIC -> {
                        if (variant <= 1) {
                            placeContainedLavaVent(level, base);
                        } else {
                            setSafe(level, base, Blocks.MAGMA_BLOCK.defaultBlockState());
                            int height = 1 + Math.floorMod(z - x, 3);
                            for (int y = 1; y <= height; y++) {
                                setSafe(level, base.above(y), Blocks.BASALT.defaultBlockState());
                            }
                            if (variant == 2 && level.getBlockState(base.east()).isAir()) {
                                setSafe(level, base.east(), Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                            }
                        }
                    }
                }
            }
        }
    }

    /** A small, fully blackstone-contained lava vent; no exposed source can flow into the village. */
    private static void placeContainedLavaVent(ServerLevel level, BlockPos base) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos pos = base.offset(dx, 0, dz);
                if (dx == 0 && dz == 0) {
                    level.setBlock(pos, Blocks.LAVA.defaultBlockState(), FLAGS);
                } else {
                    setSafe(level, pos, (Math.abs(dx) == 1 && Math.abs(dz) == 1
                            ? Blocks.BASALT : Blocks.POLISHED_BLACKSTONE).defaultBlockState());
                }
            }
        }
    }

    private static boolean cactusNeighborsClear(ServerLevel level, BlockPos base) {
        return level.getBlockState(base.north()).isAir() && level.getBlockState(base.south()).isAir()
                && level.getBlockState(base.east()).isAir() && level.getBlockState(base.west()).isAir();
    }

    private static boolean isGeneratedSceneryBlock(Block block) {
        return block == Blocks.SPRUCE_LOG || block == Blocks.SPRUCE_LEAVES
                || block == Blocks.AZALEA_LEAVES || block == Blocks.FLOWERING_AZALEA_LEAVES
                || block == Blocks.OAK_LEAVES || block == Blocks.SANDSTONE || block == Blocks.SMOOTH_SANDSTONE
                || block == Blocks.CUT_SANDSTONE || block == Blocks.SAND || block == Blocks.PACKED_ICE
                || block == Blocks.ICE || block == Blocks.SNOW_BLOCK || block == Blocks.BASALT
                || block == Blocks.BLACKSTONE || block == Blocks.POLISHED_BLACKSTONE
                || block == Blocks.POLISHED_BLACKSTONE_BRICKS || block == Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS
                || block == Blocks.CACTUS || block == Blocks.MAGMA_BLOCK || block == Blocks.LAVA
                || block == Blocks.DEAD_BUSH || block == Blocks.COBBLESTONE || block == Blocks.MOSSY_COBBLESTONE
                || block == Blocks.ANDESITE || block == Blocks.COBBLESTONE_SLAB || block == Blocks.PODZOL
                || block == Blocks.DANDELION || block == Blocks.POPPY || block == Blocks.OXEYE_DAISY
                || block == Blocks.AZURE_BLUET || block == Blocks.RED_MUSHROOM || block == Blocks.BROWN_MUSHROOM
                || block == Blocks.SHORT_GRASS;
    }

    private static boolean isColumnProtected(VillageSavedData data, int x, int baseY, int z) {
        for (int dy = -2; dy <= 10; dy++) {
            if (data.isProtected(new BlockPos(x, baseY + dy, z))) {
                return true;
            }
        }
        return false;
    }

    private static void placeBorderPost(ServerLevel level, int x, int cy, int z, BaseSkin skin) {
        if (!level.hasChunk(x >> 4, z >> 4)) {
            return;
        }
        setSafe(level, new BlockPos(x, cy, z), skin.getPostBase().defaultBlockState());
        setSafe(level, new BlockPos(x, cy + 1, z), skin.getPostWall().defaultBlockState());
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
