package com.zottaks.clashcraft.battle;

import com.zottaks.clashcraft.ClashCraftMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.DimensionType;

public final class BattleDimensions {
    public static final ResourceKey<Level> BATTLEFIELD =
            ResourceKey.create(Registries.DIMENSION, ClashCraftMod.id("battlefield"));
    public static final ResourceKey<DimensionType> BATTLEFIELD_TYPE =
            ResourceKey.create(Registries.DIMENSION_TYPE, ClashCraftMod.id("battlefield"));

    private BattleDimensions() {
    }
}
