package com.zottaks.clashcraft.village;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.function.Supplier;

/**
 * Clash of Clans-style village achievements granting Emeralds when claimed.
 */
public enum VillageAchievement {
    FIRST_TH("first_th", 1, 50, () -> Items.RED_TERRACOTTA),
    TH_2("th_2", 2, 80, () -> Items.RED_TERRACOTTA),
    TH_3("th_3", 3, 150, () -> Items.NETHER_STAR),
    HUT_1("hut_1", 1, 40, () -> Items.MACE),
    HUT_2("hut_2", 2, 60, () -> Items.MACE),
    COLLECT_GOLD_500("collect_gold_500", 500, 30, () -> Items.GOLD_INGOT),
    COLLECT_GOLD_3000("collect_gold_3000", 3000, 75, () -> Items.GOLD_BLOCK),
    COLLECT_ELIXIR_500("collect_elixir_500", 500, 30, () -> Items.AMETHYST_SHARD),
    COLLECT_ELIXIR_3000("collect_elixir_3000", 3000, 75, () -> Items.AMETHYST_BLOCK),
    WALLS_10("walls_10", 10, 25, () -> Items.OAK_FENCE),
    WALLS_30("walls_30", 30, 60, () -> Items.STONE_BRICK_WALL),
    DEFENSE_1("defense_1", 1, 35, () -> Items.FIRE_CHARGE),
    DEFENSE_4("defense_4", 4, 80, () -> Items.BOW),
    KILLS_15("kills_15", 15, 50, () -> Items.IRON_SWORD),
    KILLS_50("kills_50", 50, 100, () -> Items.DIAMOND_SWORD),
    UPGRADES_5("upgrades_5", 5, 45, () -> Items.ANVIL),
    TRAIN_20("train_20", 20, 40, () -> Items.CAMPFIRE),
    TROOP_LV2("troop_lv2", 2, 50, () -> Items.BREWING_STAND),
    BATTLE_WIN_1("battle_win_1", 1, 45, () -> Items.GOLDEN_SWORD),
    BATTLE_STARS_10("battle_stars_10", 10, 80, () -> Items.NETHER_STAR);

    private final String id;
    private final long target;
    private final long emeraldReward;
    private final Supplier<Item> iconSupplier;

    VillageAchievement(String id, long target, long emeraldReward, Supplier<Item> iconSupplier) {
        this.id = id;
        this.target = target;
        this.emeraldReward = emeraldReward;
        this.iconSupplier = iconSupplier;
    }

    public String getId() {
        return id;
    }

    public long getTarget() {
        return target;
    }

    public long getEmeraldReward() {
        return emeraldReward;
    }

    public ItemStack getIcon() {
        return new ItemStack(iconSupplier.get());
    }

    public Component getTitle() {
        return Component.translatable("achievement.clashcraft." + id + ".title");
    }

    public Component getDescription() {
        return Component.translatable("achievement.clashcraft." + id + ".desc");
    }

    public long getProgress(
            int thLevel,
            int huts,
            int walls,
            int defenses,
            long totalGoldCollected,
            long totalElixirCollected,
            int totalUpgrades,
            int totalDefenseKills,
            int totalTroopsTrained,
            int maxTroopLevel,
            int totalBattlesWon,
            int totalBattleStars
    ) {
        return switch (this) {
            case FIRST_TH, TH_2, TH_3 -> thLevel;
            case HUT_1, HUT_2 -> huts;
            case COLLECT_GOLD_500, COLLECT_GOLD_3000 -> totalGoldCollected;
            case COLLECT_ELIXIR_500, COLLECT_ELIXIR_3000 -> totalElixirCollected;
            case WALLS_10, WALLS_30 -> walls;
            case DEFENSE_1, DEFENSE_4 -> defenses;
            case KILLS_15, KILLS_50 -> totalDefenseKills;
            case UPGRADES_5 -> totalUpgrades;
            case TRAIN_20 -> totalTroopsTrained;
            case TROOP_LV2 -> maxTroopLevel;
            case BATTLE_WIN_1 -> totalBattlesWon;
            case BATTLE_STARS_10 -> totalBattleStars;
        };
    }

    public boolean isCompleted(
            int thLevel,
            int huts,
            int walls,
            int defenses,
            long totalGoldCollected,
            long totalElixirCollected,
            int totalUpgrades,
            int totalDefenseKills,
            int totalTroopsTrained,
            int maxTroopLevel,
            int totalBattlesWon,
            int totalBattleStars
    ) {
        return getProgress(thLevel, huts, walls, defenses, totalGoldCollected, totalElixirCollected,
                totalUpgrades, totalDefenseKills, totalTroopsTrained, maxTroopLevel,
                totalBattlesWon, totalBattleStars) >= target;
    }

    public static VillageAchievement byId(String id) {
        for (VillageAchievement a : values()) {
            if (a.id.equals(id)) {
                return a;
            }
        }
        return null;
    }
}
