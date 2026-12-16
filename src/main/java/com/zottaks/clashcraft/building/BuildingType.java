package com.zottaks.clashcraft.building;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.function.Supplier;

public enum BuildingType {
    TOWN_HALL(
            "town_hall",
            ShopCategory.RESOURCES,
            7, 7, 10,
            0xFFD94A38,
            () -> Items.RED_TERRACOTTA,
            new int[]{1, 1, 1, 1},
            null,
            List.of(
                    new BuildingLevelStats(1, 0, 0, 0, 5, 7, 1000, 1000, 0, 0),
                    new BuildingLevelStats(2, 1, 400, 0, 12, 8, 2000, 2000, 0, 0),
                    new BuildingLevelStats(3, 2, 1200, 400, 25, 10, 3500, 3500, 0, 0)
            )
    ),
    GOLD_MINE(
            "gold_mine",
            ShopCategory.RESOURCES,
            5, 5, 7,
            0xFFF2C12E,
            () -> Items.RAW_GOLD,
            new int[]{0, 1, 2, 3},
            null,
            List.of(
                    new BuildingLevelStats(1, 1, 0, 100, 5, 5, 0, 0, 180, 250),
                    new BuildingLevelStats(2, 2, 0, 250, 10, 6, 0, 0, 360, 500),
                    new BuildingLevelStats(3, 3, 0, 600, 18, 7, 0, 0, 660, 1000)
            )
    ),
    ELIXIR_COLLECTOR(
            "elixir_collector",
            ShopCategory.RESOURCES,
            5, 5, 8,
            0xFFD946EF,
            () -> Items.AMETHYST_SHARD,
            new int[]{0, 1, 2, 3},
            null,
            List.of(
                    new BuildingLevelStats(1, 1, 100, 0, 5, 6, 0, 0, 180, 250),
                    new BuildingLevelStats(2, 2, 250, 0, 10, 7, 0, 0, 360, 500),
                    new BuildingLevelStats(3, 3, 600, 0, 18, 8, 0, 0, 660, 1000)
            )
    ),
    GOLD_STORAGE(
            "gold_storage",
            ShopCategory.RESOURCES,
            5, 5, 7,
            0xFFEAB308,
            () -> Items.GOLD_BLOCK,
            new int[]{0, 1, 1, 2},
            null,
            List.of(
                    new BuildingLevelStats(1, 1, 0, 150, 6, 5, 1500, 0, 0, 0),
                    new BuildingLevelStats(2, 2, 0, 400, 12, 6, 3000, 0, 0, 0),
                    new BuildingLevelStats(3, 3, 0, 900, 20, 7, 6000, 0, 0, 0)
            )
    ),
    ELIXIR_STORAGE(
            "elixir_storage",
            ShopCategory.RESOURCES,
            5, 5, 7,
            0xFFC026D3,
            () -> Items.MAGENTA_STAINED_GLASS,
            new int[]{0, 1, 1, 2},
            null,
            List.of(
                    new BuildingLevelStats(1, 1, 150, 0, 6, 5, 0, 1500, 0, 0),
                    new BuildingLevelStats(2, 2, 400, 0, 12, 6, 0, 3000, 0, 0),
                    new BuildingLevelStats(3, 3, 900, 0, 20, 7, 0, 6000, 0, 0)
            )
    ),
    BUILDER_HUT(
            "builder_hut",
            ShopCategory.RESOURCES,
            3, 3, 6,
            0xFF38BDF8,
            () -> Items.MACE,
            new int[]{0, 2, 3, 4},
            new long[]{200L, 500L, 1000L, 2000L},
            List.of(
                    new BuildingLevelStats(1, 1, 200, 0, 0, 5, 0, 0, 0, 0),
                    new BuildingLevelStats(2, 2, 300, 150, 8, 5, 0, 0, 0, 0),
                    new BuildingLevelStats(3, 3, 700, 400, 15, 6, 0, 0, 0, 0)
            )
    ),
    WALL(
            "wall",
            ShopCategory.DEFENSE,
            1, 1, 4,
            0xFF9CA3AF,
            () -> Items.STONE_BRICK_WALL,
            new int[]{0, 25, 50, 75},
            null,
            List.of(
                    new BuildingLevelStats(1, 1, 15, 0, 0, 3, 0, 0, 0, 0),
                    new BuildingLevelStats(2, 2, 40, 0, 0, 4, 0, 0, 0, 0),
                    new BuildingLevelStats(3, 3, 100, 0, 0, 4, 0, 0, 0, 0)
            )
    );

    public static final int MAX_LEVEL = 3;

    private final String id;
    private final ShopCategory category;
    private final int sizeX;
    private final int sizeZ;
    private final int maxHeight;
    private final int accentColor;
    private final Supplier<Item> iconSupplier;
    private final int[] maxCountByThLevel;
    private final long[] tieredGoldBuildCosts;
    private final List<BuildingLevelStats> levels;

    BuildingType(
            String id,
            ShopCategory category,
            int sizeX,
            int sizeZ,
            int maxHeight,
            int accentColor,
            Supplier<Item> iconSupplier,
            int[] maxCountByThLevel,
            long[] tieredGoldBuildCosts,
            List<BuildingLevelStats> levels
    ) {
        this.id = id;
        this.category = category;
        this.sizeX = sizeX;
        this.sizeZ = sizeZ;
        this.maxHeight = maxHeight;
        this.accentColor = accentColor;
        this.iconSupplier = iconSupplier;
        this.maxCountByThLevel = maxCountByThLevel;
        this.tieredGoldBuildCosts = tieredGoldBuildCosts;
        this.levels = levels;
    }

    public String getId() {
        return id;
    }

    public ShopCategory getCategory() {
        return category;
    }

    public boolean matchesCategory(ShopCategory filter) {
        return filter == ShopCategory.ALL || this.category == filter;
    }

    public int getSizeX() {
        return sizeX;
    }

    public int getSizeZ() {
        return sizeZ;
    }

    public int getMaxHeight() {
        return maxHeight;
    }

    public int getAccentColor() {
        return accentColor;
    }

    public ItemStack getIcon() {
        return new ItemStack(iconSupplier.get());
    }

    public Component getDisplayName() {
        return Component.translatable("building.clashcraft." + id);
    }

    public Component getDescription() {
        return Component.translatable("building.clashcraft." + id + ".desc");
    }

    public boolean isCollector() {
        return this == GOLD_MINE || this == ELIXIR_COLLECTOR;
    }

    public boolean producesGold() {
        return this == GOLD_MINE;
    }

    public boolean producesElixir() {
        return this == ELIXIR_COLLECTOR;
    }

    public boolean isBuilderHut() {
        return this == BUILDER_HUT;
    }

    public boolean isWall() {
        return this == WALL;
    }

    /**
     * Builder's Huts can be bought even when every builder is currently occupied.
     */
    public boolean requiresFreeBuilderToPlace() {
        return this != BUILDER_HUT;
    }

    public int getMaxLevel() {
        return levels.size();
    }

    public BuildingLevelStats getStats(int level) {
        int clamped = Math.max(1, Math.min(level, levels.size()));
        return levels.get(clamped - 1);
    }

    public int getMaxCount(int townHallLevel) {
        int idx = Math.max(0, Math.min(townHallLevel, maxCountByThLevel.length - 1));
        return maxCountByThLevel[idx];
    }

    public long getBuildGoldCost(int ownedCount) {
        if (tieredGoldBuildCosts != null && tieredGoldBuildCosts.length > 0) {
            int idx = Math.max(0, Math.min(ownedCount, tieredGoldBuildCosts.length - 1));
            return tieredGoldBuildCosts[idx];
        }
        return getStats(1).goldCost();
    }

    public long getBuildElixirCost(int ownedCount) {
        return getStats(1).elixirCost();
    }

    public long getCumulativeGoldCost(int level, int tierIndex) {
        if (level <= 0) {
            return 0L;
        }
        long sum = getBuildGoldCost(tierIndex);
        for (int i = 2; i <= Math.min(level, levels.size()); i++) {
            sum += getStats(i).goldCost();
        }
        return sum;
    }

    public long getCumulativeElixirCost(int level, int tierIndex) {
        if (level <= 0) {
            return 0L;
        }
        long sum = getBuildElixirCost(tierIndex);
        for (int i = 2; i <= Math.min(level, levels.size()); i++) {
            sum += getStats(i).elixirCost();
        }
        return sum;
    }

    public static BuildingType byId(String id) {
        for (BuildingType type : values()) {
            if (type.id.equals(id)) {
                return type;
            }
        }
        return null;
    }

    public static BuildingType byOrdinal(int ordinal) {
        BuildingType[] all = values();
        if (ordinal < 0 || ordinal >= all.length) {
            return null;
        }
        return all[ordinal];
    }
}
