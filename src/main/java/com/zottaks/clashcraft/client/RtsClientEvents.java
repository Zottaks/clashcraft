package com.zottaks.clashcraft.client;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.village.VillageTerritory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.Set;

public final class RtsClientEvents {
    private static final double TH_AUDIO_MAX_DIST = 96.0;
    private static final double TH_AUDIO_FULL_DIST = VillageTerritory.BUILD_HALF + 4.0;
    private static final double TH_AUDIO_BORDER_DIST = VillageTerritory.BORDER_HALF + 16.0;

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
            VillageMusicController.stop(mc);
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

        // Handle battle start / next base / return home transitions from server
        if (ClientBattleData.consumePendingEnterOrRecenter()) {
            RtsCameraController.enableForBattle();
        } else if (ClientBattleData.consumePendingExit()) {
            if (RtsCameraController.isEnabled()) {
                RtsCameraController.centerOnVillageOrPlayer(true);
                if (mc.levelRenderer != null) {
                    mc.levelRenderer.needsUpdate();
                }
            }
        }

        // Keep RtsScreen visible during an active raid (e.g. right after dimension teleport clears screen)
        if (ClientBattleData.isActive() && RtsCameraController.isEnabled() && mc.screen == null) {
            mc.setScreen(new RtsScreen());
        }

        // Toggle RTS mode when hotkey is pressed outside RTS screen
        while (ClashCraftKeyMappings.TOGGLE_RTS.consumeClick()) {
            if (ClientBattleData.isActive()) {
                RtsCameraController.enableForBattle();
            } else {
                RtsCameraController.toggle();
            }
        }

        // Safety net: never leave the player stuck in ortho projection if RtsScreen was replaced
        if (RtsCameraController.isEnabled() && !(mc.screen instanceof RtsScreen) && !ClientBattleData.isActive()) {
            RtsCameraController.onScreenRemoved();
        }

        // Surface server feedback as actionbar when the player is outside RTS mode (e.g. build finished)
        Component pending = ClientVillageData.consumePendingActionbar();
        if (pending != null && !RtsCameraController.isEnabled()) {
            mc.player.displayClientMessage(pending, true);
        }

        VillageMusicController.tick(mc);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        Minecraft mc = Minecraft.getInstance();
        RtsCameraController.onDisconnect();
        VillageMusicController.stop(mc);
        ClientBattleData.clear();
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
    public static void onPlaySound(PlaySoundEvent event) {
        SoundInstance original = event.getSound();
        if (original == null || original instanceof ScaledSoundInstance) {
            return;
        }

        // Suppress vanilla music whenever ClashCraft village/battle music is active
        if (original.getSource() == SoundSource.MUSIC) {
            ResourceLocation loc = original.getLocation();
            if (loc != null && !ClashCraftMod.MOD_ID.equals(loc.getNamespace())
                    && VillageMusicController.shouldSuppressVanillaMusic()) {
                event.setSound(null);
            }
            return;
        }

        // In F8 RTS mode (or during a battle), sample positional world sounds relative to the active Town Hall
        if (!RtsCameraController.isEnabled()) {
            return;
        }
        if (original.isRelative() || original.getAttenuation() != SoundInstance.Attenuation.LINEAR) {
            return;
        }
        if (original instanceof TickableSoundInstance) {
            return;
        }
        SoundSource src = original.getSource();
        if (src == SoundSource.MASTER || src == SoundSource.VOICE || src == SoundSource.MUSIC) {
            return;
        }

        Vec3 anchor = RtsCameraController.getActiveTownHallAnchor();
        if (anchor == null) {
            return;
        }
        double dx = original.getX() - anchor.x;
        double dy = (original.getY() - anchor.y) * 0.5;
        double dz = original.getZ() - anchor.z;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);

        if (dist > TH_AUDIO_MAX_DIST) {
            event.setSound(null);
            return;
        }

        float scale;
        if (dist <= TH_AUDIO_FULL_DIST) {
            scale = 1.0F;
        } else if (dist <= TH_AUDIO_BORDER_DIST) {
            double t = (dist - TH_AUDIO_FULL_DIST) / (TH_AUDIO_BORDER_DIST - TH_AUDIO_FULL_DIST);
            scale = (float) (1.0 - t * 0.62);
        } else {
            double t = (dist - TH_AUDIO_BORDER_DIST) / (TH_AUDIO_MAX_DIST - TH_AUDIO_BORDER_DIST);
            scale = (float) (0.38 * (1.0 - t));
        }
        if (scale < 0.03F) {
            event.setSound(null);
            return;
        }
        event.setSound(new ScaledSoundInstance(original, scale));
    }

    @SubscribeEvent
    public static void onPlaySoundSource(PlaySoundSourceEvent event) {
        if (RtsCameraController.isEnabled()
                && event.getSound() != null
                && event.getSound().getAttenuation() == SoundInstance.Attenuation.LINEAR) {
            event.getChannel().linearAttenuation(128.0F);
        }
    }
}
