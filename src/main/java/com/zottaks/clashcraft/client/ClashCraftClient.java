package com.zottaks.clashcraft.client;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.registry.ModEntities;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = ClashCraftMod.MODID, dist = Dist.CLIENT)
public class ClashCraftClient {

    public ClashCraftClient(IEventBus modEventBus) {
        modEventBus.addListener(this::onRegisterKeyMappings);
        modEventBus.addListener(this::onRegisterRenderers);
        modEventBus.addListener(this::onRegisterLayerDefinitions);
        NeoForge.EVENT_BUS.register(RtsClientEvents.class);
        NeoForge.EVENT_BUS.addListener(RtsWorldRenderer::onRenderLevelStage);
    }

    private void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ClashCraftKeyMappings.TOGGLE_RTS);
    }

    private void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(BalloonTroopModel.LAYER, BalloonTroopModel::createBodyLayer);
    }

    private void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.BARBARIAN.get(),
                ctx -> new ClashTroopRenderer<>(ctx, ClashCraftMod.id("textures/entity/barbarian.png"), 0.5F, 1.0F));
        event.registerEntityRenderer(ModEntities.GOBLIN.get(),
                ctx -> new ClashTroopRenderer<>(ctx, ClashCraftMod.id("textures/entity/goblin.png"), 0.36F, 0.72F));
        event.registerEntityRenderer(ModEntities.GIANT.get(),
                ctx -> new ClashTroopRenderer<>(ctx, ClashCraftMod.id("textures/entity/giant.png"), 0.78F, 1.45F));
        event.registerEntityRenderer(ModEntities.ARCHER.get(),
                ctx -> new ClashTroopRenderer<>(ctx, ClashCraftMod.id("textures/entity/archer.png"), 0.35F, 0.90F));
        event.registerEntityRenderer(ModEntities.WIZARD_GARRISON.get(),
                ctx -> new ClashTroopRenderer<>(ctx, ClashCraftMod.id("textures/entity/wizard.png"), 0.42F, 0.88F));
        event.registerEntityRenderer(ModEntities.VILLAGER.get(),
                ctx -> new ClashTroopRenderer<>(ctx, ClashCraftMod.id("textures/entity/villager.png"), 0.40F, 0.88F));
        event.registerEntityRenderer(ModEntities.ALLIED_TROOP.get(), AlliedTroopRenderer::new);
        event.registerEntityRenderer(ModEntities.MORTAR_SHELL.get(), MortarShellRenderer::new);
    }
}
