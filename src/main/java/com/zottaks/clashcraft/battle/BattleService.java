package com.zottaks.clashcraft.battle;

import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.building.BuildingBuilder;
import com.zottaks.clashcraft.building.BuildingLevelStats;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.entity.AlliedTroopEntity;
import com.zottaks.clashcraft.entity.ArcherGarrisonEntity;
import com.zottaks.clashcraft.entity.WizardGarrisonEntity;
import com.zottaks.clashcraft.entity.MortarShellEntity;
import com.zottaks.clashcraft.network.SyncBattlePayload;
import com.zottaks.clashcraft.registry.ModEntities;
import com.zottaks.clashcraft.village.ArmyService;
import com.zottaks.clashcraft.village.DefenseService;
import com.zottaks.clashcraft.village.PlayerVillage;
import com.zottaks.clashcraft.village.VillageChunkLoader;
import com.zottaks.clashcraft.village.VillageFx;
import com.zottaks.clashcraft.village.VillageSavedData;
import com.zottaks.clashcraft.village.VillageService;
import com.zottaks.clashcraft.village.VillageTerritory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Coordinates Clash of Clans-style matchmaking attacks on temporary generated enemy bases:
 * finding/skipping bases, troop deployment, enemy building damage & rubble, loot extraction,
 * 0–3 star scoring, enemy tower defense, and safe return + cleanup.
 */
public final class BattleService {
    private static final int BATTLEFIELD_GROUND_Y = 63; // bedrock(0) + dirt(1..62) + grass(63)
    private static final int FALLBACK_GROUND_Y = 175;
    private static final int SLOT_SPACING = 512;
    private static final double PLAYER_HOVER_OFFSET_Y = 26.0;

    private static final Map<UUID, BattleSession> ACTIVE = new ConcurrentHashMap<>();
    private static final AtomicInteger NEXT_SLOT = new AtomicInteger(0);
    private static final Random RNG = new Random();

    private BattleService() {
    }

    public static boolean isInBattle(UUID playerId) {
        return ACTIVE.containsKey(playerId);
    }

    public static BattleSession getSession(UUID playerId) {
        return ACTIVE.get(playerId);
    }

    public static Collection<BattleSession> getAllSessions() {
        return ACTIVE.values();
    }

    public static int getSearchCost(int playerThLevel) {
        return switch (Math.max(1, playerThLevel)) {
            case 1 -> 25;
            case 2 -> 50;
            default -> 100;
        };
    }

    /**
     * Returns the player's home {@link ServerLevel} while they are away in the battlefield dimension.
     */
    public static ServerLevel getHomeLevel(ServerPlayer player) {
        BattleSession session = ACTIVE.get(player.getUUID());
        if (session != null && player.getServer() != null) {
            ServerLevel home = player.getServer().getLevel(session.homeDimension);
            if (home != null) return home;
        }
        return player.serverLevel();
    }

    public static void tryFindBattle(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null) return;

        BattleSession existing = ACTIVE.get(player.getUUID());
        ServerLevel homeLevel = existing != null ? server.getLevel(existing.homeDimension) : player.serverLevel();
        if (homeLevel == null) homeLevel = server.overworld();

        VillageSavedData homeData = VillageSavedData.get(homeLevel);
        PlayerVillage village = homeData.getOrCreate(player.getUUID());
        int thLevel = village.getTownHallLevel();
        if (thLevel < 1) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.need_th", true);
            return;
        }

        boolean isNextSkip = existing != null;
        if (isNextSkip && existing.phase != BattlePhase.SCOUTING) {
            return; // Cannot skip once fighting has started
        }
        if (village.getArmyUsed() <= 0) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.no_army", true);
            return;
        }

        int cost = isNextSkip ? getSearchCost(thLevel) : 0;
        if (cost > 0 && !village.canAfford(cost, 0L)) {
            VillageService.sendFeedback(player, "msg.clashcraft.err.no_resources", true);
            return;
        }
        if (cost > 0) {
            village.spend(cost, 0L);
            homeData.setDirty();
        }

        ServerLevel battleDim = server.getLevel(BattleDimensions.BATTLEFIELD);
        boolean fallback = (battleDim == null);
        ServerLevel battleLevel = fallback ? server.overworld() : battleDim;

        BattleSession session;
        if (existing != null) {
            ServerLevel prevLevel = server.getLevel(existing.battleDimension);
            if (prevLevel != null) {
                EnemyBaseGenerator.clearArena(prevLevel, existing.arenaCenterX, existing.arenaGroundY, existing.arenaCenterZ,
                        existing.isFallbackArena, false);
            }
            session = existing;
        } else {
            int slot = NEXT_SLOT.getAndIncrement();
            session = new BattleSession(
                    player.getUUID(),
                    slot,
                    homeLevel.dimension(),
                    battleLevel.dimension(),
                    fallback,
                    player.position(),
                    player.getYRot(),
                    player.getXRot(),
                    player.gameMode.getGameModeForPlayer(),
                    player.isInvulnerable(),
                    player.isInvisible(),
                    player.isNoGravity(),
                    player.getAbilities().mayfly,
                    player.getAbilities().flying
            );
            ACTIVE.put(player.getUUID(), session);
            // Persist safety return anchor in overworld SavedData in case the server crashes mid-raid
            VillageSavedData.get(server.overworld()).putBattleReturn(
                    player.getUUID(),
                    homeLevel.dimension(),
                    session.returnPos,
                    session.returnYaw,
                    session.returnPitch,
                    session.savedGameType
            );
            VillageChunkLoader.release(server, player.getUUID());
        }

        int baseX = fallback ? (180_000 + (session.slotIndex % 64) * SLOT_SPACING) : ((session.slotIndex % 64) * SLOT_SPACING);
        int baseZ = fallback ? 180_000 : 0;
        int groundY = fallback ? FALLBACK_GROUND_Y : BATTLEFIELD_GROUND_Y;
        BlockPos thOrigin = new BlockPos(baseX - BuildingType.TOWN_HALL.getSizeX() / 2, groundY, baseZ - BuildingType.TOWN_HALL.getSizeZ() / 2);

        int enemyTh = pickEnemyTownHallLevel(thLevel);
        int nameIdx = RNG.nextInt(BattleSession.ENEMY_NAME_COUNT);
        session.resetArenaState(thOrigin, enemyTh, nameIdx, getSearchCost(thLevel));
        EnemyBaseGenerator.generate(battleLevel, session, enemyTh, RNG.nextLong());
        session.phaseEndTick = battleLevel.getGameTime() + 20L * BattleSession.SCOUT_SECONDS;

        // Place player safely suspended above the center of the enemy base so client chunks stay loaded
        double hoverX = session.arenaCenterX + 0.5;
        double hoverY = session.arenaGroundY + PLAYER_HOVER_OFFSET_Y;
        double hoverZ = session.arenaCenterZ + 0.5;
        if (!isNextSkip || player.serverLevel() != battleLevel) {
            player.teleportTo(battleLevel, hoverX, hoverY, hoverZ, Set.of(), 0.0F, 0.0F);
        } else {
            player.teleportTo(hoverX, hoverY, hoverZ);
        }
        applyBattlePlayerProtection(player);

        syncBattle(player, session, battleLevel);
        VillageService.syncPlayer(player);
    }

    public static void tryDeployTroop(ServerPlayer player, TroopType troop, double x, double z) {
        if (troop == null) return;
        MinecraftServer server = player.getServer();
        BattleSession session = ACTIVE.get(player.getUUID());
        if (server == null || session == null) return;
        if (session.phase != BattlePhase.SCOUTING && session.phase != BattlePhase.FIGHTING) return;

        ServerLevel battleLevel = server.getLevel(session.battleDimension);
        ServerLevel homeLevel = server.getLevel(session.homeDimension);
        if (battleLevel == null || homeLevel == null) return;

        if (!session.canDeployAt(x, z)) {
            VillageService.sendFeedback(player, "msg.clashcraft.battle.cant_deploy", true);
            return;
        }

        VillageSavedData homeData = VillageSavedData.get(homeLevel);
        PlayerVillage village = homeData.getOrCreate(player.getUUID());
        if (village.getTroopCount(troop) <= 0) {
            return;
        }

        village.addTroop(troop, -1);
        homeData.setDirty();
        session.deployedTroops[troop.ordinal()]++;

        if (session.phase == BattlePhase.SCOUTING) {
            session.phase = BattlePhase.FIGHTING;
            session.phaseEndTick = battleLevel.getGameTime() + 20L * BattleSession.FIGHT_SECONDS;
        }

        double spawnY = session.arenaGroundY + 1.0;
        AlliedTroopEntity entity = ModEntities.ALLIED_TROOP.get().create(battleLevel);
        if (entity != null) {
            entity.moveTo(x, spawnY, z, RNG.nextFloat() * 360.0F, 0.0F);
            entity.configureForBattle(player.getUUID(), troop, village.getTroopLevel(troop),
                    new Vec3(session.arenaCenterX + 0.5, spawnY, session.arenaCenterZ + 0.5));
            battleLevel.addFreshEntity(entity);
        }

        VillageFx.spawnParticles(battleLevel, ParticleTypes.CLOUD, x, spawnY + 0.6, z, 6, 0.25, 0.25, 0.25, 0.03);
        VillageFx.playSound(battleLevel, x, spawnY, z, SoundEvents.CHICKEN_EGG, SoundSource.PLAYERS, 0.55F, 1.35F);

        session.dirtySync = true;
        VillageService.syncPlayer(player);
        syncBattle(player, session, battleLevel);
    }

    public static void damageBuilding(ServerLevel level, BattleSession session, BattleBuilding b, float damage, Vec3 hitPos) {
        if (session == null || b == null || b.isDestroyed() || session.phase != BattlePhase.FIGHTING) return;
        MinecraftServer server = level.getServer();
        ServerLevel homeLevel = server.getLevel(session.homeDimension);
        if (homeLevel == null) return;

        int dmgInt = Math.max(1, Math.round(damage));
        int prevHp = b.getHp();
        int newHp = Math.max(0, prevHp - dmgInt);
        int dealt = prevHp - newHp;
        b.setHp(newHp);

        boolean justDestroyed = (newHp == 0);
        int goldGain = justDestroyed
                ? b.takeGoldDelta(b.getTotalGoldLoot())
                : b.takeGoldDelta((int) Math.floor((dealt / (double) b.getMaxHp()) * b.getTotalGoldLoot()));
        int elixirGain = justDestroyed
                ? b.takeElixirDelta(b.getTotalElixirLoot())
                : b.takeElixirDelta((int) Math.floor((dealt / (double) b.getMaxHp()) * b.getTotalElixirLoot()));

        VillageSavedData homeData = VillageSavedData.get(homeLevel);
        PlayerVillage village = homeData.getOrCreate(session.playerId);
        if (goldGain > 0) {
            village.addGoldClamped(goldGain);
            village.addCollectedGoldStat(goldGain);
            session.goldLooted += goldGain;
            VillageFx.spawnParticles(level, ParticleTypes.WAX_ON, hitPos.x, hitPos.y + 0.4, hitPos.z, 3, 0.3, 0.3, 0.3, 0.04);
        }
        if (elixirGain > 0) {
            village.addElixirClamped(elixirGain);
            village.addCollectedElixirStat(elixirGain);
            session.elixirLooted += elixirGain;
            VillageFx.spawnParticles(level, ParticleTypes.PORTAL, hitPos.x, hitPos.y + 0.4, hitPos.z, 3, 0.3, 0.3, 0.3, 0.04);
        }
        if (goldGain > 0 || elixirGain > 0) {
            homeData.setDirty();
        }

        if (justDestroyed) {
            BuildingBuilder.placeRubble(level, b.getOrigin(), b.getType());
            if (b.getType() == BuildingType.ARCHER_TOWER) {
                removeBattleArcher(level, b);
            }
            Vec3 c = b.getCenter();
            VillageFx.spawnParticles(level, ParticleTypes.EXPLOSION, c.x, c.y, c.z, b.getType().isWall() ? 1 : 3, 0.8, 0.6, 0.8, 0.02);
            VillageFx.spawnParticles(level, ParticleTypes.CLOUD, c.x, b.getOrigin().getY() + 1.2, c.z, b.getType().isWall() ? 6 : 20, 0.9, 0.6, 0.9, 0.05);
            VillageFx.playSound(level, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS,
                    b.getType().isWall() ? 0.45F : 0.95F, 0.95F + RNG.nextFloat() * 0.2F);

            int oldStars = session.stars;
            session.recomputeTotalsAndProgress();
            ServerPlayer owner = server.getPlayerList().getPlayer(session.playerId);
            if (session.stars > oldStars && owner != null) {
                VillageFx.playSound(level, session.arenaCenterX + 0.5, session.arenaGroundY + 8.0, session.arenaCenterZ + 0.5,
                        SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.95F, 1.05F);
            }
            if (session.destructionPercent >= 100) {
                finishBattle(server, session, level, owner);
            } else if (owner != null) {
                VillageService.syncPlayer(owner);
                syncBattle(owner, session, level);
            }
        }
        session.dirtySync = true;
    }

    public static void tryEndBattle(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        BattleSession session = ACTIVE.get(player.getUUID());
        if (server == null || session == null) return;
        if (session.phase == BattlePhase.SCOUTING) {
            tryReturnHome(player);
            return;
        }
        if (session.phase == BattlePhase.FIGHTING) {
            ServerLevel battleLevel = server.getLevel(session.battleDimension);
            finishBattle(server, session, battleLevel, player);
        }
    }

    public static void tryReturnHome(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        BattleSession session = ACTIVE.remove(player.getUUID());
        if (server == null) return;
        if (session == null) {
            recoverOrphanedBattlePlayer(player);
            return;
        }

        if (session.phase == BattlePhase.FIGHTING && !session.rewardsRecorded) {
            ServerLevel bl = server.getLevel(session.battleDimension);
            recordBattleRewards(server, session, player);
            if (bl != null) {
                EnemyBaseGenerator.clearArena(bl, session.arenaCenterX, session.arenaGroundY, session.arenaCenterZ, session.isFallbackArena, true);
            }
        } else {
            ServerLevel bl = server.getLevel(session.battleDimension);
            if (bl != null) {
                EnemyBaseGenerator.clearArena(bl, session.arenaCenterX, session.arenaGroundY, session.arenaCenterZ, session.isFallbackArena, true);
            }
        }

        ServerLevel homeLevel = server.getLevel(session.homeDimension);
        if (homeLevel == null) homeLevel = server.overworld();

        restoreBattlePlayerProtection(player, session);
        player.teleportTo(homeLevel, session.returnPos.x, session.returnPos.y, session.returnPos.z, Set.of(), session.returnYaw, session.returnPitch);
        VillageSavedData.get(server.overworld()).removeBattleReturn(player.getUUID());

        // Reconcile remaining troops around home Army Camps
        PlayerVillage homeVillage = VillageSavedData.get(homeLevel).getIfPresent(player.getUUID());
        if (homeVillage != null) {
            ArmyService.syncCampEntities(homeLevel, homeVillage);
        }

        PacketDistributor.sendToPlayer(player, SyncBattlePayload.inactive());
        VillageService.syncPlayer(player);
    }

    public static void onPlayerLogout(ServerPlayer player) {
        if (ACTIVE.containsKey(player.getUUID())) {
            tryReturnHome(player);
        }
    }

    public static void onPlayerLogin(ServerPlayer player) {
        recoverOrphanedBattlePlayer(player);
    }

    public static void recoverOrphanedBattlePlayer(ServerPlayer player) {
        MinecraftServer server = player.getServer();
        if (server == null || ACTIVE.containsKey(player.getUUID())) return;
        VillageSavedData overworldData = VillageSavedData.get(server.overworld());
        VillageSavedData.BattleReturnRecord rec = overworldData.removeBattleReturn(player.getUUID());
        if (rec != null) {
            ServerLevel home = server.getLevel(rec.dimension());
            if (home == null) home = server.overworld();
            player.setInvulnerable(false);
            player.setInvisible(false);
            player.setNoGravity(false);
            boolean canFly = rec.gameType().isCreative() || rec.gameType() == GameType.SPECTATOR;
            player.getAbilities().mayfly = canFly;
            player.getAbilities().flying = false;
            player.onUpdateAbilities();
            player.teleportTo(home, rec.pos().x, rec.pos().y, rec.pos().z, Set.of(), rec.yaw(), rec.pitch());
            PacketDistributor.sendToPlayer(player, SyncBattlePayload.inactive());
        } else if (player.serverLevel().dimension().equals(BattleDimensions.BATTLEFIELD)) {
            BlockPos spawn = server.overworld().getSharedSpawnPos();
            player.setInvulnerable(false);
            player.setInvisible(false);
            player.setNoGravity(false);
            player.teleportTo(server.overworld(), spawn.getX() + 0.5, spawn.getY() + 1.0, spawn.getZ() + 0.5, Set.of(), 0.0F, 0.0F);
        }
    }

    public static void onServerStopping(MinecraftServer server) {
        for (UUID id : new ArrayList<>(ACTIVE.keySet())) {
            BattleSession s = ACTIVE.remove(id);
            if (s != null) {
                ServerLevel bl = server.getLevel(s.battleDimension);
                if (bl != null) {
                    EnemyBaseGenerator.clearArena(bl, s.arenaCenterX, s.arenaGroundY, s.arenaCenterZ, s.isFallbackArena, true);
                }
            }
        }
    }

    public static void tickServer(MinecraftServer server) {
        if (ACTIVE.isEmpty()) return;
        for (BattleSession session : new ArrayList<>(ACTIVE.values())) {
            ServerLevel battleLevel = server.getLevel(session.battleDimension);
            ServerPlayer player = server.getPlayerList().getPlayer(session.playerId);
            if (battleLevel == null || player == null) continue;

            // Keep player parked above arena center so chunks remain tracked & they can't fall
            double hx = session.arenaCenterX + 0.5;
            double hy = session.arenaGroundY + PLAYER_HOVER_OFFSET_Y;
            double hz = session.arenaCenterZ + 0.5;
            if (player.distanceToSqr(hx, hy, hz) > 4.0) {
                player.setDeltaMovement(Vec3.ZERO);
                player.teleportTo(hx, hy, hz);
            }

            long now = battleLevel.getGameTime();
            if (session.phase == BattlePhase.SCOUTING && now >= session.phaseEndTick) {
                session.phase = BattlePhase.FIGHTING;
                session.phaseEndTick = now + 20L * BattleSession.FIGHT_SECONDS;
                session.dirtySync = true;
            } else if (session.phase == BattlePhase.FIGHTING) {
                tickEnemyDefenses(battleLevel, session, now);
                if (now >= session.phaseEndTick) {
                    finishBattle(server, session, battleLevel, player);
                } else if (now % 10L == 0L) {
                    ServerLevel homeLevel = server.getLevel(session.homeDimension);
                    PlayerVillage v = homeLevel != null ? VillageSavedData.get(homeLevel).getIfPresent(session.playerId) : null;
                    int remainingInArmy = v != null ? v.getArmyUsed() : 0;
                    if (remainingInArmy <= 0 && findAliveAttackers(battleLevel, session).isEmpty()) {
                        finishBattle(server, session, battleLevel, player);
                    }
                }
            }

            if (session.dirtySync && now % 5L == 0L) {
                session.dirtySync = false;
                syncBattle(player, session, battleLevel);
                if (session.phase == BattlePhase.FIGHTING) {
                    VillageService.syncPlayer(player);
                }
            }
        }
    }

    private static void finishBattle(MinecraftServer server, BattleSession session, ServerLevel battleLevel, ServerPlayer player) {
        if (session.phase == BattlePhase.ENDED) return;
        session.phase = BattlePhase.ENDED;
        session.recomputeTotalsAndProgress();
        recordBattleRewards(server, session, player);
        if (battleLevel != null) {
            // Despawn surviving attackers from temporary arena (deployed troops are consumed as in CoC)
            for (AlliedTroopEntity e : findAliveAttackers(battleLevel, session)) {
                e.discard();
            }
            VillageFx.playSound(battleLevel, session.arenaCenterX + 0.5, session.arenaGroundY + 8.0, session.arenaCenterZ + 0.5,
                    session.stars > 0 ? SoundEvents.PLAYER_LEVELUP : SoundEvents.VILLAGER_NO,
                    SoundSource.PLAYERS, 1.0F, session.stars > 0 ? 1.1F : 0.85F);
            if (player != null) {
                syncBattle(player, session, battleLevel);
            }
        }
        if (player != null) {
            VillageService.syncPlayer(player);
        }
    }

    private static void recordBattleRewards(MinecraftServer server, BattleSession session, ServerPlayer player) {
        if (session.rewardsRecorded) return;
        session.rewardsRecorded = true;
        if (session.stars <= 0) return;
        ServerLevel home = server.getLevel(session.homeDimension);
        if (home == null) return;
        VillageSavedData data = VillageSavedData.get(home);
        PlayerVillage v = data.getOrCreate(session.playerId);
        v.incrementBattlesWon();
        v.addBattleStars(session.stars);
        data.setDirty();
        VillageService.checkAchievements(data, v, player);
    }

    private static void tickEnemyDefenses(ServerLevel level, BattleSession session, long now) {
        List<AlliedTroopEntity> attackers = findAliveAttackers(level, session);
        if (attackers.isEmpty()) return;

        for (BattleBuilding b : session.buildings) {
            if (b.isDestroyed() || !b.getType().isDefense()) continue;
            BuildingLevelStats stats = b.getType().getStats(b.getLevel());
            if (b.getType() == BuildingType.AIR_SWEEPER) {
                if (now - b.getLastFireTick() < stats.attackCooldownTicks()) continue;
                List<AlliedTroopEntity> airAttackers = attackers.stream()
                        .filter(e -> e.isAlive() && e.getTroopType().isAirUnit()).toList();
                if (DefenseService.repelAirUnits(level, b.getOrigin(), b.getRotation(), stats, airAttackers)) {
                    b.setLastFireTick(now);
                }
                continue;
            }
            if (now - b.getLastFireTick() < stats.attackCooldownTicks()) continue;

            double minRange = stats.minAttackRange();
            double minRangeSqr = minRange * minRange;
            double range = b.getType().isTrap() ? 2.0 : stats.attackRange();
            double rangeSqr = range * range;
            Vec3 muzzle = new Vec3(
                    b.getOrigin().getX() + b.getType().getSizeX() * 0.5,
                    b.getOrigin().getY() + (b.getType() == BuildingType.MORTAR ? b.getHeight() + 0.15 : b.getHeight() - 0.3),
                    b.getOrigin().getZ() + b.getType().getSizeZ() * 0.5
            );
            AlliedTroopEntity target = attackers.stream()
                    .filter(e -> {
                        if (!e.isAlive()) return false;
                        boolean airborne = e.getTroopType().isAirUnit();
                        if (b.getType().targetsOnlyAir() && !airborne) return false;
                        if (!stats.targetsAir() && airborne) return false;
                        double d2 = e.distanceToSqr(muzzle.x, e.getY(), muzzle.z);
                        return d2 >= minRangeSqr && d2 <= rangeSqr;
                    })
                    .min(Comparator.comparingDouble(e -> e.distanceToSqr(muzzle)))
                    .orElse(null);
            if (target == null) continue;

            b.setLastFireTick(now);
            if (b.getType() == BuildingType.MORTAR) {
                MortarShellEntity.launch(level, muzzle, target.position(),
                        stats.attackDamage() * 0.72F, stats.splashRadius(), b.getLevel(), true, session.playerId);
                continue;
            }
            Vec3 impact = target.getEyePosition();
            switch (b.getType()) {
                case AIR_DEFENSE -> {
                    spawnTrail(level, muzzle, impact, ParticleTypes.FIREWORK, 14, 0.4);
                    VillageFx.playSound(level, muzzle.x, muzzle.y, muzzle.z,
                            SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 0.8F, 1.0F);
                }
                case MINE -> {
                    VillageFx.spawnParticles(level, ParticleTypes.EXPLOSION, impact.x, impact.y, impact.z,
                            2, 0.25, 0.2, 0.25, 0.02);
                    VillageFx.spawnParticles(level, ParticleTypes.FLAME, impact.x, impact.y, impact.z,
                            16, 1.0, 0.35, 1.0, 0.06);
                    VillageFx.playSound(level, impact.x, impact.y, impact.z,
                            SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.85F, 1.2F);
                }
                case CANNON -> {
                    spawnTrail(level, muzzle, impact, ParticleTypes.SMOKE, 9, 0.35);
                    VillageFx.spawnParticles(level, ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 5, 0.15, 0.15, 0.15, 0.04);
                    VillageFx.spawnParticles(level, ParticleTypes.EXPLOSION, impact.x, impact.y, impact.z, 1, 0, 0, 0, 0);
                    VillageFx.playSound(level, muzzle.x, muzzle.y, muzzle.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 0.85F, 0.65F);
                }
                case ARCHER_TOWER -> {
                    aimBattleArcher(level, b, impact);
                    spawnTrail(level, muzzle, impact, ParticleTypes.CRIT, 10, 0.6);
                    VillageFx.playSound(level, muzzle.x, muzzle.y, muzzle.z, SoundEvents.ARROW_SHOOT, SoundSource.BLOCKS, 0.8F, 1.25F);
                }
                case WIZARD_TOWER -> {
                    aimBattleWizard(level, b, impact);
                    spawnTrail(level, muzzle, impact, ParticleTypes.WITCH, 12, 0.55);
                    VillageFx.spawnParticles(level, ParticleTypes.DRAGON_BREATH, impact.x, impact.y, impact.z, 12, 0.85, 0.4, 0.85, 0.03);
                    VillageFx.playSound(level, muzzle.x, muzzle.y, muzzle.z, SoundEvents.EVOKER_CAST_SPELL, SoundSource.BLOCKS, 0.85F, 1.35F);
                }
                default -> { }
            }

            DamageSource src = b.getType() == BuildingType.WIZARD_TOWER
                    ? level.damageSources().magic()
                    : level.damageSources().generic();
            // Slightly gentle enemy damage so a fresh army feels rewarding and fun like CoC
            float dmg = stats.attackDamage() * 0.72F;
            if (stats.splashRadius() > 0.0) {
                double r2 = stats.splashRadius() * stats.splashRadius();
                for (AlliedTroopEntity a : attackers) {
                    if (a.isAlive() && a.getEyePosition().distanceToSqr(impact) <= r2) {
                        a.invulnerableTime = 0;
                        a.hurt(src, dmg);
                    }
                }
            } else {
                target.invulnerableTime = 0;
                target.hurt(src, dmg);
            }
            if (b.getType().isTrap()) {
                b.setDestroyed(true); // traps are consumed after their single detonation
            }
        }
    }

    private static List<AlliedTroopEntity> findAliveAttackers(ServerLevel level, BattleSession session) {
        int r = VillageTerritory.BORDER_HALF + 16;
        AABB box = new AABB(session.arenaCenterX - r, session.arenaGroundY - 6, session.arenaCenterZ - r,
                session.arenaCenterX + r, session.arenaGroundY + 24, session.arenaCenterZ + r);
        return level.getEntitiesOfClass(AlliedTroopEntity.class, box,
                e -> e.isAlive() && session.playerId.equals(e.getBattleAttackerId()));
    }

    private static void aimBattleWizard(ServerLevel level, BattleBuilding tower, Vec3 target) {
        AABB box = new AABB(tower.getOrigin()).inflate(3.0, 10.0, 3.0);
        for (WizardGarrisonEntity mage : level.getEntitiesOfClass(WizardGarrisonEntity.class, box)) {
            if (tower.getId().equals(mage.getTowerId())) {
                mage.aimAndShootAt(target);
                break;
            }
        }
    }

    private static void aimBattleArcher(ServerLevel level, BattleBuilding tower, Vec3 target) {
        AABB box = new AABB(tower.getOrigin()).inflate(3.0, 10.0, 3.0);
        for (ArcherGarrisonEntity a : level.getEntitiesOfClass(ArcherGarrisonEntity.class, box)) {
            if (tower.getId().equals(a.getTowerId())) {
                a.aimAndShootAt(target);
                break;
            }
        }
    }

    private static void removeBattleArcher(ServerLevel level, BattleBuilding tower) {
        AABB box = new AABB(tower.getOrigin()).inflate(3.0, 10.0, 3.0);
        for (ArcherGarrisonEntity a : level.getEntitiesOfClass(ArcherGarrisonEntity.class, box)) {
            if (tower.getId().equals(a.getTowerId())) {
                a.discard();
            }
        }
    }

    private static void spawnTrail(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions particle, int steps, double arcHeight) {
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / (double) (steps + 1);
            double x = Mth.lerp(t, from.x, to.x);
            double z = Mth.lerp(t, from.z, to.z);
            double y = Mth.lerp(t, from.y, to.y) + Math.sin(t * Math.PI) * arcHeight;
            VillageFx.spawnParticles(level, particle, x, y, z, 1, 0.01, 0.01, 0.01, 0.0);
        }
    }

    private static int pickEnemyTownHallLevel(int playerTh) {
        int roll = RNG.nextInt(10);
        if (playerTh <= 1) return 1;
        if (playerTh == 2) return roll < 2 ? 1 : (roll < 8 ? 2 : 3);
        return roll < 2 ? 2 : 3;
    }

    private static void applyBattlePlayerProtection(ServerPlayer player) {
        player.setInvulnerable(true);
        player.setInvisible(true);
        player.setNoGravity(true);
        player.setDeltaMovement(Vec3.ZERO);
        player.getAbilities().mayfly = true;
        player.getAbilities().flying = true;
        player.onUpdateAbilities();
    }

    private static void restoreBattlePlayerProtection(ServerPlayer player, BattleSession s) {
        player.setInvulnerable(s.savedInvulnerable);
        player.setInvisible(s.savedInvisible);
        player.setNoGravity(s.savedNoGravity);
        player.getAbilities().mayfly = s.savedMayFly;
        player.getAbilities().flying = s.savedFlying;
        player.onUpdateAbilities();
    }

    public static void syncBattle(ServerPlayer player, BattleSession session, ServerLevel battleLevel) {
        if (player == null || session == null) return;
        long now = battleLevel != null ? battleLevel.getGameTime() : 0L;
        PacketDistributor.sendToPlayer(player, new SyncBattlePayload(
                true,
                session.battleGeneration,
                session.phase,
                session.enemyNameIndex,
                session.enemyThLevel,
                session.arenaCenterX,
                session.arenaGroundY,
                session.arenaCenterZ,
                session.phaseEndTick,
                now,
                session.totalGoldAvailable,
                session.totalElixirAvailable,
                session.goldLooted,
                session.elixirLooted,
                session.destructionPercent,
                session.stars,
                session.townHallDestroyed,
                session.nextSearchCost,
                session.deployedTroops.clone(),
                new ArrayList<>(session.buildings)
        ));
    }

    /**
     * Checks if a world position is inside any active battle arena in {@code level} and returns its owner's session.
     */
    public static List<BattleSession> getSessionsInLevel(ResourceKey<Level> dimension) {
        List<BattleSession> out = new ArrayList<>();
        for (BattleSession s : ACTIVE.values()) {
            if (s.battleDimension.equals(dimension)) {
                out.add(s);
            }
        }
        return out;
    }
}
