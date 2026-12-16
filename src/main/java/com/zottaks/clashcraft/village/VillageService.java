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
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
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
                village.getGoldCapacity(),
                village.getElixirCapacity(),
                village.getBuilderCount(),
                village.getBusyBuilders(),
                level.getGameTime(),
                new ArrayList<>(village.getBuildings())
        );
        PacketDistributor.sendToPlayer(player, payload);
    }

    public static void sendFeedback(ServerPlayer player, String key, boolean isError, String... args) {
        PacketDistributor.sendToPlayer(player, new ActionFeedbackPayload(key, List.of(args), isError));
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
                        completeBuilding(level, data, building, ownerInLevel ? owner : null);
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

            if (ownerInLevel && (dirty || (productionTick && hasActiveWorkOrCollectors))) {
                syncPlayer(owner);
            }
        }
    }

    private static void completeBuilding(ServerLevel level, VillageSavedData data, BuildingInstance building, ServerPlayer owner) {
        building.completeTask();
        BuildingBuilder.placeCompletedBuilding(level, building);
        data.addProtectionFor(building);
        data.setDirty();
        if (owner != null) {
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
        if (!village.canAfford(goldCost, elixirCost)) {
            sendFeedback(player, "msg.clashcraft.err.no_resources", true);
            return;
        }

        if (data.overlapsAnyBuilding(origin, type)) {
            sendFeedback(player, "msg.clashcraft.err.overlap", true);
            return;
        }

        if (!BuildingBuilder.isTerrainSuitable(level, origin, type)) {
            sendFeedback(player, "msg.clashcraft.err.terrain", true);
            return;
        }

        village.spend(goldCost, elixirCost);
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

        if (!type.isWall()) {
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
            BuildingBuilder.placeCompletedBuilding(level, building);
            data.addProtectionFor(building);
            data.setDirty();
            sendFeedback(player, "msg.clashcraft.completed", false,
                    "key:building.clashcraft." + building.getType().getId(),
                    String.valueOf(next.level()));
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
        BuildingBuilder.spawnCollectEffects(level, building, isGold);
        data.setDirty();
        sendFeedback(player, isGold ? "msg.clashcraft.collected_gold" : "msg.clashcraft.collected_elixir",
                false, String.valueOf(added));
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

        data.setDirty();
        sendFeedback(player, "msg.clashcraft.collected_all", false,
                String.valueOf(totalGold), String.valueOf(totalElixir));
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
        int paidLevel = building.isBusy() ? building.getTargetLevel() : building.getLevel();
        long refundGold = building.getType().getCumulativeGoldCost(paidLevel, Math.max(0, ownedBefore - 1)) / 2L;
        long refundElixir = building.getType().getCumulativeElixirCost(paidLevel, Math.max(0, ownedBefore - 1)) / 2L;

        village.removeBuilding(buildingId);
        BuildingBuilder.clearForDemolition(level, building);
        village.addGoldClamped(refundGold);
        village.addElixirClamped(refundElixir);
        data.rebuildProtectionIndex();
        data.setDirty();

        sendFeedback(player, "msg.clashcraft.demolished", false,
                "key:building.clashcraft." + building.getType().getId());
        syncPlayer(player);
    }

    public static int finishAllTasks(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        int finished = 0;
        for (BuildingInstance building : village.getBuildings()) {
            if (building.isBusy()) {
                completeBuilding(level, data, building, player);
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
