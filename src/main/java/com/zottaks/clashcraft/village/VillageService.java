package com.zottaks.clashcraft.village;

import com.zottaks.clashcraft.building.BuildingBuilder;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingLevelStats;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.config.ClashCraftConfig;
import com.zottaks.clashcraft.network.ActionFeedbackPayload;
import com.zottaks.clashcraft.network.SyncVillagePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

public final class VillageService {
    private static final double MAX_PLACEMENT_DISTANCE_SQR = 220.0 * 220.0;

    private VillageService() {
    }

    public static void syncPlayer(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        SyncVillagePayload payload = new SyncVillagePayload(
                village.getGold(),
                village.getElixir(),
                village.getEmeralds(),
                village.getGoldCapacity(),
                village.getElixirCapacity(),
                village.getBuilderCount(),
                village.getBusyBuilders(),
                level.getGameTime(),
                village.getTotalGoldCollected(),
                village.getTotalElixirCollected(),
                village.getTotalUpgradesCompleted(),
                village.getTotalDefenseKills(),
                new HashSet<>(village.getClaimedAchievements()),
                new ArrayList<>(village.getBuildings())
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

            if (ownerInLevel && (dirty || (productionTick && hasActiveWorkOrCollectors))) {
                syncPlayer(owner);
            }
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

    public static void tryPlaceBuilding(ServerPlayer player, BuildingType type, BlockPos origin) {
        ServerLevel level = player.serverLevel();
        if (type == null || origin == null) {
            return;
        }
        if (player.blockPosition().distSqr(origin) > MAX_PLACEMENT_DISTANCE_SQR) {
            sendFeedback(player, "msg.clashcraft.err.terrain", true);
            return;
        }
        if (!level.isLoaded(origin)) {
            sendFeedback(player, "msg.clashcraft.err.terrain", true);
            return;
        }

        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());

        if (type != BuildingType.TOWN_HALL && village.getTownHallLevel() < 1) {
            sendFeedback(player, "msg.clashcraft.err.need_th", true);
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
        if (!village.canAfford(goldCost, elixirCost, emeraldCost)) {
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

        village.spend(goldCost, elixirCost, emeraldCost);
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
        if (!village.canAfford(next.goldCost(), next.elixirCost())) {
            sendFeedback(player, "msg.clashcraft.err.no_resources", true);
            return;
        }

        village.spend(next.goldCost(), next.elixirCost());
        int durationTicks = ClashCraftConfig.scaledBuildTicks(next.buildSeconds());
        if (durationTicks <= 0) {
            building.setLevel(next.level());
            building.setTargetLevel(0);
            village.incrementUpgradesCompleted();
            BuildingBuilder.placeCompletedBuilding(level, building);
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
        long added = isGold ? village.addGoldClamped(available) : village.addElixirClamped(available);
        if (added <= 0) {
            sendFeedback(player, "msg.clashcraft.storage_full", true);
            return;
        }

        building.setStoredResource(building.getStoredResource() - added);
        if (isGold) {
            village.addTotalGoldCollected(added);
        } else {
            village.addTotalElixirCollected(added);
        }
        BuildingBuilder.spawnCollectEffects(level, building, isGold);
        data.setDirty();
        boolean unlocked = checkAchievements(data, village, player);
        if (!unlocked) {
            sendFeedback(player, isGold ? "msg.clashcraft.collected_gold" : "msg.clashcraft.collected_elixir",
                    false, String.valueOf(added));
        }
        syncPlayer(player);
    }

    public static void tryCollectAll(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());

        long totalGold = 0L;
        long totalElixir = 0L;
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
            long added = isGold ? village.addGoldClamped(available) : village.addElixirClamped(available);
            if (added > 0) {
                building.setStoredResource(building.getStoredResource() - added);
                BuildingBuilder.spawnCollectEffects(level, building, isGold);
                if (isGold) {
                    totalGold += added;
                } else {
                    totalElixir += added;
                }
            }
        }

        if (!hadStored) {
            sendFeedback(player, "msg.clashcraft.nothing_to_collect", false);
            return;
        }
        if (totalGold == 0 && totalElixir == 0) {
            sendFeedback(player, "msg.clashcraft.storage_full", true);
            return;
        }

        village.addTotalGoldCollected(totalGold);
        village.addTotalElixirCollected(totalElixir);
        data.setDirty();
        boolean unlocked = checkAchievements(data, village, player);
        if (!unlocked) {
            sendFeedback(player, "msg.clashcraft.collected_all", false,
                    String.valueOf(totalGold), String.valueOf(totalElixir));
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

        village.removeBuilding(buildingId);
        DefenseService.forgetBuilding(buildingId);
        BuildingBuilder.clearForDemolition(level, building);
        village.addGoldClamped(refundGold);
        village.addElixirClamped(refundElixir);
        village.addEmeraldsUncapped(refundEmeralds);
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
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.3F);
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
        if (finished > 0) {
            syncPlayer(player);
        }
        return finished;
    }

    public static int clearVillage(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        int count = village.getBuildings().size();
        for (BuildingInstance building : village.getBuildings()) {
            DefenseService.forgetBuilding(building.getId());
            BuildingBuilder.clearForDemolition(level, building);
        }
        village.clearBuildings();
        village.setGold(ClashCraftConfig.COMMON.startingGold.get());
        village.setElixir(ClashCraftConfig.COMMON.startingElixir.get());
        village.setBuilderCount(ClashCraftConfig.COMMON.startingBuilders.get());
        data.rebuildProtectionIndex();
        data.setDirty();
        syncPlayer(player);
        return count;
    }
}
