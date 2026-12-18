package com.zottaks.clashcraft.entity;

import net.minecraft.sounds.SoundEvent;
import com.zottaks.clashcraft.registry.ModSounds;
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

public class BarbarianEntity extends ClashTroopEntity {

    public BarbarianEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        if (!level.isClientSide) {
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SWORD));
            setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 28.0)
                .add(Attributes.MOVEMENT_SPEED, 0.27)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.ARMOR, 2.0);
    }

    @Override
    public TargetPriority getTargetPriority() {
        return TargetPriority.ANY_BUILDING;
    }

    @Override
    public int getGoldBounty() {
        return 20;
    }

    @Override
    protected int getBaseXpReward() {
        return 7;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.BARBARIAN_VOICE.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.VINDICATOR_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VINDICATOR_DEATH;
    }
}
