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
        double minAttackRange,
        double attackRange,
        float attackDamage,
        int attackCooldownTicks,
        double splashRadius,
        boolean targetsAir,
        int housingCapacity,
        long darkElixirCapacityBonus,
        long darkElixirCost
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
            int internalStorage,
            double minAttackRange,
            double attackRange,
            float attackDamage,
            int attackCooldownTicks,
            double splashRadius,
            boolean targetsAir,
            int housingCapacity,
            long darkElixirCapacityBonus
    ) {
        this(level, requiredTownHallLevel, goldCost, elixirCost, buildSeconds, height,
                goldCapacityBonus, elixirCapacityBonus, productionPerMinute, internalStorage,
                minAttackRange, attackRange, attackDamage, attackCooldownTicks, splashRadius,
                targetsAir, housingCapacity, darkElixirCapacityBonus, 0L);
    }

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
            int internalStorage,
            double minAttackRange,
            double attackRange,
            float attackDamage,
            int attackCooldownTicks,
            double splashRadius,
            boolean targetsAir,
            int housingCapacity
    ) {
        this(level, requiredTownHallLevel, goldCost, elixirCost, buildSeconds, height,
                goldCapacityBonus, elixirCapacityBonus, productionPerMinute, internalStorage,
                minAttackRange, attackRange, attackDamage, attackCooldownTicks, splashRadius,
                targetsAir, housingCapacity, 0L, 0L);
    }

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
                0.0, 0.0, 0.0F, 0, 0.0, false, 0, 0L, 0L);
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
                0, 0, 0, 0, 0.0, attackRange, attackDamage, attackCooldownTicks, splashRadius, targetsAir, 0);
    }

    public static BuildingLevelStats defenseWithBlindSpot(
            int level,
            int requiredTownHallLevel,
            long goldCost,
            long elixirCost,
            int buildSeconds,
            int height,
            double minAttackRange,
            double attackRange,
            float attackDamage,
            int attackCooldownTicks,
            double splashRadius,
            boolean targetsAir
    ) {
        return new BuildingLevelStats(level, requiredTownHallLevel, goldCost, elixirCost, buildSeconds, height,
                0, 0, 0, 0, minAttackRange, attackRange, attackDamage, attackCooldownTicks, splashRadius, targetsAir, 0);
    }

    public static BuildingLevelStats army(
            int level,
            int requiredTownHallLevel,
            long goldCost,
            long elixirCost,
            int buildSeconds,
            int height,
            int housingCapacity
    ) {
        return new BuildingLevelStats(level, requiredTownHallLevel, goldCost, elixirCost, buildSeconds, height,
                0, 0, 0, 0, 0.0, 0.0, 0.0F, 0, 0.0, false, housingCapacity);
    }
}
