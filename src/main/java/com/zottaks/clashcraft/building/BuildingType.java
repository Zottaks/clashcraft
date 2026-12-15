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
            7, 7, 10,
            0xFFD94A38,
            () -> Items.RED_TERRACOTTA,
            new int[]{1, 1, 1, 1},
            List.of(
                    new BuildingLevelStats(1, 0, 0, 0, 5, 7, 1000, 1000, 0, 0),
                    new BuildingLevelStats(2, 1, 400, 0, 12, 8, 2000, 2000, 0, 0),
                    new BuildingLevelStats(3, 2, 1200, 400, 25, 10, 3500, 3500, 0, 0)
            )
    ),
    GOLD_MINE(
            "gold_mine",
            5, 5, 7,
            0xFFF2C12E,
            () -> Items.RAW_GOLD,
            new int[]{0, 1, 2, 3},
            List.of(
                    new BuildingLevelStats(1, 1, 0, 100, 5, 5, 0, 0, 180, 250),
                    new BuildingLevelStats(2, 2, 0, 250, 10, 6, 0, 0, 360, 500),
                    new BuildingLevelStats(3, 3, 0, 600, 18, 7, 0, 0, 660, 1000)
            )
    ),
    ELIXIR_COLLECTOR(
            "elixir_collector",
            5, 5, 8,
            0xFFD946EF,
            () -> Items.AMETHYST_SHARD,
            new int[]{0, 1, 2, 3},
            List.of(
                    new BuildingLevelStats(1, 1, 100, 0, 5, 6, 0, 0, 180, 250),
                    new BuildingLevelStats(2, 2, 250, 0, 10, 7, 0, 0, 360, 500),
                    new BuildingLevelStats(3, 3, 600, 0, 18, 8, 0, 0, 660, 1000)
            )
    ),
    GOLD_STORAGE(
            "gold_storage",
            5, 5, 7,
            0xFFEAB308,
            () -> Items.GOLD_BLOCK,
            new int[]{0, 1, 1, 2},
            List.of(
                    new BuildingLevelStats(1, 1, 0, 150, 6, 5, 1500, 0, 0, 0),
                    new BuildingLevelStats(2, 2, 0, 400, 12, 6, 3000, 0, 0, 0),
                    new BuildingLevelStats(3, 3, 0, 900, 20, 7, 6000, 0, 0, 0)
            )
    ),
    ELIXIR_STORAGE(
            "elixir_storage",
            5, 5, 7,
            0xFFC026D3,
            () -> Items.MAGENTA_STAINED_GLASS,
            new int[]{0, 1, 1, 2},
            List.of(
                    new BuildingLevelStats(1, 1, 150, 0, 6, 5, 0, 1500, 0, 0),
                    new BuildingLevelStats(2, 2, 400, 0, 12, 6, 0, 3000, 0, 0),
                    new BuildingLevelStats(3, 3, 900, 0, 20, 7, 0, 6000, 0, 0)
            )
    );

    public static final int MAX_LEVEL = 3;

    private final String id;
    private final int sizeX;
    private final int sizeZ;
    private final int maxHeight;
    private final int accentColor;
    private final Supplier<Item> iconSupplier;
    private final int[] maxCountByThLevel;
    private final List<BuildingLevelStats> levels;

    BuildingType(
            String id,
            int sizeX,
            int sizeZ,
            int maxHeight,
            int accentColor,
            Supplier<Item> iconSupplier,
            int[] maxCountByThLevel,
            List<BuildingLevelStats> levels
    ) {
        this.id = id;
        this.sizeX = sizeX;
        this.sizeZ = sizeZ;
        this.maxHeight = maxHeight;
        this.accentColor = accentColor;
        this.iconSupplier = iconSupplier;
        this.maxCountByThLevel = maxCountByThLevel;
        this.levels = levels;
    }

    public String getId() {
        return id;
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

    public long getCumulativeGoldCost(int level) {
        long sum = 0;
        for (int i = 1; i <= Math.min(level, levels.size()); i++) {
            sum += getStats(i).goldCost();
        }
        return sum;
    }

    public long getCumulativeElixirCost(int level) {
        long sum = 0;
        for (int i = 1; i <= Math.min(level, levels.size()); i++) {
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
