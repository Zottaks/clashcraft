package com.zottaks.clashcraft.army;

/**
 * Per-level stats for a trainable Clash of Clans troop.
 * New higher levels can be appended freely as the Laboratory grows in future updates.
 */
public record TroopLevelStats(
        int level,
        int requiredLabLevel,
        float maxHealth,
        float attackDamage,
        long trainElixirCost,
        long researchElixirCost,
        int researchSeconds
) {
}
