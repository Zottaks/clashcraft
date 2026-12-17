package com.zottaks.clashcraft.entity;

import com.zottaks.clashcraft.army.TroopLevelStats;
import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.village.PlayerVillage;
import com.zottaks.clashcraft.village.VillageFx;
import com.zottaks.clashcraft.village.VillageSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

/**
 * Friendly trained Clash of Clans troop stationed around an Army Camp campfire.
 * Troops equip progressively better gear as they are upgraded in the Laboratory and
 * rally out to defend the village when hostile mobs or raid waves approach.
 */
public class AlliedTroopEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> DATA_TROOP_TYPE =
            SynchedEntityData.defineId(AlliedTroopEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_TROOP_LEVEL =
            SynchedEntityData.defineId(AlliedTroopEntity.class, EntityDataSerializers.INT);

    private UUID ownerId;
    private UUID campId;
    private UUID battleAttackerId;
    private double homeX;
    private double homeY;
    private double homeZ;
    private boolean hasHome;
    private int healTicks;

    public AlliedTroopEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 30.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 96.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TROOP_TYPE, TroopType.BARBARIAN.ordinal());
        builder.define(DATA_TROOP_LEVEL, 1);
    }

    public TroopType getTroopType() {
        TroopType t = TroopType.byOrdinal(this.entityData.get(DATA_TROOP_TYPE));
        return t != null ? t : TroopType.BARBARIAN;
    }

    public int getTroopLevel() {
        return Math.max(1, this.entityData.get(DATA_TROOP_LEVEL));
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public UUID getCampId() {
        return campId;
    }

    public UUID getBattleAttackerId() {
        return battleAttackerId;
    }

    public boolean isBattleAttacker() {
        return battleAttackerId != null;
    }

    public void configureForBattle(UUID attackerPlayerId, TroopType troopType, int level, Vec3 fallbackCenter) {
        this.battleAttackerId = attackerPlayerId;
        this.ownerId = attackerPlayerId;
        this.campId = null;
        this.entityData.set(DATA_TROOP_TYPE, troopType.ordinal());
        this.entityData.set(DATA_TROOP_LEVEL, Math.max(1, Math.min(troopType.getMaxLevel(), level)));
        setHome(fallbackCenter);
        applyStatsAndGear();
    }

    public void configure(UUID ownerId, UUID campId, TroopType troopType, int level, Vec3 homePos) {
        this.ownerId = ownerId;
        this.campId = campId;
        this.entityData.set(DATA_TROOP_TYPE, troopType.ordinal());
        this.entityData.set(DATA_TROOP_LEVEL, Math.max(1, Math.min(troopType.getMaxLevel(), level)));
        setHome(homePos);
        applyStatsAndGear();
    }

    public void updateLevel(int level) {
        TroopType t = getTroopType();
        int clamped = Math.max(1, Math.min(t.getMaxLevel(), level));
        if (getTroopLevel() != clamped) {
            this.entityData.set(DATA_TROOP_LEVEL, clamped);
            applyStatsAndGear();
        }
    }

    public void setHome(Vec3 homePos) {
        this.homeX = homePos.x;
        this.homeY = homePos.y;
        this.homeZ = homePos.z;
        this.hasHome = true;
    }

    public void applyStatsAndGear() {
        TroopType t = getTroopType();
        int lv = getTroopLevel();
        TroopLevelStats stats = t.getStats(lv);

        AttributeInstance hp = this.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.setBaseValue(stats.maxHealth());
            this.setHealth(stats.maxHealth());
        }
        AttributeInstance spd = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (spd != null) {
            spd.setBaseValue(t.getMoveSpeed());
        }
        AttributeInstance follow = this.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) {
            follow.setBaseValue(96.0);
        }
        AttributeInstance kb = this.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (kb != null) {
            kb.setBaseValue(t == TroopType.GIANT ? 0.65 : 0.05 * (lv - 1));
        }

        if (!this.level().isClientSide) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                this.setItemSlot(slot, ItemStack.EMPTY);
                this.setDropChance(slot, 0.0F);
            }
            switch (t) {
                case BARBARIAN -> {
                    ItemStack sword = switch (lv) {
                        case 1 -> new ItemStack(Items.WOODEN_SWORD);
                        case 2 -> new ItemStack(Items.STONE_SWORD);
                        default -> new ItemStack(Items.IRON_SWORD);
                    };
                    this.setItemSlot(EquipmentSlot.MAINHAND, sword);
                    if (lv == 3) {
                        this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
                    } else if (lv >= 4) {
                        this.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));
                    }
                }
                case ARCHER -> {
                    this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                    if (lv >= 3) {
                        this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.LEATHER_BOOTS));
                    }
                    if (lv >= 4) {
                        this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.GOLDEN_BOOTS));
                    }
                }
                case GOBLIN -> {
                    ItemStack blade = switch (lv) {
                        case 1 -> new ItemStack(Items.WOODEN_SWORD);
                        case 2 -> new ItemStack(Items.STONE_SWORD);
                        case 3 -> new ItemStack(Items.IRON_SWORD);
                        default -> new ItemStack(Items.GOLDEN_SWORD);
                    };
                    this.setItemSlot(EquipmentSlot.MAINHAND, blade);
                    if (lv >= 2) {
                        this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.GOLD_NUGGET));
                    }
                }
                case GIANT -> {
                    if (lv >= 3) {
                        this.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
                    }
                    if (lv >= 4) {
                        this.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
                    }
                }
                case WALL_BREAKER -> {
                    this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.TNT));
                }
                case WIZARD -> {
                    if (lv >= 3) {
                        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BLAZE_ROD));
                        this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.FIRE_CHARGE));
                    } else {
                        this.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.FIRE_CHARGE));
                        this.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.BLAZE_POWDER));
                    }
                }
            }
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new AttackEnemyBaseGoal(this));
        this.goalSelector.addGoal(2, new DefendCampGoal(this));
        this.goalSelector.addGoal(3, new GuardCampGoal(this));
        this.goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide && this.battleAttackerId != null) {
            if (com.zottaks.clashcraft.battle.BattleService.getSession(this.battleAttackerId) == null) {
                this.discard();
            }
            return;
        }
        if (!this.level().isClientSide && ++healTicks >= 40) {
            healTicks = 0;
            if (this.getHealth() < this.getMaxHealth() && this.hasHome && this.distanceToSqr(homeX, homeY, homeZ) < 16.0) {
                this.heal(2.0F);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Immune to our own Army Camp campfire/fire and accidental player/allied hits
        if (source.is(DamageTypeTags.IS_FIRE)
                || source.getEntity() instanceof Player
                || source.getEntity() instanceof AlliedTroopEntity) {
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false; // Never intercept RTS clicks on buildings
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
        tag.putString("TroopType", getTroopType().getId());
        tag.putInt("TroopLevel", getTroopLevel());
        if (ownerId != null) tag.putUUID("OwnerId", ownerId);
        if (campId != null) tag.putUUID("CampId", campId);
        if (battleAttackerId != null) tag.putUUID("BattleAttackerId", battleAttackerId);
        if (hasHome) {
            tag.putBoolean("HasHome", true);
            tag.putDouble("HX", homeX);
            tag.putDouble("HY", homeY);
            tag.putDouble("HZ", homeZ);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        TroopType t = TroopType.byId(tag.getString("TroopType"));
        if (t != null) this.entityData.set(DATA_TROOP_TYPE, t.ordinal());
        int lv = Math.max(1, tag.getInt("TroopLevel"));
        this.entityData.set(DATA_TROOP_LEVEL, lv);
        this.ownerId = tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : null;
        this.campId = tag.hasUUID("CampId") ? tag.getUUID("CampId") : null;
        this.battleAttackerId = tag.hasUUID("BattleAttackerId") ? tag.getUUID("BattleAttackerId") : null;
        this.hasHome = tag.getBoolean("HasHome");
        if (this.hasHome) {
            this.homeX = tag.getDouble("HX");
            this.homeY = tag.getDouble("HY");
            this.homeZ = tag.getDouble("HZ");
        }
        applyStatsAndGear();
    }

    private static final class DefendCampGoal extends Goal {
        private final AlliedTroopEntity troop;
        private LivingEntity target;
        private int scanCooldown;
        private int attackCooldown;
        private int repathCooldown;

        private DefendCampGoal(AlliedTroopEntity troop) {
            this.troop = troop;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (troop.isBattleAttacker()) return false;
            if (!(troop.level() instanceof ServerLevel sl)) return false;
            if (--scanCooldown > 0) return false;
            scanCooldown = 12;
            double cx = troop.hasHome ? troop.homeX : troop.getX();
            double cy = troop.hasHome ? troop.homeY : troop.getY();
            double cz = troop.hasHome ? troop.homeZ : troop.getZ();
            double radius = 26.0;
            AABB box = new AABB(cx - radius, cy - 10, cz - radius, cx + radius, cy + 14, cz + radius);
            List<LivingEntity> enemies = sl.getEntitiesOfClass(LivingEntity.class, box,
                    e -> e.isAlive() && !e.isRemoved() && e instanceof Enemy && !(e instanceof Player));
            if (enemies.isEmpty()) return false;
            enemies.sort(Comparator.comparingDouble(e -> e.distanceToSqr(troop)));
            this.target = enemies.get(0);
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            if (target == null || !target.isAlive() || target.isRemoved()) return false;
            if (troop.hasHome && target.distanceToSqr(troop.homeX, troop.homeY, troop.homeZ) > 34.0 * 34.0) {
                return false;
            }
            return true;
        }

        @Override
        public void start() {
            repathCooldown = 0;
        }

        @Override
        public void stop() {
            target = null;
            troop.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (target == null || !(troop.level() instanceof ServerLevel sl)) return;
            TroopType type = troop.getTroopType();
            TroopLevelStats stats = type.getStats(troop.getTroopLevel());
            troop.getLookControl().setLookAt(target, 30.0F, 30.0F);

            double distSqr = troop.distanceToSqr(target);
            double range = type.getAttackRange();
            if (distSqr <= range * range) {
                troop.getNavigation().stop();
                if (--attackCooldown <= 0) {
                    attackCooldown = type.getAttackCooldownTicks();
                    troop.swing(InteractionHand.MAIN_HAND);
                    boolean splashHit = (type == TroopType.WIZARD || type == TroopType.WALL_BREAKER);
                    if (type == TroopType.WIZARD) {
                        spawnWizardFireballTrail(sl, troop.getEyePosition(), target.getEyePosition(), troop.getTroopLevel());
                        VillageFx.playSound(sl, troop.getX(), troop.getEyeY(), troop.getZ(),
                                SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.72F, 1.15F);
                        VillageFx.spawnParticles(sl, ParticleTypes.EXPLOSION, target.getX(), target.getEyeY(), target.getZ(),
                                1, 0.12, 0.12, 0.12, 0.0);
                    } else if (type == TroopType.WALL_BREAKER) {
                        // Home defense: tosses a small blast charge without sacrificing the trained troop
                        VillageFx.spawnParticles(sl, ParticleTypes.EXPLOSION, target.getX(), target.getY() + 0.6, target.getZ(),
                                1, 0.15, 0.15, 0.15, 0.0);
                        VillageFx.spawnParticles(sl, ParticleTypes.FLAME, target.getX(), target.getY() + 0.6, target.getZ(),
                                8, 0.35, 0.25, 0.35, 0.06);
                        VillageFx.playSound(sl, target.getX(), target.getY(), target.getZ(),
                                SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.PLAYERS, 0.78F, 0.9F);
                    } else if (type.isRanged()) {
                        Vec3 from = troop.getEyePosition();
                        Vec3 to = target.getEyePosition();
                        for (int i = 1; i <= 7; i++) {
                            double t = i / 8.0;
                            VillageFx.spawnParticles(sl, ParticleTypes.CRIT,
                                    Mth.lerp(t, from.x, to.x),
                                    Mth.lerp(t, from.y, to.y) + Math.sin(t * Math.PI) * 0.35,
                                    Mth.lerp(t, from.z, to.z),
                                    1, 0.01, 0.01, 0.01, 0.0);
                        }
                        VillageFx.playSound(sl, from.x, from.y, from.z, SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.65F, 1.3F);
                    } else {
                        VillageFx.spawnParticles(sl, ParticleTypes.CRIT, target.getX(), target.getEyeY(), target.getZ(),
                                4, 0.2, 0.2, 0.2, 0.04);
                        VillageFx.playSound(sl, target.getX(), target.getY(), target.getZ(),
                                type == TroopType.GIANT ? SoundEvents.IRON_GOLEM_ATTACK : SoundEvents.PLAYER_ATTACK_STRONG,
                                SoundSource.PLAYERS, 0.6F, type == TroopType.GOBLIN ? 1.35F : 1.0F);
                    }
                    float hitDmg = (type == TroopType.WALL_BREAKER) ? stats.attackDamage() * 0.65F : stats.attackDamage();
                    if (splashHit) {
                        double sr = 2.1;
                        AABB splashBox = target.getBoundingBox().inflate(sr);
                        List<LivingEntity> victims = sl.getEntitiesOfClass(LivingEntity.class, splashBox,
                                e -> e.isAlive() && !e.isRemoved() && e instanceof Enemy && !(e instanceof Player));
                        if (!victims.contains(target)) {
                            victims.add(target);
                        }
                        for (LivingEntity victim : victims) {
                            victim.invulnerableTime = 0;
                            victim.hurt(sl.damageSources().mobAttack(troop), hitDmg);
                            if ((!victim.isAlive() || victim.isDeadOrDying()) && troop.ownerId != null) {
                                creditHomeDefenseKill(sl, troop.ownerId, victim);
                            }
                        }
                    } else {
                        target.hurt(sl.damageSources().mobAttack(troop), hitDmg);
                        if ((!target.isAlive() || target.isDeadOrDying()) && troop.ownerId != null) {
                            creditHomeDefenseKill(sl, troop.ownerId, target);
                        }
                    }
                }
            } else if (--repathCooldown <= 0) {
                repathCooldown = 10;
                troop.getNavigation().moveTo(target, 1.25);
            }
        }
    }

    private static void creditHomeDefenseKill(ServerLevel sl, UUID ownerId, LivingEntity victim) {
        VillageSavedData data = VillageSavedData.get(sl);
        PlayerVillage v = data.getIfPresent(ownerId);
        if (v != null) {
            v.incrementDefenseKills();
            int bounty = (victim instanceof ClashTroopEntity ct) ? ct.getGoldBounty() : 10;
            v.addGoldClamped(bounty);
            data.setDirty();
        }
    }

    private static void spawnWizardFireballTrail(ServerLevel sl, Vec3 from, Vec3 to, int level) {
        var flame = level >= 4 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME;
        for (int i = 1; i <= 9; i++) {
            double t = i / 10.0;
            double x = Mth.lerp(t, from.x, to.x);
            double y = Mth.lerp(t, from.y, to.y) + Math.sin(t * Math.PI) * 0.25;
            double z = Mth.lerp(t, from.z, to.z);
            VillageFx.spawnParticles(sl, flame, x, y, z, 2, 0.06, 0.06, 0.06, 0.01);
            if (i % 3 == 0) {
                VillageFx.spawnParticles(sl, ParticleTypes.SMOKE, x, y, z, 1, 0.04, 0.04, 0.04, 0.0);
            }
        }
    }

    private static final class GuardCampGoal extends Goal {
        private final AlliedTroopEntity troop;
        private int idleTicks;

        private GuardCampGoal(AlliedTroopEntity troop) {
            this.troop = troop;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return !troop.isBattleAttacker() && troop.hasHome && troop.distanceToSqr(troop.homeX, troop.homeY, troop.homeZ) > 2.25;
        }

        @Override
        public boolean canContinueToUse() {
            return !troop.isBattleAttacker() && troop.hasHome && troop.distanceToSqr(troop.homeX, troop.homeY, troop.homeZ) > 1.2 && !troop.getNavigation().isDone();
        }

        @Override
        public void start() {
            troop.getNavigation().moveTo(troop.homeX, troop.homeY, troop.homeZ, 1.05);
        }

        @Override
        public void tick() {
            if (++idleTicks % 30 == 0 && troop.getNavigation().isDone()) {
                troop.getNavigation().moveTo(troop.homeX, troop.homeY, troop.homeZ, 1.05);
            }
        }
    }

    /**
     * Clash of Clans-style targeting AI when deployed against a temporary enemy base:
     * Giants prioritize defenses, Goblins prioritize resources (1.5x damage), others hit nearest building.
     * Melee units break through blocking walls when stuck trying to reach their target.
     */
    private static final class AttackEnemyBaseGoal extends Goal {
        private final AlliedTroopEntity troop;
        private com.zottaks.clashcraft.battle.BattleBuilding primaryTarget;
        private com.zottaks.clashcraft.battle.BattleBuilding breakingWall;
        private int attackCooldown;
        private int repathCooldown;
        private int breachCheckCooldown;
        private int stuckTicks;
        private double anchorX;
        private double anchorZ;

        private AttackEnemyBaseGoal(AlliedTroopEntity troop) {
            this.troop = troop;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!troop.isBattleAttacker() || !(troop.level() instanceof ServerLevel)) return false;
            var session = com.zottaks.clashcraft.battle.BattleService.getSession(troop.battleAttackerId);
            return session != null && session.phase == com.zottaks.clashcraft.battle.BattlePhase.FIGHTING;
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public void start() {
            primaryTarget = null;
            breakingWall = null;
            repathCooldown = 0;
            breachCheckCooldown = 16;
            stuckTicks = 0;
            anchorX = troop.getX();
            anchorZ = troop.getZ();
        }

        @Override
        public void stop() {
            primaryTarget = null;
            breakingWall = null;
            troop.getNavigation().stop();
        }

        private static double getReach(TroopType type) {
            if (type.isRanged()) {
                return type.getAttackRange();
            }
            if (type == TroopType.GIANT) {
                return 2.65;
            }
            if (type == TroopType.WALL_BREAKER) {
                return 1.95;
            }
            return 2.15;
        }

        @Override
        public void tick() {
            if (!(troop.level() instanceof ServerLevel sl)) return;
            var session = com.zottaks.clashcraft.battle.BattleService.getSession(troop.battleAttackerId);
            if (session == null || session.phase != com.zottaks.clashcraft.battle.BattlePhase.FIGHTING) return;

            TroopType type = troop.getTroopType();
            double reach = getReach(type);

            if (breakingWall != null && breakingWall.isDestroyed()) {
                breakingWall = null;
                repathCooldown = 0;
                stuckTicks = 0;
            }
            if (primaryTarget == null || primaryTarget.isDestroyed()) {
                breakingWall = null;
                primaryTarget = choosePrimaryTarget(session, type, reach);
                repathCooldown = 0;
                stuckTicks = 0;
                if (primaryTarget == null) {
                    troop.getNavigation().stop();
                    return;
                }
            }

            // If chewing through a blocking wall, periodically check whether a nearby breach opened
            if (breakingWall != null && type != TroopType.WALL_BREAKER && --breachCheckCooldown <= 0) {
                breachCheckCooldown = 18;
                Path check = findBestPathTo(primaryTarget, reach);
                if (isPathReachable(check, primaryTarget, reach)) {
                    breakingWall = null;
                    troop.getNavigation().moveTo(check, getMoveModifier(type));
                    repathCooldown = 14;
                    stuckTicks = 0;
                }
            }

            var active = (breakingWall != null) ? breakingWall : primaryTarget;
            double activeReach = (active.getType().isWall() && !type.isRanged())
                    ? (type == TroopType.GIANT ? 2.45 : 1.95)
                    : reach;

            // If the primary non-wall target is already in range (e.g., Archer/Wizard firing over a wall), hit it directly
            if (breakingWall != null && primaryTarget.horizontalDistanceTo(troop.getX(), troop.getZ()) <= reach) {
                breakingWall = null;
                active = primaryTarget;
                activeReach = reach;
            }

            Vec3 center = active.getCenter();
            troop.getLookControl().setLookAt(center.x, center.y, center.z, 30.0F, 30.0F);
            double edgeDist = active.horizontalDistanceTo(troop.getX(), troop.getZ());

            if (edgeDist <= activeReach) {
                troop.getNavigation().stop();
                stuckTicks = 0;
                anchorX = troop.getX();
                anchorZ = troop.getZ();

                if (type == TroopType.WALL_BREAKER) {
                    detonateWallBreaker(sl, session, active);
                    return;
                }

                if (--attackCooldown <= 0) {
                    attackCooldown = type.getAttackCooldownTicks();
                    troop.swing(InteractionHand.MAIN_HAND);
                    TroopLevelStats stats = type.getStats(troop.getTroopLevel());
                    // Slightly tuned building damage so battles finish briskly inside 3 minutes
                    float dmg = stats.attackDamage() * 2.1F;
                    if (type == TroopType.GOBLIN && active.isResourceTarget()) {
                        dmg *= 1.5F;
                    }
                    Vec3 hitPos = active.closestEdgePoint(troop.getX(), troop.getZ()).add(0, 1.0, 0);
                    if (type == TroopType.WIZARD) {
                        spawnWizardFireballTrail(sl, troop.getEyePosition(), hitPos, troop.getTroopLevel());
                        VillageFx.playSound(sl, troop.getX(), troop.getEyeY(), troop.getZ(),
                                SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.68F, 1.12F);
                        VillageFx.spawnParticles(sl, ParticleTypes.EXPLOSION, hitPos.x, hitPos.y, hitPos.z,
                                1, 0.12, 0.12, 0.12, 0.0);
                        com.zottaks.clashcraft.battle.BattleService.damageBuilding(sl, session, active, dmg, hitPos);
                        // Splash damage around the Wizard fireball impact (2.1-block radius)
                        for (var other : session.buildings) {
                            if (other == active || other.isDestroyed()) continue;
                            if (other.horizontalDistanceTo(hitPos.x, hitPos.z) <= 2.1) {
                                Vec3 oh = other.closestEdgePoint(hitPos.x, hitPos.z).add(0, 0.9, 0);
                                com.zottaks.clashcraft.battle.BattleService.damageBuilding(sl, session, other, dmg * 0.72F, oh);
                            }
                        }
                    } else if (type.isRanged()) {
                        Vec3 from = troop.getEyePosition();
                        for (int i = 1; i <= 7; i++) {
                            double t = i / 8.0;
                            VillageFx.spawnParticles(sl, ParticleTypes.CRIT,
                                    Mth.lerp(t, from.x, hitPos.x),
                                    Mth.lerp(t, from.y, hitPos.y) + Math.sin(t * Math.PI) * 0.45,
                                    Mth.lerp(t, from.z, hitPos.z),
                                    1, 0.01, 0.01, 0.01, 0.0);
                        }
                        VillageFx.playSound(sl, from.x, from.y, from.z, SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 0.55F, 1.3F);
                        com.zottaks.clashcraft.battle.BattleService.damageBuilding(sl, session, active, dmg, hitPos);
                    } else {
                        VillageFx.spawnParticles(sl, ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, 3, 0.2, 0.2, 0.2, 0.04);
                        VillageFx.playSound(sl, hitPos.x, hitPos.y, hitPos.z,
                                type == TroopType.GIANT ? SoundEvents.IRON_GOLEM_ATTACK : SoundEvents.WOOD_HIT,
                                SoundSource.PLAYERS, 0.55F, type == TroopType.GOBLIN ? 1.35F : 0.95F);
                        com.zottaks.clashcraft.battle.BattleService.damageBuilding(sl, session, active, dmg, hitPos);
                    }
                    if (active.isDestroyed()) {
                        if (active == breakingWall) {
                            breakingWall = null;
                        } else {
                            primaryTarget = null;
                        }
                        repathCooldown = 0;
                    }
                }
            } else {
                // Only count as stuck if barely moved from anchor over ~2 full seconds
                double movedFromAnchor = Math.hypot(troop.getX() - anchorX, troop.getZ() - anchorZ);
                if (movedFromAnchor < 0.45) {
                    stuckTicks++;
                    if (stuckTicks >= 42) {
                        stuckTicks = 0;
                        anchorX = troop.getX();
                        anchorZ = troop.getZ();
                        if (breakingWall == null && !active.getType().isWall() && type != TroopType.WALL_BREAKER) {
                            var blocking = findAdjacentWallToward(session, active, 2.8);
                            if (blocking != null) {
                                breakingWall = blocking;
                                breachCheckCooldown = 20;
                                repathCooldown = 0;
                                return;
                            }
                        }
                        repathCooldown = 0;
                    }
                } else {
                    stuckTicks = 0;
                    anchorX = troop.getX();
                    anchorZ = troop.getZ();
                }

                if (--repathCooldown <= 0 || troop.getNavigation().isDone()) {
                    repathCooldown = 16;
                    double speedMod = getMoveModifier(type);
                    Path path = findBestPathTo(active, activeReach);
                    boolean reachable = isPathReachable(path, active, activeReach);

                    if (reachable && path != null) {
                        troop.getNavigation().moveTo(path, speedMod);
                    } else if (breakingWall == null && !active.getType().isWall() && type != TroopType.WALL_BREAKER) {
                        // Primary target is genuinely walled off beyond our reach: break the specific wall blocking our path
                        Node end = (path != null) ? path.getEndNode() : null;
                        var blocking = findBlockingWall(session, active, end);
                        if (blocking != null) {
                            breakingWall = blocking;
                            breachCheckCooldown = 20;
                            Path wp = findBestPathTo(blocking, 1.95);
                            if (wp != null) {
                                troop.getNavigation().moveTo(wp, speedMod);
                            } else {
                                Vec3 we = blocking.closestEdgePoint(troop.getX(), troop.getZ());
                                troop.getMoveControl().setWantedPosition(we.x, we.y, we.z, speedMod);
                            }
                        } else if (path != null) {
                            troop.getNavigation().moveTo(path, speedMod);
                        } else {
                            Vec3 edge = active.closestEdgePoint(troop.getX(), troop.getZ());
                            troop.getMoveControl().setWantedPosition(edge.x, edge.y, edge.z, speedMod);
                        }
                    } else if (path != null) {
                        troop.getNavigation().moveTo(path, speedMod);
                    } else {
                        Vec3 edge = active.closestEdgePoint(troop.getX(), troop.getZ());
                        troop.getMoveControl().setWantedPosition(edge.x, edge.y, edge.z, speedMod);
                    }
                }
            }
        }

        private static double getMoveModifier(TroopType type) {
            return type == TroopType.WALL_BREAKER ? 1.34 : 1.25;
        }

        private void detonateWallBreaker(ServerLevel sl, com.zottaks.clashcraft.battle.BattleSession session,
                                         com.zottaks.clashcraft.battle.BattleBuilding hit) {
            TroopLevelStats stats = TroopType.WALL_BREAKER.getStats(troop.getTroopLevel());
            Vec3 blast = hit.closestEdgePoint(troop.getX(), troop.getZ()).add(0, 0.9, 0);
            float baseDmg = stats.attackDamage();
            double blastRadius = 2.55;

            VillageFx.spawnParticles(sl, ParticleTypes.EXPLOSION, blast.x, blast.y, blast.z, 2, 0.35, 0.25, 0.35, 0.0);
            VillageFx.spawnParticles(sl, ParticleTypes.FLAME, blast.x, blast.y, blast.z, 16, 0.65, 0.4, 0.65, 0.09);
            VillageFx.spawnParticles(sl, ParticleTypes.CLOUD, blast.x, blast.y, blast.z, 14, 0.75, 0.35, 0.75, 0.07);
            VillageFx.playSound(sl, blast.x, blast.y, blast.z,
                    SoundEvents.GENERIC_EXPLODE.value(), SoundSource.PLAYERS, 0.95F, 1.15F);
            VillageFx.playSound(sl, troop.getX(), troop.getY(), troop.getZ(),
                    SoundEvents.SKELETON_DEATH, SoundSource.PLAYERS, 0.7F, 1.35F);

            for (var b : session.buildings) {
                if (b.isDestroyed()) continue;
                if (b == hit || b.horizontalDistanceTo(blast.x, blast.z) <= blastRadius) {
                    float mult = b.getType().isWall() ? 12.0F : 2.5F;
                    Vec3 bp = b.closestEdgePoint(blast.x, blast.z).add(0, 0.8, 0);
                    com.zottaks.clashcraft.battle.BattleService.damageBuilding(sl, session, b, baseDmg * mult, bp);
                }
            }
            troop.discard();
        }

        /**
         * Clash of Clans-style "Rule of 3" target selection:
         * - Wall Breaker targets the nearest wall guarding a live building (falls back to any wall, then any building).
         * - Giant prefers defenses; Goblin prefers resources (incl. Town Hall); others target any non-wall building.
         * - Among the 3 closest eligible buildings, picks the shortest actually reachable path and penalizes walled-off
         *   buildings so troops attack open buildings or use existing breaches instead of chewing random walls.
         */
        private com.zottaks.clashcraft.battle.BattleBuilding choosePrimaryTarget(
                com.zottaks.clashcraft.battle.BattleSession session, TroopType type, double reach) {
            if (type == TroopType.WALL_BREAKER) {
                com.zottaks.clashcraft.battle.BattleBuilding wb = pickWallBreakerTarget(session);
                if (wb != null) return wb;
            }

            List<com.zottaks.clashcraft.battle.BattleBuilding> pool = new ArrayList<>();
            boolean wantDef = (type == TroopType.GIANT);
            boolean wantRes = (type == TroopType.GOBLIN);
            if (wantDef || wantRes) {
                for (var b : session.buildings) {
                    if (b.isDestroyed() || b.getType().isWall()) continue;
                    if (wantDef ? b.getType().isDefense() : b.isResourceTarget()) {
                        pool.add(b);
                    }
                }
            }
            if (pool.isEmpty()) {
                for (var b : session.buildings) {
                    if (b.isDestroyed() || b.getType().isWall()) continue;
                    pool.add(b);
                }
            }
            if (pool.isEmpty()) {
                return null;
            }

            double mx = troop.getX();
            double mz = troop.getZ();
            pool.sort(Comparator.comparingDouble(b -> b.horizontalDistanceTo(mx, mz)));

            int checkCount = Math.min(3, pool.size());
            com.zottaks.clashcraft.battle.BattleBuilding best = pool.get(0);
            double bestScore = Double.MAX_VALUE;
            for (int i = 0; i < checkCount; i++) {
                var candidate = pool.get(i);
                double direct = candidate.horizontalDistanceTo(mx, mz);
                if (direct <= reach) {
                    return candidate;
                }
                Path path = findBestPathTo(candidate, reach);
                double score;
                if (isPathReachable(path, candidate, reach) && path != null) {
                    score = path.getNodeCount();
                } else {
                    score = direct + 26.0;
                }
                if (score < bestScore) {
                    bestScore = score;
                    best = candidate;
                }
            }
            return best;
        }

        private com.zottaks.clashcraft.battle.BattleBuilding pickWallBreakerTarget(
                com.zottaks.clashcraft.battle.BattleSession session) {
            double mx = troop.getX();
            double mz = troop.getZ();
            com.zottaks.clashcraft.battle.BattleBuilding bestGuarding = null;
            double bestGuardingDist = Double.MAX_VALUE;
            com.zottaks.clashcraft.battle.BattleBuilding bestAny = null;
            double bestAnyDist = Double.MAX_VALUE;

            for (var w : session.buildings) {
                if (w.isDestroyed() || !w.getType().isWall()) continue;
                double d = w.horizontalDistanceTo(mx, mz);
                if (d < bestAnyDist) {
                    bestAnyDist = d;
                    bestAny = w;
                }
                if (d < bestGuardingDist) {
                    double wx = w.getOrigin().getX() + 0.5;
                    double wz = w.getOrigin().getZ() + 0.5;
                    boolean guardsBuilding = false;
                    for (var other : session.buildings) {
                        if (other.isDestroyed() || other.getType().isWall()) continue;
                        if (other.horizontalDistanceTo(wx, wz) <= 14.0) {
                            guardsBuilding = true;
                            break;
                        }
                    }
                    if (guardsBuilding) {
                        bestGuardingDist = d;
                        bestGuarding = w;
                    }
                }
            }
            return bestGuarding != null ? bestGuarding : bestAny;
        }

        private Path findBestPathTo(com.zottaks.clashcraft.battle.BattleBuilding b, double reach) {
            var nav = troop.getNavigation();
            int y = b.getOrigin().getY() + 1;
            int minX = b.getOrigin().getX();
            int maxX = minX + b.getType().getSizeX() - 1;
            int minZ = b.getOrigin().getZ();
            int maxZ = minZ + b.getType().getSizeZ() - 1;
            int midX = (minX + maxX) / 2;
            int midZ = (minZ + maxZ) / 2;

            // Try closest exterior edge tile first
            Vec3 edge = b.closestEdgePoint(troop.getX(), troop.getZ());
            int ex = Mth.floor(edge.x);
            int ez = Mth.floor(edge.z);
            if (ex >= minX && ex <= maxX && ez >= minZ && ez <= maxZ) {
                if (Math.abs(troop.getX() - (midX + 0.5)) >= Math.abs(troop.getZ() - (midZ + 0.5))) {
                    ex = troop.getX() < midX + 0.5 ? minX - 1 : maxX + 1;
                } else {
                    ez = troop.getZ() < midZ + 0.5 ? minZ - 1 : maxZ + 1;
                }
            }

            Path best = nav.createPath(new BlockPos(ex, y, ez), 1);
            if (isPathReachable(best, b, reach)) {
                return best;
            }
            double bestEndDist = pathEndDist(best, b);

            // Fall back to the 4 side midpoints just outside the footprint
            BlockPos[] probes = new BlockPos[]{
                    new BlockPos(midX, y, minZ - 1),
                    new BlockPos(midX, y, maxZ + 1),
                    new BlockPos(minX - 1, y, midZ),
                    new BlockPos(maxX + 1, y, midZ)
            };
            for (BlockPos probe : probes) {
                Path p = nav.createPath(probe, 1);
                if (p == null) continue;
                double d = pathEndDist(p, b);
                if (d < bestEndDist - 0.1) {
                    best = p;
                    bestEndDist = d;
                    if (isPathReachable(p, b, reach)) {
                        return p;
                    }
                }
            }
            return best;
        }

        private static double pathEndDist(Path path, com.zottaks.clashcraft.battle.BattleBuilding b) {
            if (path == null || path.getNodeCount() == 0) {
                return Double.MAX_VALUE;
            }
            Node end = path.getEndNode();
            return end == null ? Double.MAX_VALUE : b.horizontalDistanceTo(end.x + 0.5, end.z + 0.5);
        }

        private static boolean isPathReachable(Path path, com.zottaks.clashcraft.battle.BattleBuilding b, double reach) {
            if (path == null || path.getNodeCount() == 0) {
                return false;
            }
            return pathEndDist(path, b) <= reach + 0.75;
        }

        /**
         * Finds the wall segment strictly between the troop (or its dead-end path node) and {@code target}.
         * Never selects an unrelated wall behind or off to the side of the troop.
         */
        private com.zottaks.clashcraft.battle.BattleBuilding findBlockingWall(
                com.zottaks.clashcraft.battle.BattleSession session,
                com.zottaks.clashcraft.battle.BattleBuilding target,
                Node pathEnd) {
            double mx = troop.getX();
            double mz = troop.getZ();
            Vec3 tc = target.getCenter();
            double tx = tc.x;
            double tz = tc.z;
            double segDx = tx - mx;
            double segDz = tz - mz;
            double segLenSqr = segDx * segDx + segDz * segDz;
            double segLen = Math.sqrt(segLenSqr);
            if (segLen < 0.5) return null;

            double endX = pathEnd != null ? (pathEnd.x + 0.5) : mx;
            double endZ = pathEnd != null ? (pathEnd.z + 0.5) : mz;

            com.zottaks.clashcraft.battle.BattleBuilding bestAtEnd = null;
            double bestAtEndScore = Double.MAX_VALUE;
            com.zottaks.clashcraft.battle.BattleBuilding bestOnLine = null;
            double bestOnLineScore = Double.MAX_VALUE;

            for (var w : session.buildings) {
                if (w.isDestroyed() || !w.getType().isWall()) continue;
                double wx = w.getOrigin().getX() + 0.5;
                double wz = w.getOrigin().getZ() + 0.5;
                double dMob = Math.hypot(wx - mx, wz - mz);
                double dTgt = target.horizontalDistanceTo(wx, wz);

                // 1) Wall immediately adjacent to the path's closest dead-end node in the direction of target
                double dEnd = Math.hypot(wx - endX, wz - endZ);
                if (pathEnd != null && dEnd <= 3.0) {
                    double dot = (wx - endX) * (tx - endX) + (wz - endZ) * (tz - endZ);
                    if (dot >= -0.25) {
                        double score = dEnd + dTgt * 1.15;
                        if (score < bestAtEndScore) {
                            bestAtEndScore = score;
                            bestAtEnd = w;
                        }
                    }
                }

                // 2) Wall sitting directly along the straight corridor from troop to target
                double proj = ((wx - mx) * segDx + (wz - mz) * segDz) / segLenSqr;
                if (proj >= -0.02 && proj <= 1.02) {
                    double px = mx + proj * segDx;
                    double pz = mz + proj * segDz;
                    double perp = Math.hypot(wx - px, wz - pz);
                    if (perp <= 2.4) {
                        double score = dMob + dTgt * 1.2 + perp * 2.5;
                        if (score < bestOnLineScore) {
                            bestOnLineScore = score;
                            bestOnLine = w;
                        }
                    }
                }
            }
            return bestOnLine != null ? bestOnLine : bestAtEnd;
        }

        private com.zottaks.clashcraft.battle.BattleBuilding findAdjacentWallToward(
                com.zottaks.clashcraft.battle.BattleSession session,
                com.zottaks.clashcraft.battle.BattleBuilding target,
                double maxDist) {
            double mx = troop.getX();
            double mz = troop.getZ();
            Vec3 tc = target.getCenter();
            double dx = tc.x - mx;
            double dz = tc.z - mz;
            double len = Math.hypot(dx, dz);
            if (len < 0.2) return null;
            dx /= len;
            dz /= len;

            com.zottaks.clashcraft.battle.BattleBuilding best = null;
            double bestDist = maxDist;
            for (var w : session.buildings) {
                if (w.isDestroyed() || !w.getType().isWall()) continue;
                double d = w.horizontalDistanceTo(mx, mz);
                if (d >= bestDist) continue;
                double wx = w.getOrigin().getX() + 0.5 - mx;
                double wz = w.getOrigin().getZ() + 0.5 - mz;
                double wLen = Math.hypot(wx, wz);
                if (wLen > 0.05 && (wx * dx + wz * dz) / wLen >= 0.25) {
                    bestDist = d;
                    best = w;
                }
            }
            return best;
        }
    }
}
