package com.zottaks.clashcraft.registry;

import com.zottaks.clashcraft.ClashCraftMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ClashCraftMod.MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ClashCraftMod.MODID);

    public static final DeferredItem<DeferredSpawnEggItem> BARBARIAN_SPAWN_EGG = ITEMS.register(
            "barbarian_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.BARBARIAN, 0xF5B841, 0x9E4B1B, new Item.Properties())
    );

    public static final DeferredItem<DeferredSpawnEggItem> GOBLIN_SPAWN_EGG = ITEMS.register(
            "goblin_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.GOBLIN, 0x45B63A, 0xF5D042, new Item.Properties())
    );

    public static final DeferredItem<DeferredSpawnEggItem> GIANT_SPAWN_EGG = ITEMS.register(
            "giant_spawn_egg",
            () -> new DeferredSpawnEggItem(ModEntities.GIANT, 0xC87A4B, 0xD9531E, new Item.Properties())
    );

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> CLASHCRAFT_TAB = CREATIVE_TABS.register(
            "clashcraft_tab",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.clashcraft"))
                    .icon(() -> Items.EMERALD.getDefaultInstance())
                    .displayItems((params, output) -> {
                        output.accept(BARBARIAN_SPAWN_EGG.get());
                        output.accept(GOBLIN_SPAWN_EGG.get());
                        output.accept(GIANT_SPAWN_EGG.get());
                    })
                    .build()
    );

    private ModItems() {
    }

    public static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(BARBARIAN_SPAWN_EGG.get());
            event.accept(GOBLIN_SPAWN_EGG.get());
            event.accept(GIANT_SPAWN_EGG.get());
        }
    }
}
