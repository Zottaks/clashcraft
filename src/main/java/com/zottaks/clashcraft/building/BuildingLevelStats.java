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
        int internalStorage,
        double attackRange,
        float attackDamage,
        int attackCooldownTicks,
        double splashRadius,
        boolean targetsAir
) {
    public BuildingLevelStats(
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
        this(level, requiredTownHallLevel, goldCost, elixirCost, buildSeconds, height,
                goldCapacityBonus, elixirCapacityBonus, productionPerMinute, internalStorage,
                0.0, 0.0F, 0, 0.0, false);
    }

    public static BuildingLevelStats defense(
            int level,
            int requiredTownHallLevel,
            long goldCost,
            long elixirCost,
            int buildSeconds,
            int height,
            double attackRange,
            float attackDamage,
            int attackCooldownTicks,
            double splashRadius,
            boolean targetsAir
    ) {
        return new BuildingLevelStats(level, requiredTownHallLevel, goldCost, elixirCost, buildSeconds, height,
                0, 0, 0, 0,
                attackRange, attackDamage, attackCooldownTicks, splashRadius, targetsAir);
    }
}
