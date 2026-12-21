package com.zottaks.clashcraft.army;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.function.Supplier;

/**
 * Trainable Clash of Clans Barracks troops (unlocked sequentially by Barracks level,
 * upgraded sequentially inside the Laboratory).
 */
public enum TroopType {
    BARBARIAN(
            "barbarian",
            1, 1, 3,
            0.29, 2.2, 18, false, 1.0F,
            0xFFF5B841,
            () -> Items.IRON_SWORD,
            List.of(
                    new TroopLevelStats(1, 0, 40.0F, 6.0F, 25L, 0L, 0),
                    new TroopLevelStats(2, 1, 52.0F, 7.5F, 35L, 400L, 12),
                    new TroopLevelStats(3, 2, 66.0F, 10.0F, 45L, 900L, 20),
                    new TroopLevelStats(4, 3, 82.0F, 13.0F, 60L, 1800L, 30)
            )
    ),
    ARCHER(
            "archer",
            2, 1, 4,
            0.28, 10.5, 22, true, 0.90F,
            0xFFF43F9E,
            () -> Items.BOW,
            List.of(
                    new TroopLevelStats(1, 0, 24.0F, 4.5F, 40L, 0L, 0),
                    new TroopLevelStats(2, 1, 30.0F, 6.5F, 55L, 500L, 14),
                    new TroopLevelStats(3, 2, 38.0F, 8.0F, 70L, 1100L, 22),
                    new TroopLevelStats(4, 3, 47.0F, 10.5F, 90L, 2000L, 32)
            )
    ),
    GOBLIN(
            "goblin",
            2, 1, 2,
            0.38, 2.0, 13, false, 0.72F,
            0xFF45B63A,
            () -> Items.GOLD_NUGGET,
            List.of(
                    new TroopLevelStats(1, 0, 27.0F, 5.0F, 20L, 0L, 0),
                    new TroopLevelStats(2, 1, 35.0F, 6.5F, 30L, 450L, 12),
                    new TroopLevelStats(3, 2, 45.0F, 8.5F, 40L, 1000L, 20),
                    new TroopLevelStats(4, 3, 57.0F, 11.0F, 50L, 1900L, 28)
            )
    ),
    GIANT(
            "giant",
            3, 5, 8,
            0.23, 2.6, 28, false, 1.45F,
            0xFFD97736,
            () -> Items.SHIELD,
            List.of(
                    new TroopLevelStats(1, 0, 145.0F, 9.5F, 180L, 0L, 0),
                    new TroopLevelStats(2, 1, 185.0F, 12.5F, 230L, 750L, 16),
                    new TroopLevelStats(3, 2, 235.0F, 16.0F, 290L, 1500L, 26),
                    new TroopLevelStats(4, 3, 295.0F, 20.0F, 360L, 2600L, 38)
            )
    ),
    WALL_BREAKER(
            "wall_breaker",
            3, 2, 5,
            0.37, 2.1, 16, false, 0.66F,
            0xFFE2E8F0,
            () -> Items.TNT,
            List.of(
                    new TroopLevelStats(1, 0, 21.0F, 16.0F, 85L, 0L, 0),
                    new TroopLevelStats(2, 1, 27.0F, 22.0F, 115L, 500L, 14),
                    new TroopLevelStats(3, 2, 35.0F, 29.0F, 150L, 1050L, 22),
                    new TroopLevelStats(4, 3, 44.0F, 38.0F, 195L, 1900L, 32)
            )
    ),
    WIZARD(
            "wizard",
            4, 4, 7,
            0.27, 7.2, 28, true, 0.96F,
            0xFF38BDF8,
            () -> Items.FIRE_CHARGE,
            List.of(
                    new TroopLevelStats(1, 0, 34.0F, 11.0F, 130L, 0L, 0),
                    new TroopLevelStats(2, 1, 43.0F, 15.0F, 170L, 650L, 16),
                    new TroopLevelStats(3, 2, 54.0F, 20.0F, 220L, 1300L, 26),
                    new TroopLevelStats(4, 3, 68.0F, 26.0F, 280L, 2300L, 36)
            )
    ),
    BALLOON(
            "balloon", 4, 5, 55, 0.26, 2.0, 30, false, 1.25F, 0xFFE33B3B,
            () -> Items.FIREWORK_ROCKET,
            List.of(
                    new TroopLevelStats(1, 2, 125.0F, 28.0F, 150L, 0L, 0),
                    new TroopLevelStats(2, 3, 160.0F, 36.0F, 200L, 800L, 16),
                    new TroopLevelStats(3, 4, 205.0F, 46.0F, 260L, 1500L, 28),
                    new TroopLevelStats(4, 5, 260.0F, 58.0F, 340L, 2500L, 40)
            )
    ),
    BARBARIAN_KING(
            "barbarian_king", 5, 20, 45, 0.25, 2.4, 26, false, 1.22F, 0xFFD6A23A,
            () -> Items.GOLDEN_SWORD,
            List.of(
                    new TroopLevelStats(1, 0, 520.0F, 42.0F, 0L, 0L, 0),
                    new TroopLevelStats(2, 0, 620.0F, 48.0F, 0L, 350L, 120),
                    new TroopLevelStats(3, 0, 740.0F, 54.0F, 0L, 500L, 240),
                    new TroopLevelStats(4, 0, 860.0F, 61.0F, 0L, 700L, 480),
                    new TroopLevelStats(5, 0, 980.0F, 68.0F, 0L, 1000L, 720),
                    new TroopLevelStats(6, 0, 1120.0F, 76.0F, 0L, 1400L, 1200)
            )
    ),
    ARCHER_QUEEN(
            "archer_queen", 6, 18, 45, 0.27, 10.0, 24, true, 1.18F, 0xFFD35B9A,
            () -> Items.CROSSBOW,
            List.of(
                    new TroopLevelStats(1, 0, 390.0F, 38.0F, 0L, 0L, 0),
                    new TroopLevelStats(2, 0, 460.0F, 44.0F, 0L, 600L, 180),
                    new TroopLevelStats(3, 0, 540.0F, 50.0F, 0L, 900L, 360),
                    new TroopLevelStats(4, 0, 630.0F, 57.0F, 0L, 1200L, 600),
                    new TroopLevelStats(5, 0, 730.0F, 64.0F, 0L, 1600L, 900),
                    new TroopLevelStats(6, 0, 840.0F, 72.0F, 0L, 2200L, 1200)
            )
    );

    private final String id;
    private final int requiredBarracksLevel;
    private final int housingSpace;
    private final int baseTrainSeconds;
    private final double moveSpeed;
    private final double attackRange;
    private final int attackCooldownTicks;
    private final boolean ranged;
    private final float visualScale;
    private final int accentColor;
    private final Supplier<Item> iconSupplier;
    private final List<TroopLevelStats> levels;

    TroopType(
            String id,
            int requiredBarracksLevel,
            int housingSpace,
            int baseTrainSeconds,
            double moveSpeed,
            double attackRange,
            int attackCooldownTicks,
            boolean ranged,
            float visualScale,
            int accentColor,
            Supplier<Item> iconSupplier,
            List<TroopLevelStats> levels
    ) {
        this.id = id;
        this.requiredBarracksLevel = requiredBarracksLevel;
        this.housingSpace = housingSpace;
        this.baseTrainSeconds = baseTrainSeconds;
        this.moveSpeed = moveSpeed;
        this.attackRange = attackRange;
        this.attackCooldownTicks = attackCooldownTicks;
        this.ranged = ranged;
        this.visualScale = visualScale;
        this.accentColor = accentColor;
        this.iconSupplier = iconSupplier;
        this.levels = levels;
    }

    public String getId() {
        return id;
    }

    public int getRequiredBarracksLevel() {
        return requiredBarracksLevel;
    }

    public int getHousingSpace() {
        return isHero() ? 0 : housingSpace;
    }

    public boolean isHero() {
        return this == BARBARIAN_KING || this == ARCHER_QUEEN;
    }

    public boolean isAirUnit() {
        return this == BALLOON;
    }

    /** Heroes are granted by their altar and are never trained for resources. */
    public long getDarkElixirTrainCost() {
        return 0L;
    }

    public int getBaseTrainSeconds() {
        return baseTrainSeconds;
    }

    public double getMoveSpeed() {
        return moveSpeed;
    }

    public double getAttackRange() {
        return attackRange;
    }

    public int getAttackCooldownTicks() {
        return attackCooldownTicks;
    }

    public boolean isRanged() {
        return ranged;
    }

    public float getVisualScale() {
        return visualScale;
    }

    public int getAccentColor() {
        return accentColor;
    }

    public ItemStack getIcon() {
        return new ItemStack(iconSupplier.get());
    }

    public Component getDisplayName() {
        return Component.translatable("troop.clashcraft." + id);
    }

    public Component getDescription() {
        return Component.translatable("troop.clashcraft." + id + ".desc");
    }

    public int getMaxLevel() {
        return levels.size();
    }

    public TroopLevelStats getStats(int level) {
        int clamped = Math.max(1, Math.min(level, levels.size()));
        return levels.get(clamped - 1);
    }

    public TroopLevelStats getNextStats(int currentLevel) {
        if (currentLevel >= levels.size()) {
            return null;
        }
        return levels.get(Math.max(1, currentLevel));
    }

    public static TroopType byId(String id) {
        for (TroopType t : values()) {
            if (t.id.equals(id)) {
                return t;
            }
        }
        return null;
    }

    public static TroopType byOrdinal(int ordinal) {
        TroopType[] all = values();
        return (ordinal >= 0 && ordinal < all.length) ? all[ordinal] : null;
    }

    public static int countUnlockedAt(int barracksLevel) {
        int count = 0;
        for (TroopType t : values()) {
            if (!t.isHero() && barracksLevel >= t.requiredBarracksLevel) {
                count++;
            }
        }
        return count;
    }
}
