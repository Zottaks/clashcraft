package com.zottaks.clashcraft.registry;

import com.zottaks.clashcraft.ClashCraftMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, ClashCraftMod.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> VILLAGE_MUSIC =
            SOUNDS.register("music.village", () -> SoundEvent.createVariableRangeEvent(ClashCraftMod.id("music.village")));

    public static final DeferredHolder<SoundEvent, SoundEvent> BATTLE_MUSIC =
            SOUNDS.register("music.battle", () -> SoundEvent.createVariableRangeEvent(ClashCraftMod.id("music.battle")));

    private ModSounds() {
    }
}
