package com.zottaks.clashcraft.entity;

import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.battle.BattleService;
import com.zottaks.clashcraft.registry.ModEntities;
import com.zottaks.clashcraft.village.DefenseService;
import com.zottaks.clashcraft.village.PlayerVillage;
import com.zottaks.clashcraft.village.VillageFx;
import com.zottaks.clashcraft.village.VillageSavedData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * High-arcing Clash of Clans-style mortar cannonball fired from a Mortar defense.
 * Immutable trajectory parameters are synced once at spawn; the client integrates
 * its own monotonic tick clock and ignores server move/teleport packets so the arc
 * glides smoothly at any framerate with zero jitter or teleporting.
 */
public class MortarShellEntity extends Entity {
    private static final EntityDataAccessor<Float> DATA_START_X =
            SynchedEntityData.defineId(MortarShellEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_START_Y =
            SynchedEntityData.defineId(MortarShellEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_START_Z =
            SynchedEntityData.defineId(MortarShellEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TARGET_X =
            SynchedEntityData.defineId(MortarShellEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TARGET_Y =
            SynchedEntityData.defineId(MortarShellEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_TARGET_Z =
            SynchedEntityData.defineId(MortarShellEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ARC_HEIGHT =
            SynchedEntityData.defineId(MortarShellEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_FLIGHT_TICKS =
            SynchedEntityData.defineId(MortarShellEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_SHELL_LEVEL =
            SynchedEntityData.defineId(MortarShellEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ENEMY_SHELL =
            SynchedEntityData.defineId(MortarShellEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_READY =
            SynchedEntityData.defineId(MortarShellEntity.class, EntityDataSerializers.BOOLEAN);

    // Server-only state
    private boolean initializedOnServer = false;
    private int serverElapsed = 0;
    private boolean fromEnemyBattle = false;
    private UUID ownerId = null;
    private float damage = 10.0F;
    private double splashRadius = 3.2;

    // Client-only monotonic flight clock (never overwritten by network packets)
    private boolean clientStarted = false;
    private int clientElapsed = 0;

    public MortarShellEntity(EntityType<? extends MortarShellEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    public static void launch(
            ServerLevel level,
            Vec3 muzzle,
            Vec3 targetGround,
            float damage,
            double splashRadius,
            int shellLevel,
            boolean fromEnemyBattle,
            UUID ownerId
    ) {
        MortarShellEntity shell = ModEntities.MORTAR_SHELL.get().create(level);
        if (shell == null) {
            return;
        }
        double horizDist = Math.hypot(targetGround.x - muzzle.x, targetGround.z - muzzle.z);
        int flightTicks = Mth.clamp((int) Math.round(24.0 + horizDist * 0.55), 26, 40);
        float arcHeight = Mth.clamp((float) (9.0 + horizDist * 0.28), 9.5F, 15.5F);

        shell.entityData.set(DATA_START_X, (float) muzzle.x);
        shell.entityData.set(DATA_START_Y, (float) muzzle.y);
        shell.entityData.set(DATA_START_Z, (float) muzzle.z);
        shell.entityData.set(DATA_TARGET_X, (float) targetGround.x);
        shell.entityData.set(DATA_TARGET_Y, (float) targetGround.y);
        shell.entityData.set(DATA_TARGET_Z, (float) targetGround.z);
        shell.entityData.set(DATA_ARC_HEIGHT, arcHeight);
        shell.entityData.set(DATA_FLIGHT_TICKS, flightTicks);
        shell.entityData.set(DATA_SHELL_LEVEL, Mth.clamp(shellLevel, 1, 3));
        shell.entityData.set(DATA_ENEMY_SHELL, fromEnemyBattle);
        shell.entityData.set(DATA_READY, true);

        shell.initializedOnServer = true;
        shell.serverElapsed = 0;
        shell.fromEnemyBattle = fromEnemyBattle;
        shell.ownerId = ownerId;
        shell.damage = damage;
        shell.splashRadius = splashRadius;

        shell.setPos(muzzle.x, muzzle.y, muzzle.z);
        shell.xo = shell.xOld = muzzle.x;
        shell.yo = shell.yOld = muzzle.y;
        shell.zo = shell.zOld = muzzle.z;
        level.addFreshEntity(shell);

        // Deep muffled Clash of Clans mortar "THOOM!" + upward smoke & flash puff from the cauldron mouth
        VillageFx.playSound(level, muzzle.x, muzzle.y, muzzle.z,
                SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, 1.0F, 0.46F);
        VillageFx.playSound(level, muzzle.x, muzzle.y, muzzle.z,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 0.42F, 0.54F);
        VillageFx.spawnParticles(level, ParticleTypes.CAMPFIRE_COSY_SMOKE,
                muzzle.x, muzzle.y + 0.2, muzzle.z, 6, 0.22, 0.15, 0.22, 0.06);
        VillageFx.spawnParticles(level, ParticleTypes.FLAME,
                muzzle.x, muzzle.y + 0.15, muzzle.z, 6, 0.18, 0.18, 0.18, 0.06);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_START_X, 0.0F);
        builder.define(DATA_START_Y, 0.0F);
        builder.define(DATA_START_Z, 0.0F);
        builder.define(DATA_TARGET_X, 0.0F);
        builder.define(DATA_TARGET_Y, 0.0F);
        builder.define(DATA_TARGET_Z, 0.0F);
        builder.define(DATA_ARC_HEIGHT, 10.0F);
        builder.define(DATA_FLIGHT_TICKS, 32);
        builder.define(DATA_SHELL_LEVEL, 1);
        builder.define(DATA_ENEMY_SHELL, false);
        builder.define(DATA_READY, false);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (this.level().isClientSide && !clientStarted && this.entityData.get(DATA_READY)) {
            initClientClock();
        }
    }

    private void initClientClock() {
        clientStarted = true;
        clientElapsed = 0;
        Vec3 start = getArcPosition(0.0);
        this.xo = this.xOld = start.x;
        this.yo = this.yOld = start.y;
        this.zo = this.zOld = start.z;
        this.setPos(start.x, start.y, start.z);
    }

    public boolean isClientReady() {
        if (!clientStarted && this.entityData.get(DATA_READY)) {
            initClientClock();
        }
        return clientStarted && clientElapsed <= getFlightTicks() + 2;
    }

    public double getSmoothProgress(float partialTick) {
        if (clientElapsed <= 0) {
            return 0.0;
        }
        int flight = getFlightTicks();
        double age = (clientElapsed - 1.0) + partialTick;
        return Mth.clamp(age / (double) flight, 0.0, 1.0);
    }

    public int getFlightTicks() {
        return Math.max(1, this.entityData.get(DATA_FLIGHT_TICKS));
    }

    public int getShellLevel() {
        return this.entityData.get(DATA_SHELL_LEVEL);
    }

    public boolean isEnemyShell() {
        return this.entityData.get(DATA_ENEMY_SHELL);
    }

    public Vec3 getTargetPosition() {
        return new Vec3(
                this.entityData.get(DATA_TARGET_X),
                this.entityData.get(DATA_TARGET_Y),
                this.entityData.get(DATA_TARGET_Z)
        );
    }

    /**
     * Evaluates the smooth high-arcing trajectory for normalized progress {@code t} in {@code [0, 1]}.
     * Uses a slightly skewed apex so the cannonball hangs briefly near the peak and plunges straight down.
     */
    public Vec3 getArcPosition(double t) {
        double ct = Mth.clamp(t, 0.0, 1.0);
        double sx = this.entityData.get(DATA_START_X);
        double sy = this.entityData.get(DATA_START_Y);
        double sz = this.entityData.get(DATA_START_Z);
        double tx = this.entityData.get(DATA_TARGET_X);
        double ty = this.entityData.get(DATA_TARGET_Y);
        double tz = this.entityData.get(DATA_TARGET_Z);
        double arc = this.entityData.get(DATA_ARC_HEIGHT);

        double u = Math.pow(ct, 0.86);
        double x = Mth.lerp(ct, sx, tx);
        double z = Mth.lerp(ct, sz, tz);
        double y = Mth.lerp(ct, sy, ty) + 4.0 * arc * u * (1.0 - u);
        return new Vec3(x, y, z);
    }

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        // Client position is driven strictly by the deterministic arc clock; ignore network move packets.
    }

    @Override
    public void tick() {
        this.tickCount++;
        int flight = getFlightTicks();
        if (!this.level().isClientSide) {
            if (!initializedOnServer) {
                this.discard();
                return;
            }
            serverElapsed++;
            this.xo = this.xOld = this.getX();
            this.yo = this.yOld = this.getY();
            this.zo = this.zOld = this.getZ();
            Vec3 pos = getArcPosition((double) serverElapsed / (double) flight);
            this.setPos(pos.x, pos.y, pos.z);

            if (serverElapsed >= flight) {
                detonate((ServerLevel) this.level());
                this.discard();
            }
        } else {
            if (!clientStarted) {
                if (this.entityData.get(DATA_READY)) {
                    initClientClock();
                } else {
                    return;
                }
            }
            Vec3 prev = getArcPosition((double) clientElapsed / (double) flight);
            clientElapsed++;
            Vec3 curr = getArcPosition((double) clientElapsed / (double) flight);
            this.xo = this.xOld = prev.x;
            this.yo = this.yOld = prev.y;
            this.zo = this.zOld = prev.z;
            this.setPos(curr.x, curr.y, curr.z);

            if (clientElapsed <= flight) {
                // Clean soft cannonball smoke trail (no fuse sparks)
                this.level().addAlwaysVisibleParticle(ParticleTypes.SMOKE, true,
                        curr.x + (random.nextDouble() - 0.5) * 0.14,
                        curr.y + (random.nextDouble() - 0.5) * 0.14,
                        curr.z + (random.nextDouble() - 0.5) * 0.14,
                        0.0, 0.012, 0.0);
                if (clientElapsed % 3 == 0) {
                    this.level().addAlwaysVisibleParticle(ParticleTypes.LARGE_SMOKE, true,
                            curr.x, curr.y, curr.z, 0.0, 0.008, 0.0);
                }
            }
        }
    }

    private void detonate(ServerLevel level) {
        Vec3 impact = getTargetPosition();
        double tx = impact.x;
        double ty = impact.y;
        double tz = impact.z;

        // Impact boom (heard anchored to Town Hall via VillageFx)
        VillageFx.playSound(level, tx, ty + 0.5, tz,
                SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.0F, 0.68F);

        // CoC-style ground burst + expanding dust ring
        VillageFx.spawnParticles(level, ParticleTypes.EXPLOSION, tx, ty + 0.45, tz, 1, 0.0, 0.0, 0.0, 0.0);
        for (int i = 0; i < 5; i++) {
            double ang = (Math.PI * 2.0 * i) / 5.0;
            VillageFx.spawnParticles(level, ParticleTypes.EXPLOSION,
                    tx + Math.cos(ang) * 1.15, ty + 0.35, tz + Math.sin(ang) * 1.15,
                    1, 0.08, 0.08, 0.08, 0.0);
        }
        VillageFx.spawnParticles(level, ParticleTypes.FLAME, tx, ty + 0.4, tz, 14, 0.85, 0.32, 0.85, 0.10);
        VillageFx.spawnParticles(level, ParticleTypes.CLOUD, tx, ty + 0.25, tz, 18, 1.15, 0.22, 1.15, 0.09);
        VillageFx.spawnParticles(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, tx, ty + 0.4, tz, 6, 0.65, 0.25, 0.65, 0.04);

        double r = splashRadius;
        double rSqr = r * r;
        AABB box = new AABB(tx - r, ty - 2.5, tz - r, tx + r, ty + 4.0, tz + r);
        DamageSource source = level.damageSources().explosion(null, null);

        if (fromEnemyBattle) {
            if (ownerId == null || !BattleService.isInBattle(ownerId)) {
                return;
            }
            List<AlliedTroopEntity> victims = level.getEntitiesOfClass(AlliedTroopEntity.class, box,
                    a -> a.isAlive() && !a.isRemoved() && ownerId.equals(a.getBattleAttackerId())
                            && horizDistSqr(a, tx, tz) <= rSqr);
            for (AlliedTroopEntity a : victims) {
                a.invulnerableTime = 0;
                a.hurt(source, damage);
                if (a.isAlive()) {
                    double kbScale = a.getTroopType() == TroopType.GIANT ? 0.22 : 1.0;
                    applyKnockback(a, tx, tz, 0.52 * kbScale, 0.32 * kbScale);
                }
            }
        } else {
            VillageSavedData data = VillageSavedData.get(level);
            PlayerVillage village = ownerId != null ? data.getIfPresent(ownerId) : null;
            List<LivingEntity> victims = level.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && !e.isRemoved() && !(e instanceof Player)
                            && e instanceof Enemy && !DefenseService.isAirborne(e)
                            && horizDistSqr(e, tx, tz) <= rSqr);
            boolean killedAny = false;
            for (LivingEntity victim : victims) {
                if (village != null) {
                    if (DefenseService.applyTowerDamage(level, village, victim, source, damage)) {
                        killedAny = true;
                    }
                } else {
                    victim.invulnerableTime = 0;
                    victim.hurt(source, damage);
                }
                if (victim.isAlive()) {
                    double kbScale = (victim instanceof GiantEntity) ? 0.22 : 1.0;
                    applyKnockback(victim, tx, tz, 0.58 * kbScale, 0.36 * kbScale);
                }
            }
            if (killedAny && ownerId != null) {
                DefenseService.onAsyncDefenseKill(level, data, village, ownerId);
            }
        }
    }

    private static double horizDistSqr(Entity e, double x, double z) {
        double dx = e.getX() - x;
        double dz = e.getZ() - z;
        return dx * dx + dz * dz;
    }

    private void applyKnockback(LivingEntity victim, double cx, double cz, double horiz, double vert) {
        double dx = victim.getX() - cx;
        double dz = victim.getZ() - cz;
        double len = Math.hypot(dx, dz);
        if (len < 0.05) {
            double ang = this.random.nextDouble() * Math.PI * 2.0;
            dx = Math.cos(ang);
            dz = Math.sin(ang);
            len = 1.0;
        }
        victim.push((dx / len) * horiz, vert, (dz / len) * horiz);
        victim.hurtMarked = true;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isNoGravity() {
        return true;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 384.0 * 384.0;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.initializedOnServer = false;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
