package com.zottaks.clashcraft.entity;

import com.zottaks.clashcraft.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public class GoblinEntity extends ClashTroopEntity {

    public GoblinEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        if (!level.isClientSide) {
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STONE_SWORD));
            setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.GOLD_NUGGET));
            setDropChance(EquipmentSlot.MAINHAND, 0.0F);
            setDropChance(EquipmentSlot.OFFHAND, 0.0F);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.MOVEMENT_SPEED, 0.36)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    @Override
    public TargetPriority getTargetPriority() {
        return TargetPriority.RESOURCES;
    }

    @Override
    public boolean stealsStoredResources() {
        return true;
    }

    @Override
    protected double getRaidMoveSpeed() {
        return 1.2;
    }

    @Override
    protected int getRaidSwingInterval() {
        return 16;
    }

    @Override
    public int getGoldBounty() {
        return 15;
    }

    @Override
    protected int getBaseXpReward() {
        return 5;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.GOBLIN_VOICE.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.PILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.PILLAGER_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 1.45F;
    }
}
