package com.zottaks.clashcraft.entity;

import com.zottaks.clashcraft.registry.ModSounds;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

public class GiantEntity extends ClashTroopEntity {

    public GiantEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 78.0)
                .add(Attributes.MOVEMENT_SPEED, 0.21)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.65)
                .add(Attributes.ARMOR, 4.0);
    }

    @Override
    public TargetPriority getTargetPriority() {
        return TargetPriority.DEFENSES;
    }

    @Override
    protected double getRaidReach() {
        return 2.9;
    }

    @Override
    protected int getRaidSwingInterval() {
        return 30;
    }

    @Override
    public int getGoldBounty() {
        return 40;
    }

    @Override
    protected int getBaseXpReward() {
        return 12;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return ModSounds.GIANT_VOICE.get();
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.IRON_GOLEM_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.IRON_GOLEM_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return 0.72F;
    }
}
