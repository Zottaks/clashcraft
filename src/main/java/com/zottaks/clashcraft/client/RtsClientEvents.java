package com.zottaks.clashcraft.client;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.Set;

public final class RtsClientEvents {
    private static final Set<ResourceLocation> HIDDEN_HUD_LAYERS = Set.of(
            VanillaGuiLayers.CROSSHAIR,
            VanillaGuiLayers.HOTBAR,
            VanillaGuiLayers.EXPERIENCE_BAR,
            VanillaGuiLayers.EXPERIENCE_LEVEL,
            VanillaGuiLayers.JUMP_METER,
            VanillaGuiLayers.PLAYER_HEALTH,
            VanillaGuiLayers.ARMOR_LEVEL,
            VanillaGuiLayers.FOOD_LEVEL,
            VanillaGuiLayers.AIR_LEVEL,
            VanillaGuiLayers.VEHICLE_HEALTH,
            VanillaGuiLayers.SELECTED_ITEM_NAME,
            VanillaGuiLayers.SPECTATOR_TOOLTIP,
            VanillaGuiLayers.CAMERA_OVERLAYS
    );

    private static boolean welcomeShown = false;

    private RtsClientEvents() {
    }

    @SubscribeEvent
    public static void onClientTickPost(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }

        if (!welcomeShown && ClientVillageData.isSynced()) {
            welcomeShown = true;
            if (ClientVillageData.getTownHall() == null) {
                mc.player.displayClientMessage(
                        Component.translatable("msg.clashcraft.welcome_craft", ClashCraftKeyMappings.TOGGLE_RTS.getTranslatedKeyMessage())
                                .withStyle(ChatFormatting.GOLD),
                        false
                );
            } else {
                mc.player.displayClientMessage(
                        Component.translatable("msg.clashcraft.welcome", ClashCraftKeyMappings.TOGGLE_RTS.getTranslatedKeyMessage())
                                .withStyle(ChatFormatting.GOLD),
                        false
                );
            }
        }

        // Toggle RTS mode when hotkey is pressed outside RTS screen
        while (ClashCraftKeyMappings.TOGGLE_RTS.consumeClick()) {
            RtsCameraController.toggle();
        }

        // Safety net: never leave the player stuck in ortho projection if RtsScreen was replaced
        if (RtsCameraController.isEnabled() && !(mc.screen instanceof RtsScreen)) {
            RtsCameraController.onScreenRemoved();
        }

        // Surface server feedback as actionbar when the player is outside RTS mode (e.g. build finished)
        Component pending = ClientVillageData.consumePendingActionbar();
        if (pending != null && !RtsCameraController.isEnabled()) {
            mc.player.displayClientMessage(pending, true);
        }
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        RtsCameraController.onDisconnect();
        ClientVillageData.clear();
        welcomeShown = false;
    }

    @SubscribeEvent
    public static void onRenderGuiLayerPre(RenderGuiLayerEvent.Pre event) {
        if (RtsCameraController.isEnabled() && HIDDEN_HUD_LAYERS.contains(event.getName())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        if (RtsCameraController.isEnabled()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderBlockHighlight(RenderHighlightEvent.Block event) {
        if (RtsCameraController.isEnabled()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (RtsCameraController.isEnabled()) {
            event.setNearPlaneDistance(2000.0F);
            event.setFarPlaneDistance(4000.0F);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlaySoundSource(PlaySoundSourceEvent event) {
        // Widen OpenAL linear falloff so sounds across the visible RTS village stay clear
        if (RtsCameraController.isEnabled()
                && event.getSound() != null
                && event.getSound().getAttenuation() == SoundInstance.Attenuation.LINEAR) {
            event.getChannel().linearAttenuation(64.0F);
        }
    }
}
