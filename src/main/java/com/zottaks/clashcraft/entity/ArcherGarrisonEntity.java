package com.zottaks.clashcraft.entity;

import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.village.PlayerVillage;
import com.zottaks.clashcraft.village.VillageSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Pink-haired Clash of Clans Archer standing atop each completed Archer Tower.
 * She turns to track enemies, draws her bow when firing, and cleans herself up if the tower is removed.
 */
public class ArcherGarrisonEntity extends PathfinderMob {
    private UUID towerId;
    private UUID ownerId;
    private boolean battleTower;
    private double anchorX;
    private double anchorY;
    private double anchorZ;
    private boolean hasAnchor;
    private int aimHoldTicks;
    private int verifyTicks;

    public ArcherGarrisonEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.setInvulnerable(true);
        this.setSilent(true);
        this.setPersistenceRequired();
        this.noPhysics = true;
        if (!level.isClientSide) {
            this.setItemSlot(EquipmentSlot.MAINHAND, getGarrisonItem());
            this.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        }
    }

    protected ItemStack getGarrisonItem() {
        return new ItemStack(Items.BOW);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0);
    }

    protected BuildingType getSupportedTowerType() {
        return BuildingType.ARCHER_TOWER;
    }

    public void bindToTower(UUID ownerId, UUID towerId, Vec3 perch) {
        this.ownerId = ownerId;
        this.towerId = towerId;
        this.battleTower = false;
        this.anchorX = perch.x;
        this.anchorY = perch.y;
        this.anchorZ = perch.z;
        this.hasAnchor = true;
        this.setPos(perch.x, perch.y, perch.z);
    }

    public void bindToBattleTower(UUID towerId, Vec3 perch) {
        this.ownerId = null;
        this.towerId = towerId;
        this.battleTower = true;
        this.anchorX = perch.x;
        this.anchorY = perch.y;
        this.anchorZ = perch.z;
        this.hasAnchor = true;
        this.setPos(perch.x, perch.y, perch.z);
    }

    public UUID getTowerId() {
        return towerId;
    }

    public void aimAndShootAt(Vec3 targetPos) {
        double dx = targetPos.x - this.getX();
        double dy = targetPos.y - this.getEyeY();
        double dz = targetPos.z - this.getZ();
        double horiz = Math.hypot(dx, dz);
        float yaw = (float) (Mth.atan2(dz, dx) * (180.0 / Math.PI)) - 90.0F;
        float pitch = (float) (-(Mth.atan2(dy, horiz) * (180.0 / Math.PI)));
        this.setYRot(yaw);
        this.setYHeadRot(yaw);
        this.setYBodyRot(yaw);
        this.setXRot(pitch);
        this.aimHoldTicks = 45;
        this.swing(InteractionHand.MAIN_HAND);
    }

    @Override
    protected void registerGoals() {
        // Stationary tower garrison — rotation and shooting are driven by DefenseService.
    }

    @Override
    public void tick() {
        super.tick();
        this.setDeltaMovement(Vec3.ZERO);
        if (this.hasAnchor && this.distanceToSqr(anchorX, anchorY, anchorZ) > 0.002) {
            this.setPos(anchorX, anchorY, anchorZ);
        }
        if (!this.level().isClientSide) {
            if (this.aimHoldTicks > 0) {
                this.aimHoldTicks--;
            } else {
                // Gently scan the horizon while idle
                float sweep = (float) (Math.sin((this.tickCount + this.getId() * 17) * 0.025) * 65.0);
                this.setYRot(sweep);
                this.setYHeadRot(sweep);
                this.setYBodyRot(sweep);
                this.setXRot(6.0F);
            }
            if (!this.battleTower && this.towerId != null && this.ownerId != null && ++this.verifyTicks >= 80) {
                this.verifyTicks = 0;
                if (this.level() instanceof ServerLevel sl) {
                    PlayerVillage village = VillageSavedData.get(sl).getIfPresent(this.ownerId);
                    BuildingInstance tower = village != null ? village.findBuilding(this.towerId) : null;
                    if (tower == null || tower.getType() != getSupportedTowerType() || tower.isBusy() || tower.getLevel() <= 0) {
                        this.discard();
                    }
                }
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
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
        tag.putBoolean("BattleTower", battleTower);
        if (towerId != null) tag.putUUID("TowerId", towerId);
        if (ownerId != null) tag.putUUID("OwnerId", ownerId);
        if (hasAnchor) {
            tag.putBoolean("HasAnchor", true);
            tag.putDouble("AX", anchorX);
            tag.putDouble("AY", anchorY);
            tag.putDouble("AZ", anchorZ);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.battleTower = tag.getBoolean("BattleTower");
        this.towerId = tag.hasUUID("TowerId") ? tag.getUUID("TowerId") : null;
        this.ownerId = tag.hasUUID("OwnerId") ? tag.getUUID("OwnerId") : null;
        this.hasAnchor = tag.getBoolean("HasAnchor");
        if (this.hasAnchor) {
            this.anchorX = tag.getDouble("AX");
            this.anchorY = tag.getDouble("AY");
            this.anchorZ = tag.getDouble("AZ");
        }
    }
}
