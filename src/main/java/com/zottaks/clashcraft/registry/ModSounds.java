package com.zottaks.clashcraft.registry;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.army.TroopType;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, ClashCraftMod.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> VILLAGE_MUSIC = register("music.village");
    public static final DeferredHolder<SoundEvent, SoundEvent> BATTLE_MUSIC = register("music.battle");

    public static final DeferredHolder<SoundEvent, SoundEvent> BARBARIAN_VOICE = register("troop.barbarian.voice");
    public static final DeferredHolder<SoundEvent, SoundEvent> BARBARIAN_ATTACK = register("troop.barbarian.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARCHER_VOICE = register("troop.archer.voice");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARCHER_ATTACK = register("troop.archer.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOBLIN_VOICE = register("troop.goblin.voice");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOBLIN_ATTACK = register("troop.goblin.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_VOICE = register("troop.giant.voice");
    public static final DeferredHolder<SoundEvent, SoundEvent> GIANT_ATTACK = register("troop.giant.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> WALL_BREAKER_VOICE = register("troop.wall_breaker.voice");
    public static final DeferredHolder<SoundEvent, SoundEvent> WALL_BREAKER_ATTACK = register("troop.wall_breaker.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> WIZARD_VOICE = register("troop.wizard.voice");
    public static final DeferredHolder<SoundEvent, SoundEvent> WIZARD_ATTACK = register("troop.wizard.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> KING_VOICE = register("troop.barbarian_king.voice");
    public static final DeferredHolder<SoundEvent, SoundEvent> KING_ATTACK = register("troop.barbarian_king.attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUEEN_VOICE = register("troop.archer_queen.voice");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUEEN_ATTACK = register("troop.archer_queen.attack");

    private ModSounds() {
    }

    private static DeferredHolder<SoundEvent, SoundEvent> register(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ClashCraftMod.id(name)));
    }

    public static SoundEvent voice(TroopType troop) {
        return switch (troop) {
            case BARBARIAN -> BARBARIAN_VOICE.get();
            case ARCHER -> ARCHER_VOICE.get();
            case GOBLIN -> GOBLIN_VOICE.get();
            case GIANT -> GIANT_VOICE.get();
            case WALL_BREAKER -> WALL_BREAKER_VOICE.get();
            case WIZARD -> WIZARD_VOICE.get();
            case BARBARIAN_KING -> KING_VOICE.get();
            case ARCHER_QUEEN -> QUEEN_VOICE.get();
        };
    }

    public static SoundEvent attack(TroopType troop) {
        return switch (troop) {
            case BARBARIAN -> BARBARIAN_ATTACK.get();
            case ARCHER -> ARCHER_ATTACK.get();
            case GOBLIN -> GOBLIN_ATTACK.get();
            case GIANT -> GIANT_ATTACK.get();
            case WALL_BREAKER -> WALL_BREAKER_ATTACK.get();
            case WIZARD -> WIZARD_ATTACK.get();
            case BARBARIAN_KING -> KING_ATTACK.get();
            case ARCHER_QUEEN -> QUEEN_ATTACK.get();
        };
    }
}
