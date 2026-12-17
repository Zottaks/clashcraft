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
            7, 7, 8,
            0xFFD94A38,
            () -> Items.RED_TERRACOTTA,
            new int[]{1, 1, 1, 1},
            null,
            null,
            List.of(
                    new BuildingLevelStats(1, 0, 0, 0, 5, 6, 1000, 1000, 0, 0),
                    new BuildingLevelStats(2, 1, 400, 0, 12, 7, 2000, 2000, 0, 0),
                    new BuildingLevelStats(3, 2, 1200, 400, 25, 8, 3500, 3500, 0, 0)
            )
    ),
    GOLD_MINE(
            "gold_mine",
            ShopCategory.RESOURCES,
            5, 5, 6,
            0xFFF2C12E,
            () -> Items.RAW_GOLD,
            new int[]{0, 1, 2, 3},
            null,
            null,
            List.of(
                    new BuildingLevelStats(1, 1, 0, 100, 5, 4, 0, 0, 90, 250),
                    new BuildingLevelStats(2, 2, 0, 250, 10, 5, 0, 0, 180, 500),
                    new BuildingLevelStats(3, 3, 0, 600, 18, 6, 0, 0, 330, 1000)
            )
    ),
    ELIXIR_COLLECTOR(
            "elixir_collector",
            ShopCategory.RESOURCES,
            5, 5, 6,
            0xFFD946EF,
            () -> Items.AMETHYST_SHARD,
            new int[]{0, 1, 2, 3},
            null,
            null,
            List.of(
                    new BuildingLevelStats(1, 1, 100, 0, 5, 5, 0, 0, 90, 250),
                    new BuildingLevelStats(2, 2, 250, 0, 10, 5, 0, 0, 180, 500),
                    new BuildingLevelStats(3, 3, 600, 0, 18, 6, 0, 0, 330, 1000)
            )
    ),
    GOLD_STORAGE(
            "gold_storage",
            ShopCategory.RESOURCES,
            5, 5, 5,
            0xFFEAB308,
            () -> Items.GOLD_BLOCK,
            new int[]{0, 1, 1, 2},
            null,
            null,
            List.of(
                    new BuildingLevelStats(1, 1, 0, 150, 6, 3, 1500, 0, 0, 0),
                    new BuildingLevelStats(2, 2, 0, 400, 12, 4, 3000, 0, 0, 0),
                    new BuildingLevelStats(3, 3, 0, 900, 20, 5, 6000, 0, 0, 0)
            )
    ),
    ELIXIR_STORAGE(
            "elixir_storage",
            ShopCategory.RESOURCES,
            5, 5, 5,
            0xFFC026D3,
            () -> Items.MAGENTA_STAINED_GLASS,
            new int[]{0, 1, 1, 2},
            null,
            null,
            List.of(
                    new BuildingLevelStats(1, 1, 150, 0, 6, 4, 0, 1500, 0, 0),
                    new BuildingLevelStats(2, 2, 400, 0, 12, 5, 0, 3000, 0, 0),
                    new BuildingLevelStats(3, 3, 900, 0, 20, 5, 0, 6000, 0, 0)
            )
    ),
    BUILDER_HUT(
            "builder_hut",
            ShopCategory.RESOURCES,
            3, 3, 5,
            0xFF38BDF8,
            () -> Items.MACE,
            new int[]{0, 2, 3, 4},
            new long[]{0L, 0L, 0L, 0L},
            new long[]{100L, 180L, 280L, 400L},
            List.of(
                    new BuildingLevelStats(1, 1, 0, 0, 0, 5, 0, 0, 0, 0)
            )
    ),
    BARRACKS(
            "barracks",
            ShopCategory.ARMY,
            5, 5, 7,
            0xFFEA580C,
            () -> Items.IRON_SWORD,
            new int[]{0, 1, 2, 2},
            null,
            null,
            List.of(
                    BuildingLevelStats.army(1, 1, 0, 150, 6, 5, 0),
                    BuildingLevelStats.army(2, 1, 0, 350, 10, 5, 0),
                    BuildingLevelStats.army(3, 2, 0, 700, 15, 6, 0),
                    BuildingLevelStats.army(4, 3, 0, 1400, 22, 7, 0)
            )
    ),
    ARMY_CAMP(
            "army_camp",
            ShopCategory.ARMY,
            5, 5, 4,
            0xFFF97316,
            () -> Items.CAMPFIRE,
            new int[]{0, 1, 2, 3},
            null,
            null,
            List.of(
                    BuildingLevelStats.army(1, 1, 0, 150, 6, 2, 20),
                    BuildingLevelStats.army(2, 2, 0, 450, 12, 3, 30),
                    BuildingLevelStats.army(3, 3, 0, 1000, 18, 4, 40)
            )
    ),
    LABORATORY(
            "laboratory",
            ShopCategory.ARMY,
            5, 5, 7,
            0xFF38BDF8,
            () -> Items.BREWING_STAND,
            new int[]{0, 0, 1, 1},
            null,
            null,
            List.of(
                    BuildingLevelStats.army(1, 2, 0, 500, 10, 5, 0),
                    BuildingLevelStats.army(2, 2, 0, 1100, 16, 6, 0),
                    BuildingLevelStats.army(3, 3, 0, 2200, 24, 7, 0)
            )
    ),
    WALL(
            "wall",
            ShopCategory.DEFENSE,
            1, 1, 3,
            0xFF9CA3AF,
            () -> Items.STONE_BRICK_WALL,
            new int[]{0, 25, 50, 75},
            null,
            null,
            List.of(
                    new BuildingLevelStats(1, 1, 15, 0, 0, 3, 0, 0, 0, 0),
                    new BuildingLevelStats(2, 2, 40, 0, 0, 3, 0, 0, 0, 0),
                    new BuildingLevelStats(3, 3, 100, 0, 0, 3, 0, 0, 0, 0)
            )
    ),
    CANNON(
            "cannon",
            ShopCategory.DEFENSE,
            3, 3, 3,
            0xFF6B7280,
            () -> Items.FIRE_CHARGE,
            new int[]{0, 2, 3, 4},
            null,
            null,
            List.of(
                    BuildingLevelStats.defense(1, 1, 150, 0, 6, 3, 14.0, 6.0F, 24, 0.0, false),
                    BuildingLevelStats.defense(2, 2, 350, 0, 12, 3, 15.0, 9.0F, 22, 0.0, false),
                    BuildingLevelStats.defense(3, 3, 750, 0, 20, 3, 16.0, 13.0F, 20, 0.0, false)
            )
    ),
    ARCHER_TOWER(
            "archer_tower",
            ShopCategory.DEFENSE,
            3, 3, 6,
            0xFF22C55E,
            () -> Items.BOW,
            new int[]{0, 1, 2, 3},
            null,
            null,
            List.of(
                    BuildingLevelStats.defense(1, 1, 200, 0, 7, 5, 19.0, 4.0F, 16, 0.0, true),
                    BuildingLevelStats.defense(2, 2, 450, 0, 14, 5, 21.0, 6.0F, 14, 0.0, true),
                    BuildingLevelStats.defense(3, 3, 950, 0, 22, 6, 23.0, 9.0F, 12, 0.0, true)
            )
    ),
    WIZARD_TOWER(
            "wizard_tower",
            ShopCategory.DEFENSE,
            3, 3, 6,
            0xFFA855F7,
            () -> Items.AMETHYST_CLUSTER,
            new int[]{0, 1, 1, 2},
            null,
            null,
            List.of(
                    BuildingLevelStats.defense(1, 1, 350, 100, 9, 5, 13.0, 5.0F, 32, 3.5, true),
                    BuildingLevelStats.defense(2, 2, 700, 250, 16, 6, 14.0, 8.0F, 30, 3.5, true),
                    BuildingLevelStats.defense(3, 3, 1300, 500, 25, 6, 15.0, 12.0F, 28, 3.5, true)
            )
    ),
    MORTAR(
            "mortar",
            ShopCategory.DEFENSE,
            3, 3, 4,
            0xFFD97706,
            () -> Items.CAULDRON,
            new int[]{0, 1, 1, 2},
            null,
            null,
            List.of(
                    BuildingLevelStats.defenseWithBlindSpot(1, 1, 300, 0, 8, 3, 6.5, 22.0, 11.0F, 76, 3.2, false),
                    BuildingLevelStats.defenseWithBlindSpot(2, 2, 650, 0, 15, 3, 6.5, 23.5, 16.0F, 72, 3.4, false),
                    BuildingLevelStats.defenseWithBlindSpot(3, 3, 1350, 0, 24, 4, 6.5, 25.0, 22.0F, 68, 3.6, false)
            )
    );

    public static final int MAX_LEVEL = 4;

    private final String id;
    private final ShopCategory category;
    private final int sizeX;
    private final int sizeZ;
    private final int maxHeight;
    private final int accentColor;
    private final Supplier<Item> iconSupplier;
    private final int[] maxCountByThLevel;
    private final long[] tieredGoldBuildCosts;
    private final long[] tieredEmeraldBuildCosts;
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
            long[] tieredEmeraldBuildCosts,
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
        this.tieredEmeraldBuildCosts = tieredEmeraldBuildCosts;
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

    public boolean isResourceBuilding() {
        return isCollector() || this == GOLD_STORAGE || this == ELIXIR_STORAGE;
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

    public boolean isDefense() {
        return this == CANNON || this == ARCHER_TOWER || this == WIZARD_TOWER || this == MORTAR;
    }

    public boolean isBarracks() {
        return this == BARRACKS;
    }

    public boolean isArmyCamp() {
        return this == ARMY_CAMP;
    }

    public boolean isLaboratory() {
        return this == LABORATORY;
    }

    public boolean isArmyBuilding() {
        return isBarracks() || isArmyCamp() || isLaboratory();
    }

    public int getUnlockTownHallLevel() {
        for (int th = 1; th < maxCountByThLevel.length; th++) {
            if (maxCountByThLevel[th] > 0) {
                return th;
            }
        }
        return 1;
    }

    public boolean isUpgradeable() {
        return levels.size() > 1;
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

    public long getBuildEmeraldCost(int ownedCount) {
        if (tieredEmeraldBuildCosts != null && tieredEmeraldBuildCosts.length > 0) {
            int idx = Math.max(0, Math.min(ownedCount, tieredEmeraldBuildCosts.length - 1));
            return tieredEmeraldBuildCosts[idx];
        }
        return 0L;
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

    public long getCumulativeEmeraldCost(int level, int tierIndex) {
        if (level <= 0) {
            return 0L;
        }
        return getBuildEmeraldCost(tierIndex);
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
