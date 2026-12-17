package com.zottaks.clashcraft.village;

import com.zottaks.clashcraft.battle.BattleDimensions;
import com.zottaks.clashcraft.battle.BattleService;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.config.ClashCraftConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class VillageEvents {

    private VillageEvents() {
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            VillageService.tickLevel(serverLevel);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        BattleService.tickServer(event.getServer());
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        BattleService.onServerStopping(event.getServer());
        VillageChunkLoader.releaseAll(event.getServer());
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BattleService.onPlayerLogin(player);
            VillageService.syncPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            BattleService.onPlayerLogout(player);
            VillageChunkLoader.release(player.getServer(), player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (!BattleService.isInBattle(player.getUUID())) {
                VillageChunkLoader.release(player.getServer(), player.getUUID());
            }
            VillageService.syncPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            VillageService.syncPlayer(player);
        }
    }

    @SubscribeEvent
    public static void onPlayLevelSoundAtPos(PlayLevelSoundEvent.AtPosition event) {
        if (event.getLevel() instanceof ServerLevel sl && event.getSound() != null) {
            Vec3 p = event.getPosition();
            VillageFx.forwardAmbientBaseSound(sl, p.x, p.y, p.z, event.getSound(), event.getSource(),
                    event.getNewVolume(), event.getNewPitch());
        }
    }

    @SubscribeEvent
    public static void onPlayLevelSoundAtEntity(PlayLevelSoundEvent.AtEntity event) {
        if (event.getLevel() instanceof ServerLevel sl && event.getSound() != null) {
            Entity e = event.getEntity();
            VillageFx.forwardAmbientBaseSound(sl, e.getX(), e.getY(), e.getZ(), event.getSound(), event.getSource(),
                    event.getNewVolume(), event.getNewPitch());
        }
    }

    @SubscribeEvent
    public static void onLivingDamage(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && BattleService.isInBattle(player.getUUID())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onMobSpawnPositionCheck(MobSpawnEvent.PositionCheck event) {
        if (!(event.getLevel() instanceof ServerLevel sl) || sl.dimension().equals(BattleDimensions.BATTLEFIELD)) {
            return;
        }
        MobSpawnType spawnType = event.getSpawnType();
        if (spawnType != MobSpawnType.NATURAL
                && spawnType != MobSpawnType.PATROL
                && spawnType != MobSpawnType.REINFORCEMENT
                && spawnType != MobSpawnType.JOCKEY
                && spawnType != MobSpawnType.EVENT
                && spawnType != MobSpawnType.STRUCTURE) {
            return;
        }
        Mob mob = event.getEntity();
        double x = event.getX();
        double y = event.getY();
        double z = event.getZ();
        VillageSavedData data = VillageSavedData.get(sl);
        for (PlayerVillage village : data.getAllVillages()) {
            BuildingInstance th = village.getTownHall();
            if (th != null
                    && VillageTerritory.isInsideVillageBorder(th, x, z)
                    && VillageTerritory.isInsideBarrierHeight(th, y)
                    && !VillageTerritory.isMobAllowedInsideVillage(mob, village.getOwnerId(), true)) {
                event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onEnderTeleport(EntityTeleportEvent.EnderEntity event) {
        if (!(event.getEntity().level() instanceof ServerLevel sl) || sl.dimension().equals(BattleDimensions.BATTLEFIELD)) {
            return;
        }
        if (!(event.getEntity() instanceof Mob mob)) {
            return;
        }
        double tx = event.getTargetX();
        double ty = event.getTargetY();
        double tz = event.getTargetZ();
        VillageSavedData data = VillageSavedData.get(sl);
        for (PlayerVillage village : data.getAllVillages()) {
            BuildingInstance th = village.getTownHall();
            if (th != null
                    && VillageTerritory.isInsideVillageBorder(th, tx, tz)
                    && VillageTerritory.isInsideBarrierHeight(th, ty)
                    && !VillageTerritory.isMobAllowedInsideVillage(mob, village.getOwnerId(), true)) {
                event.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (serverLevel.dimension().equals(BattleDimensions.BATTLEFIELD)
                || (event.getPlayer() != null && BattleService.isInBattle(event.getPlayer().getUUID()))) {
            event.setCanceled(true);
            return;
        }
        VillageSavedData data = VillageSavedData.get(serverLevel);
        boolean protectedBlock = VillageTerritory.isBaseSkinProtectedBlock(data, event.getPos())
                || (ClashCraftConfig.COMMON.protectBuildings.get() && data.isProtected(event.getPos()));
        if (protectedBlock) {
            event.setCanceled(true);
            if (event.getPlayer() instanceof ServerPlayer player) {
                player.displayClientMessage(Component.translatable("msg.clashcraft.protected"), true);
            }
        }
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (serverLevel.dimension().equals(BattleDimensions.BATTLEFIELD)
                || (event.getEntity() != null && BattleService.isInBattle(event.getEntity().getUUID()))) {
            event.setCanceled(true);
            return;
        }
        VillageSavedData data = VillageSavedData.get(serverLevel);
        boolean protectedBlock = VillageTerritory.isBaseSkinProtectedBlock(data, event.getPos())
                || (ClashCraftConfig.COMMON.protectBuildings.get() && data.isProtected(event.getPos()));
        if (protectedBlock) {
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer player) {
                player.displayClientMessage(Component.translatable("msg.clashcraft.protected"), true);
            }
        }
    }

    @SubscribeEvent
    public static void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (serverLevel.dimension().equals(BattleDimensions.BATTLEFIELD)) {
            event.getAffectedBlocks().clear();
            return;
        }
        VillageSavedData data = VillageSavedData.get(serverLevel);
        boolean protectBuildings = ClashCraftConfig.COMMON.protectBuildings.get();
        event.getAffectedBlocks().removeIf(pos -> VillageTerritory.isBaseSkinProtectedBlock(data, pos)
                || (protectBuildings && data.isProtected(pos)));
    }
}
