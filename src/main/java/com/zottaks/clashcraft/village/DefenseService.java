package com.zottaks.clashcraft.village;

import com.zottaks.clashcraft.building.BuildingBuilder;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingLevelStats;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.entity.ArcherGarrisonEntity;
import com.zottaks.clashcraft.entity.ClashTroopEntity;
import com.zottaks.clashcraft.entity.AlliedTroopEntity;
import com.zottaks.clashcraft.entity.MortarShellEntity;
import com.zottaks.clashcraft.entity.VillageCitizenEntity;
import com.zottaks.clashcraft.entity.WizardGarrisonEntity;
import com.zottaks.clashcraft.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Handles automated firing of defensive buildings (Cannon, Archer Tower, Wizard Tower),
 * Archer Tower garrison perches, strolling Clash of Clans village citizens,
 * and spawning raid waves from outside the village border.
 */
public final class DefenseService {
    private static final Map<UUID, Long> LAST_FIRE_TICK = new HashMap<>();
    private static final Map<UUID, Long> LAST_RAID_TICK = new HashMap<>();
    private static final long RAID_COOLDOWN_TICKS = 20L * 25L;

    private DefenseService() {
    }

    public static void forgetBuilding(UUID buildingId) {
        LAST_FIRE_TICK.remove(buildingId);
    }

    public static Vec3 getArcherPerch(BuildingInstance tower) {
        double yOffset = switch (tower.getLevel()) {
            case 1, 2 -> 4.06; // Green carpet atop Lv1-2 oak planks platform
            default -> 5.06;   // Lime carpet atop Lv3 spruce planks platform
        };
        return new Vec3(
                tower.getOrigin().getX() + 1.5,
                tower.getOrigin().getY() + yOffset,
                tower.getOrigin().getZ() + 1.5
        );
    }

    public static void removeTowerArcher(ServerLevel level, BuildingInstance tower) {
        if (tower == null || tower.getType() != BuildingType.ARCHER_TOWER) {
            return;
        }
        AABB box = new AABB(tower.getOrigin()).inflate(4.0, 12.0, 4.0);
        for (ArcherGarrisonEntity archer : level.getEntitiesOfClass(ArcherGarrisonEntity.class, box)) {
            if (tower.getId().equals(archer.getTowerId())) {
                archer.discard();
            }
        }
    }

    public static void removeWizardTowerMage(ServerLevel level, BuildingInstance tower) {
        if (tower == null || tower.getType() != BuildingType.WIZARD_TOWER) return;
        AABB box = new AABB(tower.getOrigin()).inflate(4.0, 12.0, 4.0);
        for (WizardGarrisonEntity mage : level.getEntitiesOfClass(WizardGarrisonEntity.class, box)) {
            if (tower.getId().equals(mage.getTowerId())) mage.discard();
        }
    }

    public static void ensureWizardTowerMage(ServerLevel level, BuildingInstance tower) {
        if (tower == null || tower.getType() != BuildingType.WIZARD_TOWER
                || tower.isBusy() || tower.getLevel() <= 0 || !level.isLoaded(tower.getOrigin())) return;
        Vec3 perch = new Vec3(tower.getOrigin().getX() + 1.5,
                tower.getOrigin().getY() + Math.max(4.8, tower.getCurrentHeight() - 0.9),
                tower.getOrigin().getZ() + 1.5);
        AABB box = new AABB(tower.getOrigin()).inflate(4.0, 12.0, 4.0);
        List<WizardGarrisonEntity> existing = level.getEntitiesOfClass(WizardGarrisonEntity.class, box,
                mage -> tower.getId().equals(mage.getTowerId()) && mage.isAlive());
        if (!existing.isEmpty()) {
            existing.get(0).bindToTower(tower.getOwnerId(), tower.getId(), perch);
            for (int i = 1; i < existing.size(); i++) existing.get(i).discard();
            return;
        }
        WizardGarrisonEntity mage = ModEntities.WIZARD_GARRISON.get().create(level);
        if (mage != null) {
            mage.bindToTower(tower.getOwnerId(), tower.getId(), perch);
            level.addFreshEntity(mage);
        }
    }

    private static WizardGarrisonEntity findTowerMage(ServerLevel level, BuildingInstance tower) {
        AABB box = new AABB(tower.getOrigin()).inflate(4.0, 12.0, 4.0);
        for (WizardGarrisonEntity mage : level.getEntitiesOfClass(WizardGarrisonEntity.class, box)) {
            if (tower.getId().equals(mage.getTowerId()) && mage.isAlive()) return mage;
        }
        return null;
    }

    public static void ensureTowerArcher(ServerLevel level, BuildingInstance tower) {
        if (tower == null || tower.getType() != BuildingType.ARCHER_TOWER
                || tower.isBusy() || tower.getLevel() <= 0 || !level.isLoaded(tower.getOrigin())) {
            return;
        }
        Vec3 perch = getArcherPerch(tower);
        AABB box = new AABB(tower.getOrigin()).inflate(4.0, 12.0, 4.0);
        List<ArcherGarrisonEntity> existing = level.getEntitiesOfClass(ArcherGarrisonEntity.class, box,
                a -> tower.getId().equals(a.getTowerId()) && a.isAlive());
        if (!existing.isEmpty()) {
            // Keep first archer properly positioned on updated perch; discard duplicates
            existing.get(0).bindToTower(tower.getOwnerId(), tower.getId(), perch);
            for (int i = 1; i < existing.size(); i++) {
                existing.get(i).discard();
            }
            return;
        }
        ArcherGarrisonEntity archer = ModEntities.ARCHER.get().create(level);
        if (archer != null) {
            archer.bindToTower(tower.getOwnerId(), tower.getId(), perch);
            level.addFreshEntity(archer);
        }
    }

    private static ArcherGarrisonEntity findTowerArcher(ServerLevel level, BuildingInstance tower) {
        AABB box = new AABB(tower.getOrigin()).inflate(4.0, 12.0, 4.0);
        for (ArcherGarrisonEntity archer : level.getEntitiesOfClass(ArcherGarrisonEntity.class, box)) {
            if (tower.getId().equals(archer.getTowerId()) && archer.isAlive()) {
                return archer;
            }
        }
        return null;
    }

    public static void ensureVillageCitizens(ServerLevel level, PlayerVillage village) {
        BuildingInstance th = village.getTownHall();
        if (th == null || !level.isLoaded(th.getOrigin())) {
            return;
        }
        int thLevel = Math.max(1, th.isBusy() ? Math.max(1, th.getLevel()) : th.getLevel());
        int targetCount = switch (thLevel) {
            case 1 -> 3;
            case 2 -> 5;
            default -> 7;
        };
        int cx = VillageTerritory.centerX(th);
        int cz = VillageTerritory.centerZ(th);
        int cy = th.getOrigin().getY();
        AABB area = new AABB(cx - VillageTerritory.BORDER_HALF - 16, cy - 16, cz - VillageTerritory.BORDER_HALF - 16,
                cx + VillageTerritory.BORDER_HALF + 16, cy + 32, cz + VillageTerritory.BORDER_HALF + 16);
        List<VillageCitizenEntity> existing = level.getEntitiesOfClass(VillageCitizenEntity.class, area,
                c -> village.getOwnerId().equals(c.getOwnerId()) && c.isAlive());
        int missing = targetCount - existing.size();
        for (int i = 0; i < missing; i++) {
            VillageCitizenEntity citizen = ModEntities.VILLAGER.get().create(level);
            if (citizen != null) {
                double angle = (i * 1.9) + level.random.nextDouble();
                double sx = cx + 0.5 + Math.cos(angle) * 5.0;
                double sz = cz + 0.5 + Math.sin(angle) * 5.0;
                citizen.moveTo(sx, cy + 1.0, sz, level.random.nextFloat() * 360.0F, 0.0F);
                citizen.setOwnerId(village.getOwnerId());
                level.addFreshEntity(citizen);
            }
        }
    }

    public static void removeVillageCitizens(ServerLevel level, UUID ownerId, BuildingInstance townHall) {
        if (townHall == null) {
            return;
        }
        Vec3 c = townHall.getCenter();
        AABB area = new AABB(c.x - 96, c.y - 32, c.z - 96, c.x + 96, c.y + 48, c.z + 96);
        for (VillageCitizenEntity citizen : level.getEntitiesOfClass(VillageCitizenEntity.class, area)) {
            if (ownerId.equals(citizen.getOwnerId())) {
                citizen.discard();
            }
        }
    }

    /**
     * Ticks all completed defense buildings in a village. Returns true if any kill/bounty changed village state.
     */
    public static boolean tickDefenses(ServerLevel level, PlayerVillage village, long gameTime) {
        if (gameTime % 60L == 0L) {
            for (BuildingInstance b : village.getBuildings()) {
                if (b.getType() == BuildingType.ARCHER_TOWER && !b.isBusy() && b.getLevel() > 0) {
                    ensureTowerArcher(level, b);
                } else if (b.getType() == BuildingType.WIZARD_TOWER && !b.isBusy() && b.getLevel() > 0) {
                    ensureWizardTowerMage(level, b);
                }
            }
            ensureVillageCitizens(level, village);
        }

        boolean changed = false;
        for (BuildingInstance b : village.getBuildings()) {
            if (!b.getType().isDefense() || b.isBusy() || b.getLevel() <= 0) {
                continue;
            }
            BuildingLevelStats stats = b.getCurrentStats();
            if (b.getType() == BuildingType.AIR_SWEEPER) {
                long lastSweep = LAST_FIRE_TICK.getOrDefault(b.getId(), 0L);
                if (gameTime - lastSweep < stats.attackCooldownTicks() || !level.isLoaded(b.getOrigin())) continue;
                double range = stats.attackRange();
                double cx = b.getOrigin().getX() + b.getType().getSizeX() * 0.5;
                double cz = b.getOrigin().getZ() + b.getType().getSizeZ() * 0.5;
                AABB area = new AABB(cx - range, b.getOrigin().getY() - 2.0, cz - range,
                        cx + range, b.getOrigin().getY() + range + 12.0, cz + range);
                List<LivingEntity> airborneEnemies = level.getEntitiesOfClass(LivingEntity.class, area,
                        entity -> entity instanceof Enemy && isAirborne(entity));
                if (repelAirUnits(level, b.getOrigin(), b.getRotation(), stats, airborneEnemies)) {
                    LAST_FIRE_TICK.put(b.getId(), gameTime);
                }
                continue;
            }
            if (stats.attackRange() <= 0 || stats.attackCooldownTicks() <= 0) {
                continue;
            }
            long last = LAST_FIRE_TICK.getOrDefault(b.getId(), 0L);
            if (gameTime - last < stats.attackCooldownTicks()) {
                continue;
            }
            if (!level.isLoaded(b.getOrigin())) {
                continue;
            }
            Vec3 muzzle = (b.getType() == BuildingType.ARCHER_TOWER)
                    ? getArcherPerch(b).add(0.0, 1.35, 0.0)
                    : (b.getType() == BuildingType.MORTAR
                    ? new Vec3(
                    b.getOrigin().getX() + b.getType().getSizeX() * 0.5,
                    b.getOrigin().getY() + stats.height() + 0.15,
                    b.getOrigin().getZ() + b.getType().getSizeZ() * 0.5)
                    : new Vec3(
                    b.getOrigin().getX() + b.getType().getSizeX() * 0.5,
                    b.getOrigin().getY() + Math.max(1.8, stats.height() - 0.35),
                    b.getOrigin().getZ() + b.getType().getSizeZ() * 0.5
            ));
            double attackRange = b.getType().isTrap() ? 2.0 : stats.attackRange();
            LivingEntity target = findNearestTarget(level, muzzle, stats.minAttackRange(), attackRange,
                    stats.targetsAir(), b.getType().targetsOnlyAir());
            if (target == null) {
                continue;
            }
            if (b.getType() == BuildingType.CANNON && rotateCannonToTarget(level, b, target)) {
                changed = true;
            }
            LAST_FIRE_TICK.put(b.getId(), gameTime);
            if (b.getType() == BuildingType.MORTAR) {
                MortarShellEntity.launch(level, muzzle, target.position(),
                        stats.attackDamage(), stats.splashRadius(), b.getLevel(), false, village.getOwnerId());
                continue;
            }
            if (b.getType() == BuildingType.ARCHER_TOWER) {
                ArcherGarrisonEntity archer = findTowerArcher(level, b);
                if (archer != null) archer.aimAndShootAt(target.getEyePosition());
            } else if (b.getType() == BuildingType.WIZARD_TOWER) {
                WizardGarrisonEntity mage = findTowerMage(level, b);
                if (mage != null) mage.aimAndShootAt(target.getEyePosition());
            }
            if (fireAt(level, village, b.getType(), stats, muzzle, target)) {
                changed = true;
            }
        }
        return changed;
    }

    /** Pushes air units inside the sweeper's forward 120-degree sector; returns true if any were hit by the gust. */
    public static boolean repelAirUnits(ServerLevel level, BlockPos origin, int rotation,
                                        BuildingLevelStats stats, List<? extends LivingEntity> candidates) {
        Vec3 forward = switch (Math.floorMod(rotation, 4)) {
            case 0 -> new Vec3(0.0, 0.0, 1.0);
            case 1 -> new Vec3(-1.0, 0.0, 0.0);
            case 2 -> new Vec3(0.0, 0.0, -1.0);
            default -> new Vec3(1.0, 0.0, 0.0);
        };
        double cx = origin.getX() + BuildingType.AIR_SWEEPER.getSizeX() * 0.5;
        double cz = origin.getZ() + BuildingType.AIR_SWEEPER.getSizeZ() * 0.5;
        double rangeSqr = stats.attackRange() * stats.attackRange();
        double minRangeSqr = stats.minAttackRange() * stats.minAttackRange();
        boolean pushed = false;
        for (LivingEntity entity : candidates) {
            if (!entity.isAlive() || entity.isRemoved() || !isAirborne(entity)) continue;
            double dx = entity.getX() - cx;
            double dz = entity.getZ() - cz;
            double distanceSqr = dx * dx + dz * dz;
            if (distanceSqr < minRangeSqr || distanceSqr > rangeSqr || distanceSqr < 1.0e-6) continue;
            double distance = Math.sqrt(distanceSqr);
            double facingDot = (dx * forward.x + dz * forward.z) / distance;
            if (facingDot < 0.5) continue; // 120-degree frontal firing arc

            Vec3 away = new Vec3(dx / distance, 0.0, dz / distance);
            double impulse = 0.18 + stats.attackDamage() * 0.12;
            entity.setDeltaMovement(entity.getDeltaMovement().add(away.scale(impulse)).add(0.0, 0.08, 0.0));
            entity.hurtMarked = true;
            VillageFx.spawnParticles(level, ParticleTypes.CLOUD,
                    entity.getX(), entity.getY() + 0.35, entity.getZ(), 9, 0.3, 0.22, 0.3, 0.08);
            pushed = true;
        }
        if (pushed) {
            double nozzleY = origin.getY() + stats.height() - 0.4;
            for (int step = 1; step <= 6; step++) {
                double t = step * Math.min(2.0, stats.attackRange() / 6.0);
                VillageFx.spawnParticles(level, ParticleTypes.CLOUD,
                        cx + forward.x * t, nozzleY, cz + forward.z * t,
                        2, 0.12, 0.1, 0.12, 0.01);
            }
        }
        return pushed;
    }

    private static boolean rotateCannonToTarget(ServerLevel level, BuildingInstance cannon, LivingEntity target) {
        double dx = target.getX() - (cannon.getOrigin().getX() + 1.5);
        double dz = target.getZ() - (cannon.getOrigin().getZ() + 1.5);
        int rotation = Math.abs(dx) > Math.abs(dz)
                ? (dx >= 0.0 ? 3 : 1)
                : (dz >= 0.0 ? 0 : 2);
        if (cannon.getRotation() == rotation) return false;
        cannon.setRotation(rotation);
        // The cannon is a procedural block model: rebuild only when it turns to a new cardinal direction.
        BuildingBuilder.placeCompletedBuildingSilent(level, cannon);
        return true;
    }

    private static LivingEntity findNearestTarget(ServerLevel level, Vec3 origin, double minRange, double range,
                                                 boolean targetsAir, boolean onlyAir) {
        AABB box = new AABB(origin.x - range, origin.y - range, origin.z - range,
                origin.x + range, origin.y + range, origin.z + range);
        double minRangeSqr = minRange * minRange;
        double rangeSqr = range * range;
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box, entity -> {
            if (!entity.isAlive() || entity.isRemoved() || entity instanceof Player) {
                return false;
            }
            if (!(entity instanceof Enemy)) {
                return false;
            }
            boolean airborne = isAirborne(entity);
            if (onlyAir && !airborne) return false;
            if (!targetsAir && airborne) return false;
            double d2 = entity.position().distanceToSqr(origin.x, entity.getY(), origin.z);
            return d2 >= minRangeSqr && d2 <= rangeSqr;
        });
        if (candidates.isEmpty()) {
            return null;
        }
        candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(origin)));
        return candidates.get(0);
    }

    public static boolean isAirborne(LivingEntity entity) {
        return entity instanceof FlyingMob || entity instanceof Vex || entity instanceof Blaze
                || (entity instanceof AlliedTroopEntity troop && troop.getTroopType().isAirUnit());
    }

    private static boolean fireAt(
            ServerLevel level,
            PlayerVillage village,
            BuildingType type,
            BuildingLevelStats stats,
            Vec3 muzzle,
            LivingEntity primary
    ) {
        Vec3 impact = primary.getEyePosition();
        switch (type) {
            case MINE -> {
                VillageFx.spawnParticles(level, ParticleTypes.EXPLOSION, impact.x, impact.y, impact.z,
                        2, 0.25, 0.2, 0.25, 0.02);
                VillageFx.spawnParticles(level, ParticleTypes.FLAME, impact.x, impact.y, impact.z,
                        16, 1.0, 0.35, 1.0, 0.06);
                VillageFx.playSound(level, impact.x, impact.y, impact.z,
                        SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.85F, 1.2F);
            }
            case AIR_DEFENSE -> {
                spawnTrail(level, muzzle, impact, ParticleTypes.FIREWORK, 14, 0.4);
                VillageFx.playSound(level, muzzle.x, muzzle.y, muzzle.z,
                        SoundEvents.FIREWORK_ROCKET_LAUNCH, SoundSource.BLOCKS, 0.8F, 1.0F);
            }
            case CANNON -> {
                spawnTrail(level, muzzle, impact, ParticleTypes.SMOKE, 10, 0.35);
                VillageFx.spawnParticles(level, ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 6, 0.15, 0.15, 0.15, 0.04);
                VillageFx.spawnParticles(level, ParticleTypes.EXPLOSION, impact.x, impact.y, impact.z, 1, 0.0, 0.0, 0.0, 0.0);
                VillageFx.playSound(level, muzzle.x, muzzle.y, muzzle.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 0.95F, 0.65F);
            }
            case ARCHER_TOWER -> {
                spawnTrail(level, muzzle, impact, ParticleTypes.CRIT, 12, 0.65);
                VillageFx.playSound(level, muzzle.x, muzzle.y, muzzle.z, SoundEvents.ARROW_SHOOT, SoundSource.BLOCKS, 0.9F, 1.25F);
                VillageFx.playSound(level, impact.x, impact.y, impact.z, SoundEvents.ARROW_HIT, SoundSource.BLOCKS, 0.6F, 1.15F);
            }
            case WIZARD_TOWER -> {
                spawnTrail(level, muzzle, impact, ParticleTypes.WITCH, 14, 0.55);
                VillageFx.spawnParticles(level, ParticleTypes.DRAGON_BREATH, impact.x, impact.y, impact.z, 14, 0.9, 0.4, 0.9, 0.03);
                VillageFx.playSound(level, muzzle.x, muzzle.y, muzzle.z, SoundEvents.EVOKER_CAST_SPELL, SoundSource.BLOCKS, 0.9F, 1.35F);
            }
            default -> {
            }
        }

        DamageSource source = type == BuildingType.WIZARD_TOWER
                ? level.damageSources().magic()
                : level.damageSources().generic();

        boolean killedAny = false;
        if (stats.splashRadius() > 0.0) {
            double r = stats.splashRadius();
            AABB splashBox = new AABB(impact.x - r, impact.y - r, impact.z - r,
                    impact.x + r, impact.y + r, impact.z + r);
            List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, splashBox,
                    e -> e.isAlive() && !e.isRemoved() && !(e instanceof Player) && e instanceof Enemy
                            && (stats.targetsAir() || !isAirborne(e))
                            && e.getEyePosition().distanceToSqr(impact) <= r * r);
            for (LivingEntity victim : victims) {
                if (applyTowerDamage(level, village, victim, source, stats.attackDamage())) {
                    killedAny = true;
                }
            }
        } else {
            killedAny = applyTowerDamage(level, village, primary, source, stats.attackDamage());
        }
        return killedAny;
    }

    public static boolean applyTowerDamage(
            ServerLevel level,
            PlayerVillage village,
            LivingEntity victim,
            DamageSource source,
            float damage
    ) {
        if (!victim.isAlive()) {
            return false;
        }
        victim.invulnerableTime = 0;
        victim.hurt(source, damage);
        if (!victim.isAlive() || victim.isDeadOrDying()) {
            village.incrementDefenseKills();
            int bounty = (victim instanceof ClashTroopEntity troop) ? troop.getGoldBounty() : 10;
            village.addGoldClamped(bounty);
            VillageFx.spawnParticles(level, ParticleTypes.HAPPY_VILLAGER, victim.getX(), victim.getY() + 1.0, victim.getZ(),
                    6, 0.3, 0.4, 0.3, 0.05);
            return true;
        }
        return false;
    }

    public static void onAsyncDefenseKill(ServerLevel level, VillageSavedData data, PlayerVillage village, UUID ownerId) {
        data.setDirty();
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(ownerId);
        if (owner != null && owner.serverLevel() == level) {
            if (village != null) {
                VillageService.checkAchievements(data, village, owner);
            }
            VillageService.syncPlayer(owner);
        }
    }

    private static void spawnTrail(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions particle, int steps, double arcHeight) {
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / (double) (steps + 1);
            double x = Mth.lerp(t, from.x, to.x);
            double z = Mth.lerp(t, from.z, to.z);
            double y = Mth.lerp(t, from.y, to.y) + Math.sin(t * Math.PI) * arcHeight;
            VillageFx.spawnParticles(level, particle, x, y, z, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }

    public static long getRaidCooldownRemainingSeconds(UUID ownerId, long gameTime) {
        long last = LAST_RAID_TICK.getOrDefault(ownerId, -RAID_COOLDOWN_TICKS);
        long rem = RAID_COOLDOWN_TICKS - (gameTime - last);
        return rem > 0 ? (rem + 19L) / 20L : 0L;
    }

    /**
     * Spawns a Clash of Clans raid wave right outside the village's square border edge.
     */
    public static int spawnRaidWave(ServerLevel level, PlayerVillage village, int tier, boolean enforceCooldown) {
        long now = level.getGameTime();
        if (enforceCooldown && getRaidCooldownRemainingSeconds(village.getOwnerId(), now) > 0) {
            return -1;
        }
        BuildingInstance anchor = village.getTownHall();
        if (anchor == null) {
            return 0;
        }

        int cx = VillageTerritory.centerX(anchor);
        int cz = VillageTerritory.centerZ(anchor);
        int edgeDist = VillageTerritory.BUILD_HALF + 2;

        int clampedTier = Mth.clamp(tier, 1, 3);
        int barbarians = switch (clampedTier) {
            case 1 -> 3;
            case 2 -> 4;
            default -> 6;
        };
        int goblins = switch (clampedTier) {
            case 1 -> 2;
            case 2 -> 3;
            default -> 5;
        };
        int giants = switch (clampedTier) {
            case 1 -> 0;
            case 2 -> 1;
            default -> 2;
        };

        List<EntityType<? extends ClashTroopEntity>> roster = new ArrayList<>();
        for (int i = 0; i < giants; i++) roster.add(ModEntities.GIANT.get());
        for (int i = 0; i < barbarians; i++) roster.add(ModEntities.BARBARIAN.get());
        for (int i = 0; i < goblins; i++) roster.add(ModEntities.GOBLIN.get());

        RandomSource rng = level.getRandom();
        int side = rng.nextInt(4); // 0=N, 1=S, 2=W, 3=E
        int baseOffset = rng.nextInt(17) - 8;
        int spawned = 0;
        for (int i = 0; i < roster.size(); i++) {
            int spread = baseOffset + (i - roster.size() / 2) * 2 + rng.nextInt(2);
            spread = Mth.clamp(spread, -VillageTerritory.BUILD_HALF + 2, VillageTerritory.BUILD_HALF - 2);
            int sx = switch (side) {
                case 0, 1 -> cx + spread;
                case 2 -> cx - edgeDist;
                default -> cx + edgeDist;
            };
            int sz = switch (side) {
                case 0 -> cz - edgeDist;
                case 1 -> cz + edgeDist;
                default -> cz + spread;
            };
            BlockPos probe = new BlockPos(sx, anchor.getOrigin().getY(), sz);
            if (!level.isLoaded(probe)) {
                continue;
            }
            int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
            ClashTroopEntity mob = roster.get(i).create(level);
            if (mob == null) {
                continue;
            }
            mob.moveTo(sx + 0.5, sy, sz + 0.5, (float) Math.toDegrees(Math.atan2(cz - sz, cx - sx)) - 90.0F, 0.0F);
            mob.setRaidOwner(village.getOwnerId());
            if (level.addFreshEntity(mob)) {
                VillageFx.spawnParticles(level, ParticleTypes.SMOKE, sx + 0.5, sy + 0.8, sz + 0.5, 8, 0.3, 0.4, 0.3, 0.02);
                spawned++;
            }
        }
        if (spawned > 0) {
            LAST_RAID_TICK.put(village.getOwnerId(), now);
            VillageFx.playSound(level, cx + 0.5, anchor.getOrigin().getY() + 2.0, cz + 0.5,
                    SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.3F, 0.9F);
        }
        return spawned;
    }
}
