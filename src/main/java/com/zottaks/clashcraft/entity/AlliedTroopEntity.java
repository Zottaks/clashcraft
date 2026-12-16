package com.zottaks.clashcraft.entity;

import com.zottaks.clashcraft.army.TroopLevelStats;
import com.zottaks.clashcraft.army.TroopType;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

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
                .add(Attributes.FOLLOW_RANGE, 32.0)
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
                    if (type.isRanged()) {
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
                    target.hurt(sl.damageSources().mobAttack(troop), stats.attackDamage());
                    if ((!target.isAlive() || target.isDeadOrDying()) && troop.ownerId != null) {
                        VillageSavedData data = VillageSavedData.get(sl);
                        PlayerVillage v = data.getIfPresent(troop.ownerId);
                        if (v != null) {
                            v.incrementDefenseKills();
                            int bounty = (target instanceof ClashTroopEntity ct) ? ct.getGoldBounty() : 10;
                            v.addGoldClamped(bounty);
                            data.setDirty();
                        }
                    }
                }
            } else if (--repathCooldown <= 0) {
                repathCooldown = 10;
                troop.getNavigation().moveTo(target, 1.25);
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
        private com.zottaks.clashcraft.battle.BattleBuilding target;
        private int attackCooldown;
        private int repathCooldown;
        private int stuckTicks;
        private double lastX;
        private double lastZ;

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
            target = null;
            repathCooldown = 0;
            stuckTicks = 0;
            lastX = troop.getX();
            lastZ = troop.getZ();
        }

        @Override
        public void stop() {
            target = null;
            troop.getNavigation().stop();
        }

        @Override
        public void tick() {
            if (!(troop.level() instanceof ServerLevel sl)) return;
            var session = com.zottaks.clashcraft.battle.BattleService.getSession(troop.battleAttackerId);
            if (session == null || session.phase != com.zottaks.clashcraft.battle.BattlePhase.FIGHTING) return;

            TroopType type = troop.getTroopType();
            if (target == null || target.isDestroyed()) {
                target = pickTarget(session, type, false);
                repathCooldown = 0;
                stuckTicks = 0;
                if (target == null) return;
            }

            Vec3 center = target.getCenter();
            troop.getLookControl().setLookAt(center.x, center.y, center.z, 30.0F, 30.0F);
            double edgeDist = target.horizontalDistanceTo(troop.getX(), troop.getZ());
            double reach = type.isRanged() ? type.getAttackRange() : 1.75;

            if (edgeDist <= reach) {
                troop.getNavigation().stop();
                stuckTicks = 0;
                if (--attackCooldown <= 0) {
                    attackCooldown = type.getAttackCooldownTicks();
                    troop.swing(InteractionHand.MAIN_HAND);
                    TroopLevelStats stats = type.getStats(troop.getTroopLevel());
                    // Slightly tuned building damage so battles finish briskly inside 3 minutes
                    float dmg = stats.attackDamage() * 2.1F;
                    if (type == TroopType.GOBLIN && target.isResourceTarget()) {
                        dmg *= 1.5F;
                    }
                    Vec3 hitPos = target.closestEdgePoint(troop.getX(), troop.getZ()).add(0, 1.0, 0);
                    if (type.isRanged()) {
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
                    } else {
                        VillageFx.spawnParticles(sl, ParticleTypes.CRIT, hitPos.x, hitPos.y, hitPos.z, 3, 0.2, 0.2, 0.2, 0.04);
                        VillageFx.playSound(sl, hitPos.x, hitPos.y, hitPos.z,
                                type == TroopType.GIANT ? SoundEvents.IRON_GOLEM_ATTACK : SoundEvents.WOOD_HIT,
                                SoundSource.PLAYERS, 0.55F, type == TroopType.GOBLIN ? 1.35F : 0.95F);
                    }
                    com.zottaks.clashcraft.battle.BattleService.damageBuilding(sl, session, target, dmg, hitPos);
                }
            } else {
                // Detect if stuck against an enemy wall and retarget the nearest wall to smash through
                double moved = Math.hypot(troop.getX() - lastX, troop.getZ() - lastZ);
                if (moved < 0.06) {
                    stuckTicks++;
                    if (!type.isRanged() && stuckTicks >= 24 && !target.getType().isWall()) {
                        var wall = pickNearestWall(session, 5.5);
                        if (wall != null) {
                            target = wall;
                            stuckTicks = 0;
                            repathCooldown = 0;
                            return;
                        }
                    }
                } else {
                    stuckTicks = 0;
                }
                lastX = troop.getX();
                lastZ = troop.getZ();

                if (--repathCooldown <= 0 || troop.getNavigation().isDone()) {
                    repathCooldown = 14;
                    Vec3 edge = target.closestEdgePoint(troop.getX(), troop.getZ());
                    boolean ok = troop.getNavigation().moveTo(edge.x, edge.y, edge.z, 1.28);
                    if (!ok && !type.isRanged() && !target.getType().isWall()) {
                        var wall = pickNearestWall(session, 16.0);
                        if (wall != null) {
                            target = wall;
                        }
                    }
                }
            }
        }

        private com.zottaks.clashcraft.battle.BattleBuilding pickTarget(
                com.zottaks.clashcraft.battle.BattleSession session, TroopType type, boolean includeWalls) {
            com.zottaks.clashcraft.battle.BattleBuilding best = null;
            double bestDist = Double.MAX_VALUE;
            boolean wantDef = (type == TroopType.GIANT);
            boolean wantRes = (type == TroopType.GOBLIN);

            if (wantDef || wantRes) {
                for (var b : session.buildings) {
                    if (b.isDestroyed() || b.getType().isWall()) continue;
                    boolean match = wantDef ? b.getType().isDefense() : b.isResourceTarget();
                    if (!match) continue;
                    double d = b.horizontalDistanceTo(troop.getX(), troop.getZ());
                    if (d < bestDist) {
                        bestDist = d;
                        best = b;
                    }
                }
                if (best != null) return best;
            }
            for (var b : session.buildings) {
                if (b.isDestroyed()) continue;
                if (!includeWalls && b.getType().isWall()) continue;
                double d = b.horizontalDistanceTo(troop.getX(), troop.getZ());
                if (d < bestDist) {
                    bestDist = d;
                    best = b;
                }
            }
            return best;
        }

        private com.zottaks.clashcraft.battle.BattleBuilding pickNearestWall(
                com.zottaks.clashcraft.battle.BattleSession session, double maxDist) {
            com.zottaks.clashcraft.battle.BattleBuilding best = null;
            double bestDist = maxDist;
            for (var b : session.buildings) {
                if (b.isDestroyed() || !b.getType().isWall()) continue;
                double d = b.horizontalDistanceTo(troop.getX(), troop.getZ());
                if (d < bestDist) {
                    bestDist = d;
                    best = b;
                }
            }
            return best;
        }
    }
}
