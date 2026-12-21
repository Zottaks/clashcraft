package com.zottaks.clashcraft.village;

import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.battle.BattleDimensions;
import com.zottaks.clashcraft.battle.BattleService;
import com.zottaks.clashcraft.building.BuildingBuilder;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingLevelStats;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.config.ClashCraftConfig;
import com.zottaks.clashcraft.network.ActionFeedbackPayload;
import com.zottaks.clashcraft.network.SyncVillagePayload;
import com.zottaks.clashcraft.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class VillageService {
    private static final double MAX_PLACEMENT_DISTANCE_SQR = 220.0 * 220.0;

    private static boolean isWithinPlacementDistance(ServerPlayer player, BlockPos origin) {
        double dx = player.getX() - (origin.getX() + 0.5);
        double dz = player.getZ() - (origin.getZ() + 0.5);
        return dx * dx + dz * dz <= MAX_PLACEMENT_DISTANCE_SQR;
    }

    private VillageService() {
    }

    public static void syncPlayer(ServerPlayer player) {
        ServerLevel level = BattleService.getHomeLevel(player);
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        TroopType[] allTroops = TroopType.values();
        int[] armyCounts = new int[allTroops.length];
        int[] troopLevels = new int[allTroops.length];
        for (int i = 0; i < allTroops.length; i++) {
            armyCounts[i] = village.getTroopCount(allTroops[i]);
            troopLevels[i] = village.getTroopLevel(allTroops[i]);
        }
        SyncVillagePayload payload = new SyncVillagePayload(
                level.dimension().location().toString(),
                village.getGold(),
                village.getElixir(),
                village.getDarkElixir(),
                village.getEmeralds(),
                village.getGoldCapacity(),
                village.getElixirCapacity(),
                village.getDarkElixirCapacity(),
                village.getBuilderCount(),
                village.getBusyBuilders(),
                level.getGameTime(),
                village.getTotalGoldCollected(),
                village.getTotalElixirCollected(),
                village.getTotalUpgradesCompleted(),
                village.getTotalDefenseKills(),
                village.getTotalTroopsTrained(),
                village.getTotalBattlesWon(),
                village.getTotalBattleStars(),
                new HashSet<>(village.getClaimedAchievements()),
                new ArrayList<>(village.getBuildings()),
                armyCounts,
                troopLevels,
                new ArrayList<>(village.getTrainingQueue()),
                village.getTrainingStartTick(),
                village.getTrainingEndTick(),
                village.getResearchTroop() != null ? village.getResearchTroop().ordinal() : -1,
                village.getResearchStartTick(),
                village.getResearchEndTick(),
                village.getBaseSkin().getId(),
                new HashSet<>(village.getUnlockedBaseSkins())
        );
        PacketDistributor.sendToPlayer(player, payload);
    }

    public static void sendFeedback(ServerPlayer player, String key, boolean isError, String... args) {
        PacketDistributor.sendToPlayer(player, new ActionFeedbackPayload(key, List.of(args), isError));
    }

    public static boolean checkAchievements(VillageSavedData data, PlayerVillage village, ServerPlayer owner) {
        boolean changed = false;
        for (VillageAchievement achievement : VillageAchievement.values()) {
            if (!village.isAchievementNotified(achievement) && !village.isAchievementClaimed(achievement)
                    && village.isAchievementCompleted(achievement)) {
                village.markAchievementNotified(achievement);
                changed = true;
                if (owner != null) {
                    sendFeedback(owner, "msg.clashcraft.achievement_ready", false,
                            "key:achievement.clashcraft." + achievement.getId() + ".title",
                            String.valueOf(achievement.getEmeraldReward()));
                    owner.serverLevel().playSound(null, owner.getX(), owner.getY(), owner.getZ(),
                            SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.55F, 1.35F);
                }
            }
        }
        if (changed) {
            data.setDirty();
        }
        return changed;
    }

    public static void tickLevel(ServerLevel level) {
        if (level.dimension().equals(BattleDimensions.BATTLEFIELD)) {
            return;
        }
        VillageSavedData data = VillageSavedData.get(level);
        long gameTime = level.getGameTime();
        boolean productionTick = (gameTime % 20L == 0L);

        for (PlayerVillage village : data.getAllVillages()) {
            boolean dirty = false;
            boolean hasActiveWorkOrCollectors = false;
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(village.getOwnerId());
            boolean ownerInLevel = owner != null && owner.serverLevel() == level;

            for (BuildingInstance building : village.getBuildings()) {
                if (building.isBusy()) {
                    hasActiveWorkOrCollectors = true;
                    if (gameTime >= building.getTaskEndTick()) {
                        completeBuilding(level, data, village, building, ownerInLevel ? owner : null);
                        dirty = true;
                    }
                } else if (productionTick && building.getLevel() > 0 && building.getType().isCollector()) {
                    hasActiveWorkOrCollectors = true;
                    BuildingLevelStats stats = building.getCurrentStats();
                    double cap = stats.internalStorage();
                    if (building.getStoredResource() < cap) {
                        double perSecond = ClashCraftConfig.scaledProductionPerMinute(stats.productionPerMinute()) / 60.0;
                        building.setStoredResource(Math.min(cap, building.getStoredResource() + perSecond));
                        data.setDirty();
                    }
                }
            }

            if (DefenseService.tickDefenses(level, village, gameTime)) {
                data.setDirty();
                checkAchievements(data, village, ownerInLevel ? owner : null);
                dirty = true;
            }
            enforceVillageMobBarrier(level, village);
            if (ArmyService.tickArmy(level, data, village, ownerInLevel ? owner : null, gameTime)) {
                data.setDirty();
                dirty = true;
            }
            boolean hasActiveArmyTask = !village.getTrainingQueue().isEmpty() || village.getResearchTroop() != null;

            if (gameTime % 40L == 0L) {
                VillageChunkLoader.updateForOwner(level, village, ownerInLevel ? owner : null);
            }

            if (ownerInLevel && (dirty || (productionTick && (hasActiveWorkOrCollectors || hasActiveArmyTask)))) {
                syncPlayer(owner);
            }
        }
    }

    private static void enforceVillageMobBarrier(ServerLevel level, PlayerVillage village) {
        BuildingInstance th = village.getTownHall();
        if (th == null || !level.isLoaded(th.getOrigin())) {
            return;
        }
        double cx = VillageTerritory.centerX(th) + 0.5;
        double cz = VillageTerritory.centerZ(th) + 0.5;
        double cy = th.getOrigin().getY();
        double pad = VillageTerritory.VILLAGE_BORDER_HALF + 3.0;
        AABB box = new AABB(cx - pad, cy + VillageTerritory.BARRIER_MIN_Y_OFFSET, cz - pad,
                cx + pad, cy + VillageTerritory.BARRIER_MAX_Y_OFFSET, cz + pad);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box)) {
            VillageTerritory.enforceMobBarrierAt(th, village.getOwnerId(), mob, true);
        }
    }

    private static void completeBuilding(ServerLevel level, VillageSavedData data, PlayerVillage village,
                                         BuildingInstance building, ServerPlayer owner) {
        boolean wasUpgrade = building.getLevel() > 0;
        building.completeTask();
        if (wasUpgrade) {
            village.incrementUpgradesCompleted();
        }
        BuildingBuilder.placeCompletedBuilding(level, building);
        if (building.getType().isHeroAltar()) {
            TroopType hero = building.getType() == BuildingType.BARBARIAN_KING_ALTAR
                    ? TroopType.BARBARIAN_KING : TroopType.ARCHER_QUEEN;
            village.setTroopCount(hero, 1);
            village.setTroopLevel(hero, Math.min(hero.getMaxLevel(), building.getLevel()));
            ArmyService.syncHeroEntities(level, village);
        } else if (building.getType() == BuildingType.ARCHER_TOWER) {
            DefenseService.ensureTowerArcher(level, building);
        } else if (building.getType() == BuildingType.WIZARD_TOWER) {
            DefenseService.ensureWizardTowerMage(level, building);
        } else if (building.getType() == BuildingType.TOWN_HALL) {
            DefenseService.ensureVillageCitizens(level, village);
        } else if (building.getType().isArmyCamp()) {
            ArmyService.syncCampEntities(level, village);
        }
        data.addProtectionFor(building);
        data.setDirty();
        boolean unlocked = checkAchievements(data, village, owner);
        if (owner != null && !unlocked) {
            sendFeedback(
                    owner,
                    "msg.clashcraft.completed",
                    false,
                    "key:building.clashcraft." + building.getType().getId(),
                    String.valueOf(building.getLevel())
            );
        }
    }

    /**
     * Places the player's Level 1 Town Hall from the crafted {@code clashcraft:town_hall} item,
     * terraforms the surrounding Clash of Clans clearing with borders, and spawns village citizens.
     */
    public static boolean tryPlaceTownHallFromItem(ServerPlayer player, BlockPos origin) {
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());

        if (village.getTownHall() != null) {
            player.displayClientMessage(Component.translatable("msg.clashcraft.err.th_already_placed").withStyle(ChatFormatting.RED), true);
            return false;
        }
        int minY = level.getMinBuildHeight() + 2;
        int maxY = level.getMaxBuildHeight() - 18;
        if (origin.getY() < minY || origin.getY() > maxY || !level.isLoaded(origin)) {
            player.displayClientMessage(Component.translatable("msg.clashcraft.err.terrain").withStyle(ChatFormatting.RED), true);
            return false;
        }
        // Prevent overlapping another player's protected buildings within the terraformed clearing
        if (data.overlapsAnyBuilding(origin, BuildingType.TOWN_HALL)) {
            player.displayClientMessage(Component.translatable("msg.clashcraft.err.overlap").withStyle(ChatFormatting.RED), true);
            return false;
        }
        int cx = origin.getX() + BuildingType.TOWN_HALL.getSizeX() / 2;
        int cz = origin.getZ() + BuildingType.TOWN_HALL.getSizeZ() / 2;
        int minDist = (VillageTerritory.BORDER_HALF + 4) * 2;
        for (PlayerVillage other : data.getAllVillages()) {
            if (other.getOwnerId().equals(player.getUUID())) continue;
            BuildingInstance otherTh = other.getTownHall();
            if (otherTh != null) {
                int ox = VillageTerritory.centerX(otherTh);
                int oz = VillageTerritory.centerZ(otherTh);
                if (Math.abs(cx - ox) < minDist && Math.abs(cz - oz) < minDist) {
                    player.displayClientMessage(Component.translatable("msg.clashcraft.err.too_close_village").withStyle(ChatFormatting.RED), true);
                    return false;
                }
            }
        }

        // Terraform the surrounding Clash of Clans meadow, border path, and pine forest ring
        VillageTerritory.terraformAroundTownHall(level, origin, null);

        BuildingInstance townHall = new BuildingInstance(
                UUID.randomUUID(),
                player.getUUID(),
                BuildingType.TOWN_HALL,
                origin,
                1, 0, 0L, 0L, 0.0
        );
        village.addBuilding(townHall);
        BuildingBuilder.placeCompletedBuilding(level, townHall);
        data.addProtectionFor(townHall);
        data.setDirty();

        DefenseService.ensureVillageCitizens(level, village);
        checkAchievements(data, village, player);
        player.sendSystemMessage(Component.translatable("msg.clashcraft.th_founded").withStyle(ChatFormatting.GOLD));
        syncPlayer(player);
        return true;
    }

    public static void selectBaseSkin(ServerPlayer player, String skinId) {
        ServerLevel level = BattleService.getHomeLevel(player);
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getIfPresent(player.getUUID());
        if (village == null || village.getTownHall() == null) {
            sendFeedback(player, "msg.clashcraft.skin_need_th", true);
            return;
        }
        BaseSkin skin = BaseSkin.byId(skinId);
        boolean newlyUnlocked = !village.hasBaseSkin(skin.getId());
        if (newlyUnlocked) {
            int cost = skin.getEmeraldCost();
            if (village.getEmeralds() < cost) {
                sendFeedback(player, "msg.clashcraft.skin_need_emeralds", true, String.valueOf(cost));
                return;
            }
            village.spend(0L, 0L, cost);
            village.unlockBaseSkin(skin);
        }
        village.setBaseSkin(skin);
        VillageTerritory.applyBaseSkin(level, village.getTownHall(), data, skin);
        data.setDirty();
        syncPlayer(player);
        if (newlyUnlocked) {
            sendFeedback(player, "msg.clashcraft.skin_unlocked", false, "key:gui.clashcraft.skin." + skin.getId());
        } else {
            sendFeedback(player, "msg.clashcraft.skin_applied", false, "key:gui.clashcraft.skin." + skin.getId());
        }
    }

    public static boolean terraformExistingVillage(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        BuildingInstance th = village.getTownHall();
        if (th == null) {
            return false;
        }
        VillageTerritory.terraformAroundTownHall(level, th.getOrigin(), data, village.getBaseSkin());
        DefenseService.ensureVillageCitizens(level, village);
        syncPlayer(player);
        return true;
    }

    public static void tryPlaceWallLine(ServerPlayer player, List<BlockPos> rawPositions) {
        ServerLevel level = player.serverLevel();
        if (rawPositions == null || rawPositions.isEmpty()) {
            return;
        }
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        BuildingInstance th = village.getTownHall();
        if (th == null || village.getTownHallLevel() < 1) {
            sendFeedback(player, "msg.clashcraft.err.need_th", true);
            return;
        }
        BuildingType wall = BuildingType.WALL;
        if (wall.requiresFreeBuilderToPlace() && !village.hasFreeBuilder()) {
            sendFeedback(player, "msg.clashcraft.err.no_builder", true,
                    String.valueOf(village.getBusyBuilders()),
                    String.valueOf(village.getBuilderCount()));
            return;
        }

        Set<BlockPos> unique = new LinkedHashSet<>(rawPositions);
        int maxCount = wall.getMaxCount(village.getTownHallLevel());
        int currentCount = village.countByType(wall);
        int placed = 0;
        String firstError = null;
        String[] firstErrorArgs = new String[0];
        BlockPos lastPlaced = null;

        for (BlockPos requestedOrigin : unique) {
            if (placed >= 100) break;
            BlockPos origin = new BlockPos(requestedOrigin.getX(), th.getOrigin().getY(), requestedOrigin.getZ());
            if (!isWithinPlacementDistance(player, origin) || !level.isLoaded(origin)) {
                if (firstError == null) firstError = "msg.clashcraft.err.terrain";
                continue;
            }
            if (!VillageTerritory.isInsideBuildArea(th, origin, wall)) {
                if (firstError == null) firstError = "msg.clashcraft.err.border";
                continue;
            }
            if (data.overlapsAnyBuilding(origin, wall)) {
                // Quietly skip existing walls/buildings when extending a row
                if (firstError == null && unique.size() == 1) firstError = "msg.clashcraft.err.overlap";
                continue;
            }
            if (data.violatesBuildingSpacing(origin, wall)) {
                if (firstError == null) {
                    firstError = "msg.clashcraft.err.spacing";
                    firstErrorArgs = new String[]{String.valueOf(BuildingInstance.MIN_BUILDING_SPACING)};
                }
                continue;
            }
            if (currentCount >= maxCount) {
                if (firstError == null) {
                    firstError = "msg.clashcraft.err.limit";
                    firstErrorArgs = new String[]{"key:building.clashcraft." + wall.getId()};
                }
                break;
            }
            long goldCost = wall.getBuildGoldCost(currentCount);
            long elixirCost = wall.getBuildElixirCost(currentCount);
            if (!village.canAfford(goldCost, elixirCost)) {
                if (firstError == null) firstError = "msg.clashcraft.err.no_resources";
                break;
            }
            if (!BuildingBuilder.isTerrainSuitable(level, origin, wall)) {
                if (firstError == null) firstError = "msg.clashcraft.err.terrain";
                continue;
            }

            village.spend(goldCost, elixirCost);
            BuildingInstance instance = new BuildingInstance(
                    UUID.randomUUID(), player.getUUID(), wall, origin,
                    1, 0, 0L, 0L, 0.0
            );
            village.addBuilding(instance);
            BuildingBuilder.placeCompletedBuildingSilent(level, instance);
            data.addProtectionFor(instance);
            currentCount++;
            placed++;
            lastPlaced = origin;
        }

        if (placed > 0) {
            data.setDirty();
            if (lastPlaced != null) {
                VillageFx.playSound(level, lastPlaced.getX() + 0.5, lastPlaced.getY() + 1.0, lastPlaced.getZ() + 0.5,
                        SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.95F, 1.05F);
                VillageFx.spawnParticles(level, ParticleTypes.CLOUD,
                        lastPlaced.getX() + 0.5, lastPlaced.getY() + 1.4, lastPlaced.getZ() + 0.5,
                        Math.min(20, 4 + placed * 2), 0.6, 0.4, 0.6, 0.02);
            }
            checkAchievements(data, village, player);
            syncPlayer(player);
        } else if (firstError != null) {
            sendFeedback(player, firstError, true, firstErrorArgs);
        }
    }

    public static void tryPlaceBuilding(ServerPlayer player, BuildingType type, BlockPos origin) {
        ServerLevel level = player.serverLevel();
        if (type == null || origin == null) {
            return;
        }
        if (type == BuildingType.TOWN_HALL) {
            sendFeedback(player, "msg.clashcraft.err.craft_th", true);
            return;
        }
        if (!isWithinPlacementDistance(player, origin)) {
            sendFeedback(player, "msg.clashcraft.err.terrain", true);
            return;
        }
        if (!level.isLoaded(origin)) {
            sendFeedback(player, "msg.clashcraft.err.terrain", true);
            return;
        }

        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        BuildingInstance townHall = village.getTownHall();

        if (townHall == null || village.getTownHallLevel() < 1) {
            sendFeedback(player, "msg.clashcraft.err.need_th", true);
            return;
        }

        // Buildings are placed on the leveled village floor, never at a Y coordinate supplied
        // by a ray that may have hit the top of another building.
        origin = new BlockPos(origin.getX(), townHall.getOrigin().getY(), origin.getZ());
        if (!VillageTerritory.isInsideBuildArea(townHall, origin, type)) {
            sendFeedback(player, "msg.clashcraft.err.border", true);
            return;
        }

        int currentCount = village.countByType(type);
        int maxCount = type.getMaxCount(village.getTownHallLevel());
        if (currentCount >= maxCount) {
            sendFeedback(player, "msg.clashcraft.err.limit", true, "key:building.clashcraft." + type.getId());
            return;
        }

        if (type.requiresFreeBuilderToPlace() && !village.hasFreeBuilder()) {
            sendFeedback(player, "msg.clashcraft.err.no_builder", true,
                    String.valueOf(village.getBusyBuilders()),
                    String.valueOf(village.getBuilderCount()));
            return;
        }

        BuildingLevelStats lv1 = type.getStats(1);
        long goldCost = type.getBuildGoldCost(currentCount);
        long elixirCost = type.getBuildElixirCost(currentCount);
        long emeraldCost = type.getBuildEmeraldCost(currentCount);
        long darkElixirCost = type.getBuildDarkElixirCost(currentCount);
        if (!village.canAfford(goldCost, elixirCost, emeraldCost, darkElixirCost)) {
            sendFeedback(player, emeraldCost > 0 ? "msg.clashcraft.err.no_emeralds" : "msg.clashcraft.err.no_resources", true);
            return;
        }

        if (data.overlapsAnyBuilding(origin, type)) {
            sendFeedback(player, "msg.clashcraft.err.overlap", true);
            return;
        }

        if (data.violatesBuildingSpacing(origin, type)) {
            sendFeedback(player, "msg.clashcraft.err.spacing", true, String.valueOf(BuildingInstance.MIN_BUILDING_SPACING));
            return;
        }

        if (!BuildingBuilder.isTerrainSuitable(level, origin, type)) {
            sendFeedback(player, "msg.clashcraft.err.terrain", true);
            return;
        }

        village.spend(goldCost, elixirCost, emeraldCost, darkElixirCost);
        int durationTicks = ClashCraftConfig.scaledBuildTicks(lv1.buildSeconds());
        long now = level.getGameTime();
        boolean instant = durationTicks <= 0;
        BuildingInstance instance = new BuildingInstance(
                UUID.randomUUID(),
                player.getUUID(),
                type,
                origin,
                instant ? 1 : 0,
                instant ? 0 : 1,
                instant ? 0L : now,
                instant ? 0L : now + durationTicks,
                0.0
        );
        village.addBuilding(instance);
        if (instant) {
            BuildingBuilder.placeCompletedBuilding(level, instance);
            if (type.isHeroAltar()) {
                TroopType hero = type == BuildingType.BARBARIAN_KING_ALTAR
                        ? TroopType.BARBARIAN_KING : TroopType.ARCHER_QUEEN;
                village.setTroopCount(hero, 1);
                village.setTroopLevel(hero, 1);
                ArmyService.syncHeroEntities(level, village);
            } else if (type == BuildingType.ARCHER_TOWER) {
                DefenseService.ensureTowerArcher(level, instance);
            } else if (type == BuildingType.WIZARD_TOWER) {
                DefenseService.ensureWizardTowerMage(level, instance);
            }
        } else {
            BuildingBuilder.placeScaffolding(level, instance);
        }
        data.addProtectionFor(instance);
        data.setDirty();

        boolean unlocked = checkAchievements(data, village, player);
        if (!unlocked && !type.isWall()) {
            if (instant) {
                sendFeedback(player, "msg.clashcraft.completed", false,
                        "key:building.clashcraft." + type.getId(), "1");
            } else {
                sendFeedback(player, "msg.clashcraft.placed", false,
                        "key:building.clashcraft." + type.getId(),
                        "time:" + Math.max(1, (durationTicks + 19) / 20));
            }
        }
        syncPlayer(player);
    }

    public static void rotateBuilding(ServerPlayer player, UUID buildingId, int rotation) {
        if (BattleService.isInBattle(player.getUUID())) return;
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getIfPresent(player.getUUID());
        BuildingInstance building = village != null ? village.findBuilding(buildingId) : null;
        if (building == null || !BuildingBuilder.isManuallyRotatable(building.getType())
                || building.isBusy() || building.getLevel() <= 0) {
            return;
        }
        int targetRotation = Math.floorMod(rotation, 4);
        if (building.getRotation() == targetRotation) return;
        building.setRotation(targetRotation);
        BuildingBuilder.placeCompletedBuildingSilent(level, building);
        data.setDirty();
        syncPlayer(player);
    }

    public static void tryMoveBuilding(ServerPlayer player, UUID buildingId, BlockPos newOrigin) {
        if (BattleService.isInBattle(player.getUUID()) || newOrigin == null) return;
        ServerLevel level = player.serverLevel();
        if (!isWithinPlacementDistance(player, newOrigin) || !level.isLoaded(newOrigin)) {
            sendFeedback(player, "msg.clashcraft.err.terrain", true);
            return;
        }
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getIfPresent(player.getUUID());
        BuildingInstance building = village != null ? village.findBuilding(buildingId) : null;
        if (building == null) {
            sendFeedback(player, "msg.clashcraft.err.not_found", true);
            return;
        }
        if (building.getType() == BuildingType.TOWN_HALL) {
            sendFeedback(player, "msg.clashcraft.err.move_town_hall", true);
            return;
        }
        if (building.isBusy() || building.getLevel() <= 0) {
            sendFeedback(player, "msg.clashcraft.err.busy", true);
            return;
        }
        BuildingInstance townHall = village.getTownHall();
        if (townHall == null) {
            sendFeedback(player, "msg.clashcraft.err.border", true);
            return;
        }
        // Ignore the packet's Y coordinate: the ray can hit a building roof while dragging.
        newOrigin = new BlockPos(newOrigin.getX(), townHall.getOrigin().getY(), newOrigin.getZ());
        if (building.getOrigin().equals(newOrigin)) {
            sendFeedback(player, "msg.clashcraft.move_same", false);
            return;
        }
        if (!VillageTerritory.isInsideBuildArea(townHall, newOrigin, building.getType())) {
            sendFeedback(player, "msg.clashcraft.err.border", true);
            return;
        }
        if (data.overlapsAnyBuilding(newOrigin, building.getType(), buildingId)) {
            sendFeedback(player, "msg.clashcraft.err.overlap", true);
            return;
        }
        if (data.violatesBuildingSpacing(newOrigin, building.getType(), buildingId)) {
            sendFeedback(player, "msg.clashcraft.err.spacing", true,
                    String.valueOf(BuildingInstance.MIN_BUILDING_SPACING));
            return;
        }
        if (!BuildingBuilder.isTerrainSuitable(level, newOrigin, building.getType())) {
            sendFeedback(player, "msg.clashcraft.err.terrain", true);
            return;
        }
        BuildingBuilder.clearForDemolition(level, building);
        DefenseService.removeTowerArcher(level, building);
        DefenseService.removeWizardTowerMage(level, building);
        building.setOrigin(newOrigin);
        BuildingBuilder.placeCompletedBuilding(level, building);
        if (building.getType() == BuildingType.ARCHER_TOWER) {
            DefenseService.ensureTowerArcher(level, building);
        } else if (building.getType() == BuildingType.WIZARD_TOWER) {
            DefenseService.ensureWizardTowerMage(level, building);
        } else if (building.getType().isArmyCamp()) {
            ArmyService.syncCampEntities(level, village);
        } else if (building.getType().isHeroAltar()) {
            ArmyService.syncHeroEntities(level, village);
        }
        data.rebuildProtectionIndex();
        data.setDirty();
        sendFeedback(player, "msg.clashcraft.moved", false,
                "key:building.clashcraft." + building.getType().getId());
        syncPlayer(player);
    }

    public static void tryUpgradeBuilding(ServerPlayer player, UUID buildingId) {
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        BuildingInstance building = village.findBuilding(buildingId);

        if (building == null) {
            sendFeedback(player, "msg.clashcraft.err.not_found", true);
            return;
        }
        if (building.isBusy()) {
            sendFeedback(player, "msg.clashcraft.err.busy", true);
            return;
        }
        BuildingLevelStats next = building.getNextStats();
        if (next == null) {
            sendFeedback(player, "msg.clashcraft.err.max_level", true);
            return;
        }
        if (village.getTownHallLevel() < next.requiredTownHallLevel()) {
            sendFeedback(player, "msg.clashcraft.err.th_level", true, String.valueOf(next.requiredTownHallLevel()));
            return;
        }
        if (!village.hasFreeBuilder()) {
            sendFeedback(player, "msg.clashcraft.err.no_builder", true,
                    String.valueOf(village.getBusyBuilders()),
                    String.valueOf(village.getBuilderCount()));
            return;
        }
        if (!village.canAfford(next.goldCost(), next.elixirCost(), 0L, next.darkElixirCost())) {
            sendFeedback(player, "msg.clashcraft.err.no_resources", true);
            return;
        }

        village.spend(next.goldCost(), next.elixirCost(), 0L, next.darkElixirCost());
        int durationTicks = ClashCraftConfig.scaledBuildTicks(next.buildSeconds());
        if (durationTicks <= 0) {
            building.setLevel(next.level());
            building.setTargetLevel(0);
            village.incrementUpgradesCompleted();
            BuildingBuilder.placeCompletedBuilding(level, building);
            if (building.getType().isHeroAltar()) {
                TroopType hero = building.getType() == BuildingType.BARBARIAN_KING_ALTAR
                        ? TroopType.BARBARIAN_KING : TroopType.ARCHER_QUEEN;
                village.setTroopCount(hero, 1);
                village.setTroopLevel(hero, Math.min(hero.getMaxLevel(), building.getLevel()));
                ArmyService.syncHeroEntities(level, village);
            } else if (building.getType() == BuildingType.ARCHER_TOWER) {
                DefenseService.ensureTowerArcher(level, building);
            } else if (building.getType() == BuildingType.WIZARD_TOWER) {
                DefenseService.ensureWizardTowerMage(level, building);
            } else if (building.getType() == BuildingType.TOWN_HALL) {
                DefenseService.ensureVillageCitizens(level, village);
            }
            data.addProtectionFor(building);
            data.setDirty();
            boolean unlocked = checkAchievements(data, village, player);
            if (!unlocked) {
                sendFeedback(player, "msg.clashcraft.completed", false,
                        "key:building.clashcraft." + building.getType().getId(),
                        String.valueOf(next.level()));
            }
        } else {
            building.startTask(next.level(), level.getGameTime(), durationTicks);
            DefenseService.removeTowerArcher(level, building);
            DefenseService.removeWizardTowerMage(level, building);
            BuildingBuilder.placeScaffolding(level, building);
            data.addProtectionFor(building);
            data.setDirty();
            sendFeedback(player, "msg.clashcraft.upgrading", false,
                    "key:building.clashcraft." + building.getType().getId(),
                    String.valueOf(next.level()),
                    "time:" + Math.max(1, (durationTicks + 19) / 20));
        }
        syncPlayer(player);
    }

    public static void tryUpgradeWalls(ServerPlayer player, List<UUID> wallIds) {
        if (wallIds == null || wallIds.isEmpty() || BattleService.isInBattle(player.getUUID())) {
            return;
        }
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        int thLevel = village.getTownHallLevel();

        LinkedHashSet<UUID> unique = new LinkedHashSet<>(wallIds);
        List<BuildingInstance> eligible = new ArrayList<>();
        int blockedTh = 0;
        long totalGold = 0L;
        long totalElixir = 0L;
        int targetLevel = 0;

        for (UUID id : unique) {
            if (eligible.size() >= 100) break;
            BuildingInstance b = village.findBuilding(id);
            if (b == null || !b.getType().isWall() || b.isBusy()) continue;
            BuildingLevelStats next = b.getNextStats();
            if (next == null) continue;
            if (thLevel < next.requiredTownHallLevel()) {
                if (blockedTh == 0) blockedTh = next.requiredTownHallLevel();
                continue;
            }
            if (!level.isLoaded(b.getOrigin())) continue;
            if (targetLevel == 0) {
                targetLevel = next.level();
            } else if (next.level() != targetLevel) {
                // Keep batch upgrades consistent to a single target wall level (like Clash of Clans)
                continue;
            }
            eligible.add(b);
            totalGold += next.goldCost();
            totalElixir += next.elixirCost();
        }

        if (eligible.isEmpty()) {
            if (blockedTh > 0) {
                sendFeedback(player, "msg.clashcraft.err.th_level", true, String.valueOf(blockedTh));
            } else {
                sendFeedback(player, "msg.clashcraft.err.max_level", true);
            }
            return;
        }
        if (!village.hasFreeBuilder()) {
            sendFeedback(player, "msg.clashcraft.err.no_builder", true,
                    String.valueOf(village.getBusyBuilders()),
                    String.valueOf(village.getBuilderCount()));
            return;
        }
        if (!village.canAfford(totalGold, totalElixir)) {
            sendFeedback(player, "msg.clashcraft.err.no_resources", true);
            return;
        }

        village.spend(totalGold, totalElixir);
        double sumX = 0.0;
        double sumY = 0.0;
        double sumZ = 0.0;
        int particleStride = Math.max(1, eligible.size() / 20);
        for (int i = 0; i < eligible.size(); i++) {
            BuildingInstance wall = eligible.get(i);
            wall.setLevel(targetLevel);
            wall.setTargetLevel(0);
            village.incrementUpgradesCompleted();
            BuildingBuilder.placeCompletedBuildingSilent(level, wall);
            data.addProtectionFor(wall);
            BlockPos o = wall.getOrigin();
            sumX += o.getX() + 0.5;
            sumY += o.getY() + 1.5;
            sumZ += o.getZ() + 0.5;
            if (i % particleStride == 0) {
                VillageFx.spawnParticles(level, ParticleTypes.HAPPY_VILLAGER,
                        o.getX() + 0.5, o.getY() + 1.8, o.getZ() + 0.5, 3, 0.3, 0.4, 0.3, 0.04);
                VillageFx.spawnParticles(level, ParticleTypes.CLOUD,
                        o.getX() + 0.5, o.getY() + 1.3, o.getZ() + 0.5, 2, 0.25, 0.25, 0.25, 0.02);
            }
        }
        double cx = sumX / eligible.size();
        double cy = sumY / eligible.size();
        double cz = sumZ / eligible.size();
        VillageFx.playSound(level, cx, cy, cz,
                targetLevel >= 3 ? SoundEvents.ANVIL_USE : SoundEvents.STONE_PLACE,
                SoundSource.BLOCKS, 0.9F, targetLevel >= 3 ? 1.15F : 1.0F);
        VillageFx.playSound(level, cx, cy, cz, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.65F, 1.2F);

        data.setDirty();
        boolean unlocked = checkAchievements(data, village, player);
        if (!unlocked) {
            sendFeedback(player, "msg.clashcraft.walls_upgraded", false,
                    String.valueOf(eligible.size()), String.valueOf(targetLevel));
        }
        syncPlayer(player);
    }

    public static void tryCollect(ServerPlayer player, UUID buildingId) {
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        BuildingInstance building = village.findBuilding(buildingId);

        if (building == null || !building.getType().isCollector()) {
            return;
        }
        int available = building.getStoredWhole();
        if (available <= 0) {
            sendFeedback(player, "msg.clashcraft.nothing_to_collect", false);
            return;
        }

        boolean isGold = building.getType().producesGold();
        boolean isDark = building.getType().producesDarkElixir();
        long added = isGold ? village.addGoldClamped(available)
                : (isDark ? village.addDarkElixirClamped(available) : village.addElixirClamped(available));
        if (added <= 0) {
            sendFeedback(player, "msg.clashcraft.storage_full", true);
            return;
        }

        building.setStoredResource(building.getStoredResource() - added);
        if (isGold) village.addTotalGoldCollected(added);
        else if (!isDark) village.addTotalElixirCollected(added);
        BuildingBuilder.spawnCollectEffects(level, building, isGold);
        data.setDirty();
        boolean unlocked = checkAchievements(data, village, player);
        if (!unlocked) {
            String collectedKey = isGold ? "msg.clashcraft.collected_gold"
                    : (isDark ? "msg.clashcraft.collected_dark_elixir" : "msg.clashcraft.collected_elixir");
            sendFeedback(player, collectedKey, false, String.valueOf(added));
        }
        syncPlayer(player);
    }

    public static void tryCollectAll(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());

        long totalGold = 0L;
        long totalElixir = 0L;
        long totalDarkElixir = 0L;
        boolean hadStored = false;

        for (BuildingInstance building : village.getBuildings()) {
            if (!building.getType().isCollector()) {
                continue;
            }
            int available = building.getStoredWhole();
            if (available <= 0) {
                continue;
            }
            hadStored = true;
            boolean isGold = building.getType().producesGold();
            boolean isDark = building.getType().producesDarkElixir();
            long added = isGold ? village.addGoldClamped(available)
                    : (isDark ? village.addDarkElixirClamped(available) : village.addElixirClamped(available));
            if (added > 0) {
                building.setStoredResource(building.getStoredResource() - added);
                BuildingBuilder.spawnCollectEffects(level, building, isGold);
                if (isGold) totalGold += added;
                else if (isDark) totalDarkElixir += added;
                else totalElixir += added;
            }
        }

        if (!hadStored) {
            sendFeedback(player, "msg.clashcraft.nothing_to_collect", false);
            return;
        }
        if (totalGold == 0 && totalElixir == 0 && totalDarkElixir == 0) {
            sendFeedback(player, "msg.clashcraft.storage_full", true);
            return;
        }

        village.addTotalGoldCollected(totalGold);
        village.addTotalElixirCollected(totalElixir);
        data.setDirty();
        boolean unlocked = checkAchievements(data, village, player);
        if (!unlocked) {
            if (totalDarkElixir > 0) {
                sendFeedback(player, "msg.clashcraft.collected_all_dark", false,
                        String.valueOf(totalGold), String.valueOf(totalElixir), String.valueOf(totalDarkElixir));
            } else {
                sendFeedback(player, "msg.clashcraft.collected_all", false,
                        String.valueOf(totalGold), String.valueOf(totalElixir));
            }
        }
        syncPlayer(player);
    }

    public static void tryDemolish(ServerPlayer player, UUID buildingId) {
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        BuildingInstance building = village.findBuilding(buildingId);

        if (building == null) {
            sendFeedback(player, "msg.clashcraft.err.not_found", true);
            return;
        }
        if (building.getType() == BuildingType.TOWN_HALL && village.getBuildings().size() > 1) {
            sendFeedback(player, "msg.clashcraft.err.demolish_th_others", true);
            return;
        }
        if (building.getType().isBuilderHut() && building.getLevel() > 0 && !building.isBusy()
                && village.getBusyBuilders() > village.getBuilderCount() - 1) {
            sendFeedback(player, "msg.clashcraft.err.demolish_busy_builder", true);
            return;
        }

        int ownedBefore = village.countByType(building.getType());
        int tierIdx = Math.max(0, ownedBefore - 1);
        int paidLevel = building.isBusy() ? building.getTargetLevel() : building.getLevel();
        long refundGold = building.getType().getCumulativeGoldCost(paidLevel, tierIdx) / 2L;
        long refundElixir = building.getType().getCumulativeElixirCost(paidLevel, tierIdx) / 2L;
        long refundEmeralds = building.getType().getCumulativeEmeraldCost(paidLevel, tierIdx) / 2L;
        long refundDarkElixir = building.getType().getCumulativeDarkElixirCost(paidLevel, tierIdx) / 2L;

        boolean wasTownHall = building.getType() == BuildingType.TOWN_HALL;
        village.removeBuilding(buildingId);
        DefenseService.forgetBuilding(buildingId);
        DefenseService.removeTowerArcher(level, building);
        DefenseService.removeWizardTowerMage(level, building);
        if (building.getType().isArmyBuilding()) {
            ArmyService.onArmyBuildingRemoved(level, village, building);
        }
        if (wasTownHall) {
            DefenseService.removeVillageCitizens(level, player.getUUID(), building);
            ItemStack thItem = new ItemStack(ModItems.TOWN_HALL.get());
            if (!player.getInventory().add(thItem)) {
                player.drop(thItem, false);
            }
        }
        if (building.getType() == BuildingType.TOWN_HALL) {
            VillageChunkLoader.release(level.getServer(), player.getUUID());
        }
        BuildingBuilder.clearForDemolition(level, building);
        village.addGoldClamped(refundGold);
        village.addElixirClamped(refundElixir);
        village.addEmeraldsUncapped(refundEmeralds);
        village.addDarkElixirClamped(refundDarkElixir);
        data.rebuildProtectionIndex();
        data.setDirty();

        sendFeedback(player, "msg.clashcraft.demolished", false,
                "key:building.clashcraft." + building.getType().getId());
        syncPlayer(player);
    }

    public static void tryClaimAchievement(ServerPlayer player, String achievementId) {
        VillageAchievement achievement = VillageAchievement.byId(achievementId);
        if (achievement == null) {
            return;
        }
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());

        if (village.isAchievementClaimed(achievement) || !village.isAchievementCompleted(achievement)) {
            return;
        }
        village.markAchievementClaimed(achievement);
        village.addEmeraldsUncapped(achievement.getEmeraldReward());
        data.setDirty();

        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.65F, 1.3F);
        sendFeedback(player, "msg.clashcraft.achievement_claimed", false,
                "key:achievement.clashcraft." + achievement.getId() + ".title",
                String.valueOf(achievement.getEmeraldReward()));
        syncPlayer(player);
    }

    public static int tryStartRaid(ServerPlayer player, int requestedTier, boolean enforceCooldown) {
        ServerLevel level = player.serverLevel();
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            sendFeedback(player, "msg.clashcraft.err.raid_peaceful", true);
            return 0;
        }
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        if (village.getTownHall() == null) {
            sendFeedback(player, "msg.clashcraft.err.need_th", true);
            return 0;
        }
        int tier = requestedTier > 0 ? requestedTier : Math.max(1, village.getTownHallLevel());
        int spawned = DefenseService.spawnRaidWave(level, village, tier, enforceCooldown);
        if (spawned == -1) {
            long rem = DefenseService.getRaidCooldownRemainingSeconds(player.getUUID(), level.getGameTime());
            sendFeedback(player, "msg.clashcraft.err.raid_cooldown", true, String.valueOf(rem));
            return 0;
        }
        if (spawned > 0) {
            sendFeedback(player, "msg.clashcraft.raid_started", false, String.valueOf(spawned));
        }
        return spawned;
    }

    public static int finishAllTasks(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        int finished = 0;
        for (BuildingInstance building : village.getBuildings()) {
            if (building.isBusy()) {
                completeBuilding(level, data, village, building, player);
                finished++;
            }
        }
        finished += ArmyService.finishArmyTasks(level, data, village, player);
        if (finished > 0) {
            syncPlayer(player);
        }
        return finished;
    }

    /**
     * Re-places every completed building using the latest procedural blueprints (handy when updating from v0.4.0).
     */
    public static int rebuildAllBuildings(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        int rebuilt = 0;
        for (BuildingInstance b : village.getBuildings()) {
            if (!b.isBusy() && b.getLevel() > 0 && level.isLoaded(b.getOrigin())) {
                BuildingBuilder.placeCompletedBuildingSilent(level, b);
                if (b.getType() == BuildingType.ARCHER_TOWER) {
                    DefenseService.ensureTowerArcher(level, b);
                } else if (b.getType() == BuildingType.WIZARD_TOWER) {
                    DefenseService.ensureWizardTowerMage(level, b);
                }
                rebuilt++;
            }
        }
        data.rebuildProtectionIndex();
        ArmyService.syncCampEntities(level, village);
        return rebuilt;
    }

    public static int clearVillage(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        int count = village.getBuildings().size();
        BuildingInstance th = village.getTownHall();
        for (BuildingInstance building : village.getBuildings()) {
            DefenseService.forgetBuilding(building.getId());
            DefenseService.removeTowerArcher(level, building);
            DefenseService.removeWizardTowerMage(level, building);
            BuildingBuilder.clearForDemolition(level, building);
        }
        DefenseService.removeVillageCitizens(level, player.getUUID(), th);
        ArmyService.removeAllArmyEntities(level, player.getUUID(), th);
        VillageChunkLoader.release(level.getServer(), player.getUUID());
        village.clearBuildings();
        village.clearArmyState();
        village.setGold(ClashCraftConfig.COMMON.startingGold.get());
        village.setElixir(ClashCraftConfig.COMMON.startingElixir.get());
        village.setBuilderCount(ClashCraftConfig.COMMON.startingBuilders.get());
        data.rebuildProtectionIndex();
        data.setDirty();
        syncPlayer(player);
        return count;
    }
}
