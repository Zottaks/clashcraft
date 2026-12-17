package com.zottaks.clashcraft.entity;

import com.zottaks.clashcraft.building.BuildingType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

/** Stationary wizard shown on each completed Wizard Tower. */
public final class WizardGarrisonEntity extends ArcherGarrisonEntity {
    public WizardGarrisonEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder createAttributes() {
        return ArcherGarrisonEntity.createAttributes();
    }

    @Override
    protected BuildingType getSupportedTowerType() {
        return BuildingType.WIZARD_TOWER;
    }

    @Override
    protected ItemStack getGarrisonItem() {
        return new ItemStack(Items.AMETHYST_SHARD);
    }
}
