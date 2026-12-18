package com.zottaks.clashcraft.entity;

import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.village.PlayerVillage;
import com.zottaks.clashcraft.registry.ModSounds;
import com.zottaks.clashcraft.village.VillageFx;
import com.zottaks.clashcraft.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.UUID;

/**
 * Base class for Clash of Clans-style raiding mobs (Barbarian, Goblin, Giant).
 * Raiders march toward their preferred village building without permanently griefing blocks,
 * giving walls and defense towers a real role.
 */
public abstract class ClashTroopEntity extends Monster {
    public enum TargetPriority {
        ANY_BUILDING,
        RESOURCES,
        DEFENSES
    }

    private UUID raidOwnerId;
    private int raidLifetimeTicks = 0;

    protected ClashTroopEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.xpReward = getBaseXpReward();
    }

    public abstract TargetPriority getTargetPriority();

    public abstract int getGoldBounty();

    protected abstract int getBaseXpReward();

    protected double getRaidMoveSpeed() {
        return 1.05;
    }

    protected double getRaidReach() {
        return 2.4;
    }

    protected int getRaidSwingInterval() {
        return 22;
    }

    protected SoundEvent getRaidAttackSound() {
        if (this instanceof BarbarianEntity) return ModSounds.BARBARIAN_ATTACK.get();
        if (this instanceof GoblinEntity) return ModSounds.GOBLIN_ATTACK.get();
        if (this instanceof GiantEntity) return ModSounds.GIANT_ATTACK.get();
        return SoundEvents.WOOD_HIT;
    }

    public boolean stealsStoredResources() {
        return false;
    }

    public void setRaidOwner(UUID ownerId) {
        this.raidOwnerId = ownerId;
        this.raidLifetimeTicks = 20 * 180; // Auto-retreat after 3 minutes if stuck far away
    }

    public UUID getRaidOwnerId() {
        return raidOwnerId;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.1, false));
        this.goalSelector.addGoal(2, new RaidBuildingGoal(this));
        this.goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.75));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // Only chase nearby players if not assigned to a village raid, so RTS players can watch safely.
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this, Player.class, 10, true, false,
                player -> this.raidOwnerId == null
        ));
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.raidLifetimeTicks > 0) {
            this.raidLifetimeTicks--;
            if (this.raidLifetimeTicks == 0) {
                if (this.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 1.0, getZ(), 10, 0.3, 0.5, 0.3, 0.03);
                }
                this.discard();
            }
        }
    }

    @Override
    public void playSound(SoundEvent sound, float volume, float pitch) {
        super.playSound(sound, volume, pitch);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 384.0 * 384.0;
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return this.raidOwnerId == null && super.removeWhenFarAway(distanceToClosestPlayer);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.raidOwnerId != null) {
            tag.putUUID("RaidOwner", this.raidOwnerId);
        }
        if (this.raidLifetimeTicks > 0) {
            tag.putInt("RaidLifetime", this.raidLifetimeTicks);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.raidOwnerId = tag.hasUUID("RaidOwner") ? tag.getUUID("RaidOwner") : null;
        this.raidLifetimeTicks = Math.max(0, tag.getInt("RaidLifetime"));
    }

    private static final class RaidBuildingGoal extends Goal {
        private static final double SEARCH_RADIUS_SQR = 72.0 * 72.0;
        private final ClashTroopEntity mob;
        private BuildingInstance target;
        private int repathCooldown;
        private int swingCooldown;

        private RaidBuildingGoal(ClashTroopEntity mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (mob.getTarget() != null && mob.getTarget().isAlive()) {
                return false;
            }
            if (!(mob.level() instanceof ServerLevel level)) {
                return false;
            }
            if (repathCooldown > 0) {
                repathCooldown--;
                return false;
            }
            this.target = findBestBuilding(level);
            if (this.target == null) {
                repathCooldown = 40;
                return false;
            }
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            if (mob.getTarget() != null && mob.getTarget().isAlive()) {
                return false;
            }
            if (target == null || !(mob.level() instanceof ServerLevel level)) {
                return false;
            }
            PlayerVillage village = VillageSavedData.get(level).getIfPresent(target.getOwnerId());
            return village != null && village.findBuilding(target.getId()) != null;
        }

        @Override
        public void start() {
            repathCooldown = 0;
            swingCooldown = 8;
        }

        @Override
        public void stop() {
            target = null;
            mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (target == null || !(mob.level() instanceof ServerLevel level)) {
                return;
            }
            BlockPos o = target.getOrigin();
            BuildingType type = target.getType();
            double cx = o.getX() + type.getSizeX() * 0.5;
            double cz = o.getZ() + type.getSizeZ() * 0.5;
            double cy = o.getY() + 1.0;

            // Clamp mob position to building footprint to measure distance to outer edge
            double nearX = Math.max(o.getX(), Math.min(mob.getX(), o.getX() + type.getSizeX()));
            double nearZ = Math.max(o.getZ(), Math.min(mob.getZ(), o.getZ() + type.getSizeZ()));
            double dx = mob.getX() - nearX;
            double dz = mob.getZ() - nearZ;
            double edgeDistSqr = dx * dx + dz * dz;
            double reach = mob.getRaidReach();

            mob.getLookControl().setLookAt(cx, cy + 0.8, cz, 30.0F, 30.0F);

            if (edgeDistSqr <= reach * reach) {
                mob.getNavigation().stop();
                if (swingCooldown > 0) {
                    swingCooldown--;
                } else {
                    swingCooldown = mob.getRaidSwingInterval();
                    mob.swing(InteractionHand.MAIN_HAND);
                    VillageFx.spawnParticles(level, ParticleTypes.CRIT, nearX, cy + 0.9, nearZ, 4, 0.25, 0.25, 0.25, 0.05);
                    VillageFx.playSound(level, nearX, cy, nearZ,
                            mob.getRaidAttackSound(), SoundSource.HOSTILE, 0.68F,
                            mob instanceof GiantEntity ? 0.78F : (mob instanceof GoblinEntity ? 1.35F : 1.0F));
                    if (type.isWall()) {
                        VillageFx.playSound(level, nearX, cy, nearZ, SoundEvents.STONE_HIT,
                                SoundSource.HOSTILE, 0.34F, 1.1F);
                    }
                    if (mob.stealsStoredResources() && type.isCollector() && target.getStoredResource() >= 4.0) {
                        target.setStoredResource(target.getStoredResource() - 2.0);
                        VillageSavedData.get(level).setDirty();
                        VillageFx.spawnParticles(level, ParticleTypes.HAPPY_VILLAGER, nearX, cy + 1.1, nearZ, 3, 0.2, 0.2, 0.2, 0.02);
                    }
                }
            } else {
                if (repathCooldown > 0) {
                    repathCooldown--;
                } else {
                    repathCooldown = 18;
                    Vec3 aim = new Vec3(nearX, cy, nearZ);
                    mob.getNavigation().moveTo(aim.x, aim.y, aim.z, mob.getRaidMoveSpeed());
                    // Re-check periodically in case a closer priority building was built
                    if (mob.getRandom().nextInt(3) == 0) {
                        BuildingInstance better = findBestBuilding(level);
                        if (better != null) {
                            target = better;
                        }
                    }
                }
            }
        }

        private BuildingInstance findBestBuilding(ServerLevel level) {
            VillageSavedData data = VillageSavedData.get(level);
            TargetPriority prio = mob.getTargetPriority();
            BuildingInstance bestPreferred = null;
            double bestPrefDist = SEARCH_RADIUS_SQR;
            BuildingInstance bestAny = null;
            double bestAnyDist = SEARCH_RADIUS_SQR;

            Iterable<PlayerVillage> villages;
            if (mob.raidOwnerId != null) {
                PlayerVillage v = data.getIfPresent(mob.raidOwnerId);
                if (v == null) {
                    return null;
                }
                villages = java.util.List.of(v);
            } else {
                villages = data.getAllVillages();
            }

            for (PlayerVillage village : villages) {
                for (BuildingInstance b : village.getBuildings()) {
                    if (b.getType().isWall()) {
                        continue;
                    }
                    Vec3 c = b.getCenter();
                    double dist = mob.distanceToSqr(c.x, mob.getY(), c.z);
                    if (dist < bestAnyDist) {
                        bestAnyDist = dist;
                        bestAny = b;
                    }
                    boolean preferred = switch (prio) {
                        case RESOURCES -> b.getType().isResourceBuilding()
                                || b.getType() == com.zottaks.clashcraft.building.BuildingType.TOWN_HALL;
                        case DEFENSES -> b.getType().isDefense();
                        case ANY_BUILDING -> true;
                    };
                    if (preferred && dist < bestPrefDist) {
                        bestPrefDist = dist;
                        bestPreferred = b;
                    }
                }
            }
            return bestPreferred != null ? bestPreferred : bestAny;
        }
    }
}
