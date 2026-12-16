package com.zottaks.clashcraft.village;

import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingLevelStats;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.entity.ClashTroopEntity;
import com.zottaks.clashcraft.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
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
 * Handles automated firing of defensive buildings (Cannon, Archer Tower, Wizard Tower)
 * and spawning Clash of Clans-style raid waves.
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

    /**
     * Ticks all completed defense buildings in a village. Returns true if any kill/bounty changed village state.
     */
    public static boolean tickDefenses(ServerLevel level, PlayerVillage village, long gameTime) {
        boolean changed = false;
        for (BuildingInstance b : village.getBuildings()) {
            if (!b.getType().isDefense() || b.isBusy() || b.getLevel() <= 0) {
                continue;
            }
            BuildingLevelStats stats = b.getCurrentStats();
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
            Vec3 muzzle = new Vec3(
                    b.getOrigin().getX() + b.getType().getSizeX() * 0.5,
                    b.getOrigin().getY() + Math.max(1.8, stats.height() - 0.35),
                    b.getOrigin().getZ() + b.getType().getSizeZ() * 0.5
            );
            LivingEntity target = findNearestTarget(level, muzzle, stats.attackRange(), stats.targetsAir());
            if (target == null) {
                continue;
            }
            LAST_FIRE_TICK.put(b.getId(), gameTime);
            if (fireAt(level, village, b.getType(), stats, muzzle, target)) {
                changed = true;
            }
        }
        return changed;
    }

    private static LivingEntity findNearestTarget(ServerLevel level, Vec3 origin, double range, boolean targetsAir) {
        AABB box = new AABB(origin.x - range, origin.y - range, origin.z - range,
                origin.x + range, origin.y + range, origin.z + range);
        double rangeSqr = range * range;
        List<LivingEntity> candidates = level.getEntitiesOfClass(LivingEntity.class, box, entity -> {
            if (!entity.isAlive() || entity.isRemoved() || entity instanceof Player) {
                return false;
            }
            if (!(entity instanceof Enemy)) {
                return false;
            }
            if (!targetsAir && isAirborne(entity)) {
                return false;
            }
            return entity.position().distanceToSqr(origin.x, entity.getY(), origin.z) <= rangeSqr;
        });
        if (candidates.isEmpty()) {
            return null;
        }
        candidates.sort(Comparator.comparingDouble(e -> e.distanceToSqr(origin)));
        return candidates.get(0);
    }

    private static boolean isAirborne(LivingEntity entity) {
        return entity instanceof FlyingMob || entity instanceof Vex || entity instanceof Blaze;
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
            case CANNON -> {
                spawnTrail(level, muzzle, impact, ParticleTypes.SMOKE, 10, 0.35);
                level.sendParticles(ParticleTypes.FLAME, muzzle.x, muzzle.y, muzzle.z, 6, 0.15, 0.15, 0.15, 0.04);
                level.sendParticles(ParticleTypes.EXPLOSION, impact.x, impact.y, impact.z, 1, 0.0, 0.0, 0.0, 0.0);
                level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.BLOCKS, 0.9F, 0.65F);
            }
            case ARCHER_TOWER -> {
                spawnTrail(level, muzzle, impact, ParticleTypes.CRIT, 12, 0.65);
                level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.ARROW_SHOOT, SoundSource.BLOCKS, 0.85F, 1.25F);
                level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.ARROW_HIT, SoundSource.BLOCKS, 0.55F, 1.15F);
            }
            case WIZARD_TOWER -> {
                spawnTrail(level, muzzle, impact, ParticleTypes.WITCH, 14, 0.55);
                level.sendParticles(ParticleTypes.DRAGON_BREATH, impact.x, impact.y, impact.z, 14, 0.9, 0.4, 0.9, 0.03);
                level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.EVOKER_CAST_SPELL, SoundSource.BLOCKS, 0.85F, 1.35F);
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

    private static boolean applyTowerDamage(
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
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, victim.getX(), victim.getY() + 1.0, victim.getZ(),
                    6, 0.3, 0.4, 0.3, 0.05);
            return true;
        }
        return false;
    }

    private static void spawnTrail(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions particle, int steps, double arcHeight) {
        for (int i = 1; i <= steps; i++) {
            double t = (double) i / (double) (steps + 1);
            double x = Mth.lerp(t, from.x, to.x);
            double z = Mth.lerp(t, from.z, to.z);
            double y = Mth.lerp(t, from.y, to.y) + Math.sin(t * Math.PI) * arcHeight;
            level.sendParticles(particle, x, y, z, 1, 0.02, 0.02, 0.02, 0.0);
        }
    }

    public static long getRaidCooldownRemainingSeconds(UUID ownerId, long gameTime) {
        long last = LAST_RAID_TICK.getOrDefault(ownerId, -RAID_COOLDOWN_TICKS);
        long rem = RAID_COOLDOWN_TICKS - (gameTime - last);
        return rem > 0 ? (rem + 19L) / 20L : 0L;
    }

    /**
     * Spawns a Clash of Clans raid wave around the perimeter of the player's village.
     * Returns the number of mobs spawned.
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

        // Measure outer radius of the village so raiders spawn just outside walls/buildings
        Vec3 center = anchor.getCenter();
        double maxRadius = 18.0;
        for (BuildingInstance b : village.getBuildings()) {
            double d = Math.hypot(b.getCenter().x - center.x, b.getCenter().z - center.z);
            if (d + 10.0 > maxRadius) {
                maxRadius = Math.min(44.0, d + 10.0);
            }
        }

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
        double baseAngle = rng.nextDouble() * Math.PI * 2.0;
        int spawned = 0;
        for (int i = 0; i < roster.size(); i++) {
            double angle = baseAngle + (i - roster.size() * 0.5) * 0.22 + (rng.nextDouble() - 0.5) * 0.08;
            int sx = Mth.floor(center.x + Math.cos(angle) * maxRadius);
            int sz = Mth.floor(center.z + Math.sin(angle) * maxRadius);
            BlockPos probe = new BlockPos(sx, anchor.getOrigin().getY(), sz);
            if (!level.isLoaded(probe)) {
                continue;
            }
            int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, sx, sz);
            ClashTroopEntity mob = roster.get(i).create(level);
            if (mob == null) {
                continue;
            }
            mob.moveTo(sx + 0.5, sy, sz + 0.5, (float) Math.toDegrees(Math.atan2(center.z - sz, center.x - sx)) - 90.0F, 0.0F);
            mob.setRaidOwner(village.getOwnerId());
            if (level.addFreshEntity(mob)) {
                level.sendParticles(ParticleTypes.SMOKE, sx + 0.5, sy + 0.8, sz + 0.5, 8, 0.3, 0.4, 0.3, 0.02);
                spawned++;
            }
        }
        if (spawned > 0) {
            LAST_RAID_TICK.put(village.getOwnerId(), now);
            level.playSound(null, center.x, center.y, center.z, SoundEvents.RAVAGER_ROAR, SoundSource.HOSTILE, 1.3F, 0.9F);
        }
        return spawned;
    }
}
