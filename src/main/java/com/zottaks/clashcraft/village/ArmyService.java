package com.zottaks.clashcraft.village;

import com.zottaks.clashcraft.army.TroopLevelStats;
import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.config.ClashCraftConfig;
import com.zottaks.clashcraft.entity.AlliedTroopEntity;
import com.zottaks.clashcraft.registry.ModEntities;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.UUID;

/**
 * Manages Barracks troop training queues, Laboratory troop upgrades, and physical
 * {@link AlliedTroopEntity} units stationed around each village's Army Camp campfires.
 */
public final class ArmyService {
    private static final int MAX_VISIBLE_TROOPS_PER_VILLAGE = 44;

    private ArmyService() {
    }

    /**
     * Advances training queue and Laboratory research. Returns true if village state changed and needs sync.
     */
    public static boolean tickArmy(ServerLevel level, VillageSavedData data, PlayerVillage village,
                                   ServerPlayer owner, long gameTime) {
        boolean changed = false;

        // Remove legacy hero training entries; heroes now belong exclusively to their altars.
        List<TroopType> queue = village.getMutableTrainingQueue();
        if (queue.removeIf(TroopType::isHero)) {
            village.setTrainingWindow(0L, 0L);
            changed = true;
        }

        // 1. Barracks training queue
        if (!queue.isEmpty()) {
            boolean productionBuildingReady = village.getCompletedBarracksCount() > 0;
            if (!productionBuildingReady) {
                village.setTrainingWindow(0L, 0L);
            } else {
                TroopType current = queue.get(0);
                if (village.getTrainingEndTick() <= 0L) {
                    int dur = village.getScaledTrainingTicks(current);
                    village.setTrainingWindow(gameTime, gameTime + dur);
                    changed = true;
                } else if (gameTime >= village.getTrainingEndTick()) {
                    if (village.getArmyUsed() + current.getHousingSpace() <= village.getArmyCapacity()) {
                        queue.remove(0);
                        village.addTroop(current, 1);
                        village.incrementTroopsTrained();
                        spawnTrainedTroopFromBarracks(level, village, current);
                        if (!queue.isEmpty()) {
                            int nextDur = village.getScaledTrainingTicks(queue.get(0));
                            village.setTrainingWindow(gameTime, gameTime + nextDur);
                        } else {
                            village.setTrainingWindow(0L, 0L);
                        }
                        VillageService.checkAchievements(data, village, owner);
                        changed = true;
                    }
                }
            }
        }

        // 2. Laboratory research
        TroopType researching = village.getResearchTroop();
        if (researching != null && researching.isHero()) {
            village.clearResearch();
            changed = true;
        } else if (researching != null && gameTime >= village.getResearchEndTick()) {
            int newLevel = Math.min(researching.getMaxLevel(), village.getTroopLevel(researching) + 1);
            village.setTroopLevel(researching, newLevel);
            village.clearResearch();
            refreshTroopEntityLevels(level, village, researching, newLevel);

            BuildingInstance lab = village.getLaboratory();
            if (lab != null) {
                Vec3 top = lab.getTopCenter();
                VillageFx.spawnParticles(level, ParticleTypes.FIREWORK, top.x, top.y, top.z, 22, 0.5, 0.5, 0.5, 0.08);
                VillageFx.spawnParticles(level, ParticleTypes.ENCHANT, top.x, top.y - 1.0, top.z, 30, 0.9, 0.8, 0.9, 0.2);
                VillageFx.playSound(level, top.x, top.y, top.z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.2F);
            }
            boolean unlocked = VillageService.checkAchievements(data, village, owner);
            if (owner != null && !unlocked) {
                VillageService.sendFeedback(owner, "msg.clashcraft.research_done", false,
                        "key:troop.clashcraft." + researching.getId(), String.valueOf(newLevel));
            }
            changed = true;
        }

        // 3. Periodically keep physical troops around Army Camps synced (also respawns fallen defenders)
        if (gameTime % 50L == 25L) {
            syncCampEntities(level, village);
            syncHeroEntities(level, village);
        }

        return changed;
    }

    public static void tryTrainTroop(ServerPlayer player, TroopType troop) {
        if (troop == null) return;
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());

        if (troop.isHero()) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.hero_altar_unlocks", true);
            return;
        }
        if (village.getCompletedBarracksCount() <= 0) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.need_barracks", true);
            return;
        }
        if (village.getHighestBarracksLevel() < troop.getRequiredBarracksLevel()) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.barracks_level", true,
                    String.valueOf(troop.getRequiredBarracksLevel()));
            return;
        }
        int cap = village.getArmyCapacity();
        if (cap <= 0) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.need_camp", true);
            return;
        }
        if (village.getArmyUsed() + village.getQueueHousing() + troop.getHousingSpace() > cap) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.camp_full", true);
            return;
        }
        long cost = troop.getStats(village.getTroopLevel(troop)).trainElixirCost();
        long darkCost = troop.getDarkElixirTrainCost();
        if (!village.canAfford(0L, cost, 0L, darkCost)) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.no_resources", true);
            return;
        }

        village.spend(0L, cost, 0L, darkCost);
        List<TroopType> queue = village.getMutableTrainingQueue();
        boolean wasEmpty = queue.isEmpty();
        queue.add(troop);
        if (wasEmpty) {
            long now = level.getGameTime();
            village.setTrainingWindow(now, now + village.getScaledTrainingTicks(troop));
        }
        data.setDirty();
        VillageService.syncPlayer(player);
    }

    public static void tryCancelTrain(ServerPlayer player, TroopType troop) {
        if (troop == null) return;
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        List<TroopType> queue = village.getMutableTrainingQueue();

        // Remove the last queued instance of this troop so active progress isn't unnecessarily reset
        int idx = -1;
        for (int i = queue.size() - 1; i >= 0; i--) {
            if (queue.get(i) == troop) {
                idx = i;
                break;
            }
        }
        if (idx < 0) return;

        queue.remove(idx);
        long refund = troop.getStats(village.getTroopLevel(troop)).trainElixirCost();
        if (troop.isHero()) village.addDarkElixirClamped(troop.getDarkElixirTrainCost());
        else village.addElixirClamped(refund);
        if (idx == 0) {
            if (!queue.isEmpty() && village.getCompletedBarracksCount() > 0) {
                long now = level.getGameTime();
                village.setTrainingWindow(now, now + village.getScaledTrainingTicks(queue.get(0)));
            } else {
                village.setTrainingWindow(0L, 0L);
            }
        }
        data.setDirty();
        VillageService.syncPlayer(player);
    }

    public static void tryDismissTroop(ServerPlayer player, TroopType troop) {
        if (troop == null) return;
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());
        if (village.getTroopCount(troop) <= 0) return;

        village.addTroop(troop, -1);
        data.setDirty();
        syncCampEntities(level, village);
        VillageService.syncPlayer(player);
    }

    public static void tryStartResearch(ServerPlayer player, TroopType troop) {
        if (troop == null) return;
        if (troop.isHero()) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.hero_altar_unlocks", true);
            return;
        }
        ServerLevel level = player.serverLevel();
        VillageSavedData data = VillageSavedData.get(level);
        PlayerVillage village = data.getOrCreate(player.getUUID());

        int labLevel = village.getLaboratoryLevel();
        if (labLevel <= 0) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.need_lab", true);
            return;
        }
        if (village.getResearchTroop() != null) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.lab_busy", true);
            return;
        }
        int curLevel = village.getTroopLevel(troop);
        TroopLevelStats next = troop.getNextStats(curLevel);
        if (next == null) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.max_level", true);
            return;
        }
        if (labLevel < next.requiredLabLevel()) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.lab_level", true,
                    String.valueOf(next.requiredLabLevel()));
            return;
        }
        if (!village.canAfford(0L, next.researchElixirCost())) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.no_resources", true);
            return;
        }

        village.spend(0L, next.researchElixirCost());
        int dur = Math.max(20, ClashCraftConfig.scaledBuildTicks(next.researchSeconds()));
        long now = level.getGameTime();
        village.startResearch(troop, now, now + dur);
        BuildingInstance lab = village.getLaboratory();
        if (lab != null) {
            Vec3 top = lab.getTopCenter();
            VillageFx.spawnParticles(level, ParticleTypes.ENCHANT, top.x, top.y - 0.8, top.z, 18, 0.7, 0.6, 0.7, 0.15);
            VillageFx.playSound(level, top.x, top.y, top.z, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.9F, 1.15F);
        }
        data.setDirty();
        VillageService.sendFeedback(player, "msg.clashcraft.research_started", false,
                "key:troop.clashcraft." + troop.getId(),
                String.valueOf(next.level()),
                "time:" + Math.max(1, (dur + 19) / 20));
        VillageService.syncPlayer(player);
    }

    public static int finishArmyTasks(ServerLevel level, VillageSavedData data, PlayerVillage village, ServerPlayer owner) {
        int finished = 0;
        // Finish all queued troops that fit
        List<TroopType> queue = village.getMutableTrainingQueue();
        while (!queue.isEmpty()) {
            TroopType next = queue.get(0);
            if (village.getArmyUsed() + next.getHousingSpace() > village.getArmyCapacity()) {
                break;
            }
            queue.remove(0);
            village.addTroop(next, 1);
            village.incrementTroopsTrained();
            finished++;
        }
        village.setTrainingWindow(0L, 0L);

        // Finish active research
        TroopType rt = village.getResearchTroop();
        if (rt != null) {
            int newLv = Math.min(rt.getMaxLevel(), village.getTroopLevel(rt) + 1);
            village.setTroopLevel(rt, newLv);
            village.clearResearch();
            refreshTroopEntityLevels(level, village, rt, newLv);
            finished++;
        }
        if (finished > 0) {
            data.setDirty();
            VillageService.checkAchievements(data, village, owner);
            syncCampEntities(level, village);
        }
        return finished;
    }

    public static void onArmyBuildingRemoved(ServerLevel level, PlayerVillage village, BuildingInstance removed) {
        if (removed.getType().isHeroAltar()) {
            TroopType hero = removed.getType() == BuildingType.BARBARIAN_KING_ALTAR
                    ? TroopType.BARBARIAN_KING : TroopType.ARCHER_QUEEN;
            if (!village.hasCompletedHeroAltar(hero)) {
                village.setTroopCount(hero, 0);
                List<TroopType> queue = village.getMutableTrainingQueue();
                for (int i = queue.size() - 1; i >= 0; i--) {
                    if (queue.get(i) == hero) {
                        queue.remove(i);
                        village.addDarkElixirClamped(hero.getDarkElixirTrainCost());
                    }
                }
                if (queue.isEmpty()) village.setTrainingWindow(0L, 0L);
            }
            syncHeroEntities(level, village);
        }
        if (removed.getType().isBarracks() && village.getCompletedBarracksCount() <= 0) {
            List<TroopType> queue = village.getMutableTrainingQueue();
            for (TroopType t : queue) {
                village.addElixirClamped(t.getStats(village.getTroopLevel(t)).trainElixirCost());
            }
            queue.clear();
            village.setTrainingWindow(0L, 0L);
        }
        if (removed.getType().isLaboratory() && village.getResearchTroop() != null) {
            village.addElixirClamped(village.getActiveResearchRefund());
            village.clearResearch();
        }
        if (removed.getType().isArmyCamp()) {
            int cap = village.getArmyCapacity();
            List<TroopType> queue = village.getMutableTrainingQueue();
            while (!queue.isEmpty() && village.getArmyUsed() + village.getQueueHousing() > cap) {
                TroopType last = queue.remove(queue.size() - 1);
                village.addElixirClamped(last.getStats(village.getTroopLevel(last)).trainElixirCost());
            }
            if (queue.isEmpty()) {
                village.setTrainingWindow(0L, 0L);
            }
            // Trim excess trained troops if remaining camps cannot hold them
            for (TroopType t : TroopType.values()) {
                while (village.getTroopCount(t) > 0 && village.getArmyUsed() > cap) {
                    village.addTroop(t, -1);
                }
            }
            syncCampEntities(level, village);
        }
    }

    public static void removeAllArmyEntities(ServerLevel level, UUID ownerId, BuildingInstance townHall) {
        if (townHall == null) return;
        Vec3 c = townHall.getCenter();
        AABB box = new AABB(c.x - 110, c.y - 32, c.z - 110, c.x + 110, c.y + 48, c.z + 110);
        for (AlliedTroopEntity entity : level.getEntitiesOfClass(AlliedTroopEntity.class, box)) {
            if (ownerId.equals(entity.getOwnerId())) {
                entity.discard();
            }
        }
    }

    private static List<BuildingInstance> getCompletedCamps(PlayerVillage village) {
        List<BuildingInstance> camps = new ArrayList<>();
        for (BuildingInstance b : village.getBuildings()) {
            if (b.getType().isArmyCamp() && b.getLevel() > 0) {
                camps.add(b);
            }
        }
        return camps;
    }

    private static BuildingInstance pickCompletedBarracks(PlayerVillage village) {
        for (BuildingInstance b : village.getBuildings()) {
            if (b.getType().isBarracks() && b.getLevel() > 0) {
                return b;
            }
        }
        return null;
    }

    private static Vec3 computeCampSlot(BuildingInstance camp, int slotIndex) {
        double angle = slotIndex * 2.3999632; // golden angle for tidy even spread around campfire
        double radius = 1.45 + (slotIndex % 3) * 0.35;
        return new Vec3(
                camp.getOrigin().getX() + 2.5 + Math.cos(angle) * radius,
                camp.getOrigin().getY() + 1.0,
                camp.getOrigin().getZ() + 2.5 + Math.sin(angle) * radius
        );
    }

    private static Vec3 computeAirCampSlot(BuildingInstance camp) {
        return new Vec3(camp.getOrigin().getX() + camp.getType().getSizeX() * 0.5,
                camp.getOrigin().getY() + 1.0,
                camp.getOrigin().getZ() + camp.getType().getSizeZ() * 0.5);
    }

    private static void spawnTrainedTroopFromBarracks(ServerLevel level, PlayerVillage village, TroopType type) {
        if (type.isHero()) {
            spawnHeroEntity(level, village, type);
            return;
        }
        BuildingInstance barracks = pickCompletedBarracks(village);
        if (barracks != null) {
            Vec3 door = new Vec3(barracks.getOrigin().getX() + 2.5, barracks.getOrigin().getY() + 1.4, barracks.getOrigin().getZ() + 4.8);
            VillageFx.spawnParticles(level, ParticleTypes.HAPPY_VILLAGER, door.x, door.y, door.z, 5, 0.3, 0.3, 0.3, 0.02);
            VillageFx.playSound(level, door.x, door.y, door.z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.55F, 1.35F);
        }
        List<BuildingInstance> camps = getCompletedCamps(village);
        BuildingInstance th = village.getTownHall();
        if (camps.isEmpty() || th == null || !level.isLoaded(th.getOrigin())) return;

        List<AlliedTroopEntity> existing = findVillageTroops(level, village.getOwnerId(), th);
        if (existing.size() >= MAX_VISIBLE_TROOPS_PER_VILLAGE) {
            return;
        }
        BuildingInstance camp = camps.get(existing.size() % camps.size());
        Vec3 home = type.isAirUnit() ? computeAirCampSlot(camp) : computeCampSlot(camp, existing.size());
        Vec3 spawn = (barracks != null && level.isLoaded(barracks.getOrigin()))
                ? new Vec3(barracks.getOrigin().getX() + 2.5, barracks.getOrigin().getY() + 1.0, barracks.getOrigin().getZ() + 5.2)
                : home;

        AlliedTroopEntity entity = ModEntities.ALLIED_TROOP.get().create(level);
        if (entity != null) {
            entity.moveTo(spawn.x, spawn.y, spawn.z, 0.0F, 0.0F);
            entity.configure(village.getOwnerId(), camp.getId(), type, village.getTroopLevel(type), home);
            level.addFreshEntity(entity);
        }
    }

    private static void refreshTroopEntityLevels(ServerLevel level, PlayerVillage village, TroopType type, int newLevel) {
        BuildingInstance th = village.getTownHall();
        if (th == null) return;
        for (AlliedTroopEntity entity : findVillageTroops(level, village.getOwnerId(), th)) {
            if (entity.getTroopType() == type) {
                entity.updateLevel(newLevel);
            }
        }
    }

    public static void syncCampEntities(ServerLevel level, PlayerVillage village) {
        BuildingInstance th = village.getTownHall();
        if (th == null || !level.isLoaded(th.getOrigin())) return;

        List<BuildingInstance> camps = getCompletedCamps(village);
        List<AlliedTroopEntity> existing = findVillageTroops(level, village.getOwnerId(), th).stream()
                .filter(e -> !e.getTroopType().isHero()).toList();
        if (camps.isEmpty()) {
            for (AlliedTroopEntity e : existing) e.discard();
            return;
        }

        // Compute target visible count per troop type (capped for smooth performance)
        int totalOwned = 0;
        for (TroopType t : TroopType.values()) if (!t.isHero()) totalOwned += village.getTroopCount(t);
        EnumMap<TroopType, Integer> desired = new EnumMap<>(TroopType.class);
        for (TroopType t : TroopType.values()) {
            if (t.isHero()) continue;
            int owned = village.getTroopCount(t);
            if (owned <= 0) continue;
            int vis = totalOwned <= MAX_VISIBLE_TROOPS_PER_VILLAGE
                    ? owned
                    : Math.max(1, (int) Math.round((owned * (double) MAX_VISIBLE_TROOPS_PER_VILLAGE) / totalOwned));
            desired.put(t, vis);
        }

        EnumMap<TroopType, Integer> present = new EnumMap<>(TroopType.class);
        List<AlliedTroopEntity> kept = new ArrayList<>();
        for (AlliedTroopEntity e : existing) {
            TroopType t = e.getTroopType();
            int cur = present.getOrDefault(t, 0);
            int want = desired.getOrDefault(t, 0);
            boolean campStillExists = camps.stream().anyMatch(c -> c.getId().equals(e.getCampId()));
            if (cur < want) {
                present.put(t, cur + 1);
                e.updateLevel(village.getTroopLevel(t));
                BuildingInstance assignedCamp = campStillExists
                        ? camps.stream().filter(c -> c.getId().equals(e.getCampId())).findFirst().orElse(camps.get(0))
                        : camps.get(kept.size() % camps.size());
                Vec3 assignedHome = t.isAirUnit()
                        ? computeAirCampSlot(assignedCamp)
                        : computeCampSlot(assignedCamp, kept.size());
                if (!campStillExists) {
                    e.configure(village.getOwnerId(), assignedCamp.getId(), t, village.getTroopLevel(t), assignedHome);
                } else if (t.isAirUnit()) {
                    // Re-target saved balloons to the middle of their camp so they drift back and hover overhead.
                    e.setHome(assignedHome);
                }
                kept.add(e);
            } else {
                e.discard();
            }
        }

        int slot = kept.size();
        for (TroopType t : TroopType.values()) {
            if (t.isHero()) continue;
            int want = desired.getOrDefault(t, 0);
            int cur = present.getOrDefault(t, 0);
            for (int i = cur; i < want && slot < MAX_VISIBLE_TROOPS_PER_VILLAGE; i++, slot++) {
                BuildingInstance camp = camps.get(slot % camps.size());
                if (!level.isLoaded(camp.getOrigin())) continue;
                Vec3 home = t.isAirUnit() ? computeAirCampSlot(camp) : computeCampSlot(camp, slot);
                Vec3 spawn = home;
                if (t.isAirUnit()) {
                    BuildingInstance barracks = pickCompletedBarracks(village);
                    if (barracks != null && level.isLoaded(barracks.getOrigin())) {
                        spawn = new Vec3(barracks.getOrigin().getX() + 2.5,
                                barracks.getOrigin().getY() + 2.0,
                                barracks.getOrigin().getZ() + 2.5);
                    }
                }
                AlliedTroopEntity entity = ModEntities.ALLIED_TROOP.get().create(level);
                if (entity != null) {
                    entity.moveTo(spawn.x, spawn.y, spawn.z, level.random.nextFloat() * 360.0F, 0.0F);
                    entity.configure(village.getOwnerId(), camp.getId(), t, village.getTroopLevel(t), home);
                    level.addFreshEntity(entity);
                }
            }
        }
    }

    private static BuildingInstance findHeroAltar(PlayerVillage village, TroopType hero) {
        BuildingType type = hero == TroopType.BARBARIAN_KING ? BuildingType.BARBARIAN_KING_ALTAR
                : BuildingType.ARCHER_QUEEN_ALTAR;
        return village.getBuildings().stream().filter(b -> b.getType() == type && b.getLevel() > 0).findFirst().orElse(null);
    }

    private static Vec3 computeHeroHome(BuildingInstance altar) {
        // Keep the defender outside the 3x3 altar footprint; patrol destinations use this as their anchor.
        return new Vec3(altar.getOrigin().getX() + 1.5, altar.getOrigin().getY() + 1.0,
                altar.getOrigin().getZ() + 3.35);
    }

    private static void spawnHeroEntity(ServerLevel level, PlayerVillage village, TroopType hero) {
        BuildingInstance altar = findHeroAltar(village, hero);
        if (altar == null || !level.isLoaded(altar.getOrigin())) return;
        Vec3 home = computeHeroHome(altar);
        AlliedTroopEntity entity = ModEntities.ALLIED_TROOP.get().create(level);
        if (entity != null) {
            entity.moveTo(home.x, home.y, home.z, level.random.nextFloat() * 360.0F, 0.0F);
            entity.configure(village.getOwnerId(), altar.getId(), hero, village.getTroopLevel(hero), home);
            level.addFreshEntity(entity);
        }
    }

    public static void syncHeroEntities(ServerLevel level, PlayerVillage village) {
        BuildingInstance th = village.getTownHall();
        if (th == null || !level.isLoaded(th.getOrigin())) return;
        List<AlliedTroopEntity> troops = findVillageTroops(level, village.getOwnerId(), th);
        for (TroopType hero : List.of(TroopType.BARBARIAN_KING, TroopType.ARCHER_QUEEN)) {
            BuildingInstance altar = findHeroAltar(village, hero);
            List<AlliedTroopEntity> owned = troops.stream().filter(e -> e.getTroopType() == hero).toList();
            if (altar == null) {
                village.setTroopCount(hero, 0);
                owned.forEach(AlliedTroopEntity::discard);
                continue;
            }
            village.setTroopCount(hero, 1);
            village.setTroopLevel(hero, Math.min(hero.getMaxLevel(), altar.getLevel()));
            AlliedTroopEntity defender = owned.isEmpty() ? null : owned.get(0);
            for (int i = 1; i < owned.size(); i++) owned.get(i).discard();
            if (defender == null) {
                spawnHeroEntity(level, village, hero);
            } else {
                Vec3 home = computeHeroHome(altar);
                defender.configure(village.getOwnerId(), altar.getId(), hero, village.getTroopLevel(hero), home);
            }
        }
    }

    private static List<AlliedTroopEntity> findVillageTroops(ServerLevel level, UUID ownerId, BuildingInstance th) {
        Vec3 c = th.getCenter();
        AABB box = new AABB(c.x - 110, c.y - 32, c.z - 110, c.x + 110, c.y + 48, c.z + 110);
        return level.getEntitiesOfClass(AlliedTroopEntity.class, box,
                e -> e.isAlive() && ownerId.equals(e.getOwnerId()));
    }
}
