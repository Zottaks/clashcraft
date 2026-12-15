package com.zottaks.clashcraft.building;

public record BuildingLevelStats(
        int level,
        int requiredTownHallLevel,
        long goldCost,
        long elixirCost,
        int buildSeconds,
        int height,
        int goldCapacityBonus,
        int elixirCapacityBonus,
        int productionPerMinute,
        int internalStorage
) {
}
