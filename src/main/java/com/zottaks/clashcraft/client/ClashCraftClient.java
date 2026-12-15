package com.zottaks.clashcraft.client;

import com.zottaks.clashcraft.ClashCraftMod;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = ClashCraftMod.MODID, dist = Dist.CLIENT)
public class ClashCraftClient {

    public ClashCraftClient(IEventBus modEventBus) {
        modEventBus.addListener(this::onRegisterKeyMappings);
        NeoForge.EVENT_BUS.register(RtsClientEvents.class);
        NeoForge.EVENT_BUS.addListener(RtsWorldRenderer::onRenderLevelStage);
    }

    private void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ClashCraftKeyMappings.TOGGLE_RTS);
    }
}
