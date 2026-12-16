package com.zottaks.clashcraft.battle;

public enum BattlePhase {
    NONE,
    SCOUTING,
    FIGHTING,
    ENDED;

    public static BattlePhase byOrdinal(int ord) {
        BattlePhase[] vals = values();
        return (ord >= 0 && ord < vals.length) ? vals[ord] : NONE;
    }
}
