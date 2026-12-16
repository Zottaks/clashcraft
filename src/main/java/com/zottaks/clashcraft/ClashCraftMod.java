package com.zottaks.clashcraft;

import com.mojang.logging.LogUtils;
import com.zottaks.clashcraft.command.ClashCraftCommands;
import com.zottaks.clashcraft.config.ClashCraftConfig;
import com.zottaks.clashcraft.network.ClashCraftNetwork;
import com.zottaks.clashcraft.registry.ModEntities;
import com.zottaks.clashcraft.registry.ModItems;
import com.zottaks.clashcraft.registry.ModSounds;
import com.zottaks.clashcraft.village.VillageEvents;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(ClashCraftMod.MODID)
public class ClashCraftMod {
    public static final String MODID = "clashcraft";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ClashCraftMod(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.COMMON, ClashCraftConfig.COMMON_SPEC);
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClashCraftConfig.CLIENT_SPEC);

        ModEntities.ENTITIES.register(modEventBus);
        ModItems.ITEMS.register(modEventBus);
        ModItems.CREATIVE_TABS.register(modEventBus);
        ModSounds.SOUNDS.register(modEventBus);

        modEventBus.addListener(ModEntities::registerAttributes);
        modEventBus.addListener(ModItems::addCreative);
        modEventBus.addListener(ClashCraftNetwork::register);

        NeoForge.EVENT_BUS.register(VillageEvents.class);
        NeoForge.EVENT_BUS.addListener(ClashCraftCommands::onRegisterCommands);

        LOGGER.info("ClashCraft initialized");
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }
}
