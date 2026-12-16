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
                    new TroopLevelStats(1, 0, 30.0F, 5.0F, 25L, 0L, 0),
                    new TroopLevelStats(2, 1, 38.0F, 6.5F, 35L, 400L, 12),
                    new TroopLevelStats(3, 2, 48.0F, 8.5F, 45L, 900L, 20),
                    new TroopLevelStats(4, 3, 60.0F, 11.0F, 60L, 1800L, 30)
            )
    ),
    ARCHER(
            "archer",
            2, 1, 4,
            0.28, 10.5, 22, true, 0.90F,
            0xFFF43F9E,
            () -> Items.BOW,
            List.of(
                    new TroopLevelStats(1, 0, 18.0F, 4.0F, 40L, 0L, 0),
                    new TroopLevelStats(2, 1, 23.0F, 5.5F, 55L, 500L, 14),
                    new TroopLevelStats(3, 2, 29.0F, 7.0F, 70L, 1100L, 22),
                    new TroopLevelStats(4, 3, 36.0F, 9.0F, 90L, 2000L, 32)
            )
    ),
    GOBLIN(
            "goblin",
            3, 1, 2,
            0.38, 2.0, 13, false, 0.72F,
            0xFF45B63A,
            () -> Items.GOLD_NUGGET,
            List.of(
                    new TroopLevelStats(1, 0, 20.0F, 4.0F, 20L, 0L, 0),
                    new TroopLevelStats(2, 1, 26.0F, 5.5F, 30L, 450L, 12),
                    new TroopLevelStats(3, 2, 33.0F, 7.0F, 40L, 1000L, 20),
                    new TroopLevelStats(4, 3, 42.0F, 9.0F, 50L, 1900L, 28)
            )
    ),
    GIANT(
            "giant",
            4, 5, 8,
            0.23, 2.6, 28, false, 1.45F,
            0xFFD97736,
            () -> Items.SHIELD,
            List.of(
                    new TroopLevelStats(1, 0, 95.0F, 8.0F, 180L, 0L, 0),
                    new TroopLevelStats(2, 1, 125.0F, 10.5F, 230L, 750L, 16),
                    new TroopLevelStats(3, 2, 160.0F, 13.5F, 290L, 1500L, 26),
                    new TroopLevelStats(4, 3, 205.0F, 17.0F, 360L, 2600L, 38)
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
        return housingSpace;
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
}
