package com.zottaks.clashcraft.entity;

import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.village.PlayerVillage;
import com.zottaks.clashcraft.village.VillageFx;
import com.zottaks.clashcraft.village.VillageSavedData;
import com.zottaks.clashcraft.village.VillageTerritory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * Cheerful Clash of Clans-style village maiden who jogs between your buildings,
 * pauses to clap happily at them, and sprints back toward the Town Hall when raiders approach.
 */
public class VillageCitizenEntity extends PathfinderMob {
    private UUID ownerId;

    public VillageCitizenEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setInvulnerable(true);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    public void setOwnerId(UUID ownerId) {
        this.ownerId = ownerId;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new FleeToTownHallGoal(this));
        this.goalSelector.addGoal(2, new StrollVillageGoal(this));
        this.goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6.0F));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false; // Never steal clicks from buildings while in RTS mode
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 384.0 * 384.0;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (ownerId != null) {
            tag.putUUID("VillageOwner", ownerId);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.ownerId = tag.hasUUID("VillageOwner") ? tag.getUUID("VillageOwner") : null;
    }

    private PlayerVillage resolveVillage(ServerLevel level) {
        VillageSavedData data = VillageSavedData.get(level);
        if (ownerId != null) {
            return data.getIfPresent(ownerId);
        }
        PlayerVillage nearest = null;
        double best = 48.0 * 48.0;
        for (PlayerVillage v : data.getAllVillages()) {
            BuildingInstance th = v.getTownHall();
            if (th != null) {
                double d = this.distanceToSqr(th.getCenter());
                if (d < best) {
                    best = d;
                    nearest = v;
                }
            }
        }
        return nearest;
    }

    private static final class FleeToTownHallGoal extends Goal {
        private final VillageCitizenEntity citizen;
        private Vec3 safeSpot;
        private int checkCooldown;

        private FleeToTownHallGoal(VillageCitizenEntity citizen) {
            this.citizen = citizen;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (++checkCooldown < 10) return false;
            checkCooldown = 0;
            if (!(citizen.level() instanceof ServerLevel sl)) return false;
            AABB box = citizen.getBoundingBox().inflate(12.0);
            List<LivingEntity> threats = sl.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && e instanceof Enemy);
            if (threats.isEmpty()) return false;
            PlayerVillage v = citizen.resolveVillage(sl);
            if (v == null || v.getTownHall() == null) return false;
            BlockPos o = v.getTownHall().getOrigin();
            this.safeSpot = new Vec3(o.getX() + 3.5, o.getY() + 1.0, o.getZ() + 7.5);
            return citizen.distanceToSqr(safeSpot) > 9.0;
        }

        @Override
        public boolean canContinueToUse() {
            return safeSpot != null && citizen.distanceToSqr(safeSpot) > 6.0 && !citizen.getNavigation().isDone();
        }

        @Override
        public void start() {
            citizen.getNavigation().moveTo(safeSpot.x, safeSpot.y, safeSpot.z, 1.38);
        }

        @Override
        public void stop() {
            safeSpot = null;
        }
    }

    private static final class StrollVillageGoal extends Goal {
        private final VillageCitizenEntity citizen;
        private Vec3 dest;
        private Vec3 lookTarget;
        private int pauseTicks;
        private int clapTicks;
        private int giveUpTicks;

        private StrollVillageGoal(VillageCitizenEntity citizen) {
            this.citizen = citizen;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!(citizen.level() instanceof ServerLevel sl)) return false;
            if (pauseTicks > 0) {
                pauseTicks--;
                return false;
            }
            PlayerVillage village = citizen.resolveVillage(sl);
            if (village == null || village.getTownHall() == null) return false;

            RandomSource rng = citizen.getRandom();
            List<BuildingInstance> buildings = new ArrayList<>();
            for (BuildingInstance b : village.getBuildings()) {
                if (!b.getType().isWall()) {
                    buildings.add(b);
                }
            }

            BuildingInstance th = village.getTownHall();
            if (!buildings.isEmpty() && rng.nextInt(10) < 7) {
                BuildingInstance pick = buildings.get(rng.nextInt(buildings.size()));
                BlockPos o = pick.getOrigin();
                int sx = pick.getType().getSizeX();
                int sz = pick.getType().getSizeZ();
                int side = rng.nextInt(4);
                double tx = o.getX() + (side == 0 ? -1.2 : side == 1 ? sx + 1.2 : 0.5 + rng.nextDouble() * sx);
                double tz = o.getZ() + (side == 2 ? -1.2 : side == 3 ? sz + 1.2 : 0.5 + rng.nextDouble() * sz);
                this.dest = new Vec3(tx, o.getY() + 1.0, tz);
                this.lookTarget = pick.getCenter();
            } else {
                int cx = VillageTerritory.centerX(th);
                int cz = VillageTerritory.centerZ(th);
                int rx = cx + rng.nextInt(VillageTerritory.BUILD_HALF * 2 - 8) - (VillageTerritory.BUILD_HALF - 4);
                int rz = cz + rng.nextInt(VillageTerritory.BUILD_HALF * 2 - 8) - (VillageTerritory.BUILD_HALF - 4);
                this.dest = new Vec3(rx + 0.5, th.getOrigin().getY() + 1.0, rz + 0.5);
                this.lookTarget = this.dest;
            }
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            return dest != null && giveUpTicks > 0;
        }

        @Override
        public void start() {
            giveUpTicks = 220;
            clapTicks = 0;
            citizen.getNavigation().moveTo(dest.x, dest.y, dest.z, 0.98 + citizen.getRandom().nextDouble() * 0.16);
        }

        @Override
        public void tick() {
            giveUpTicks--;
            if (dest == null) return;
            if (clapTicks > 0) {
                clapTicks--;
                citizen.getLookControl().setLookAt(lookTarget.x, lookTarget.y, lookTarget.z);
                if (clapTicks % 14 == 0) {
                    citizen.swing(InteractionHand.MAIN_HAND);
                    citizen.swing(InteractionHand.OFF_HAND);
                    if (citizen.level() instanceof ServerLevel sl && clapTicks == 28) {
                        VillageFx.spawnParticles(sl, ParticleTypes.HAPPY_VILLAGER,
                                citizen.getX(), citizen.getEyeY() + 0.35, citizen.getZ(),
                                2, 0.25, 0.15, 0.25, 0.01);
                    }
                }
                if (clapTicks == 0) {
                    giveUpTicks = 0;
                }
            } else if (citizen.distanceToSqr(dest.x, citizen.getY(), dest.z) <= 2.6 || citizen.getNavigation().isDone()) {
                citizen.getNavigation().stop();
                clapTicks = 36 + citizen.getRandom().nextInt(32);
            }
        }

        @Override
        public void stop() {
            dest = null;
            lookTarget = null;
            pauseTicks = 12 + citizen.getRandom().nextInt(24);
        }
    }
}
