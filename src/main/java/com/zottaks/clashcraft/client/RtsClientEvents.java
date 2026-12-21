package com.zottaks.clashcraft.client;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.village.VillageFx;
import com.zottaks.clashcraft.village.VillageTerritory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundSourceEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import java.util.Set;

public final class RtsClientEvents {
    private static final float VILLAGE_RTS_VOLUME = 0.56F;
    private static final float VILLAGE_RTS_EDGE_VOLUME = 0.36F;
    private static final float VILLAGE_FOOT_VOLUME = 0.58F;
    private static final float BATTLE_RTS_VOLUME = 0.78F;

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
    public static void onTitleScreenOpening(ScreenEvent.Opening event) {
        if (event.getScreen() instanceof TitleScreen) {
            event.setNewScreen(new ClashCraftTitleScreen());
        }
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

        // Mirror the invisible village mob barrier on the client so mobs never visibly poke past the gray border
        if (!ClientBattleData.isActive()) {
            BuildingInstance th = ClientVillageData.getTownHall();
            String dimId = mc.level.dimension().location().toString();
            if (th != null && dimId.equals(ClientVillageData.getHomeDimensionId())) {
                double cx = VillageTerritory.centerX(th) + 0.5;
                double cz = VillageTerritory.centerZ(th) + 0.5;
                double cy = th.getOrigin().getY();
                double pad = VillageTerritory.VILLAGE_BORDER_HALF + 2.0;
                AABB box = new AABB(cx - pad, cy + VillageTerritory.BARRIER_MIN_Y_OFFSET, cz - pad,
                        cx + pad, cy + VillageTerritory.BARRIER_MAX_Y_OFFSET, cz + pad);
                for (Mob mob : mc.level.getEntitiesOfClass(Mob.class, box)) {
                    VillageTerritory.enforceMobBarrierAt(th, mc.player.getUUID(), mob, false);
                }
            }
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
            if (loc != null && !ClashCraftMod.MODID.equals(loc.getNamespace())
                    && VillageMusicController.shouldSuppressVanillaMusic()) {
                event.setSound(null);
            }
            return;
        }

        if (original.isRelative() || original.getAttenuation() != SoundInstance.Attenuation.LINEAR) {
            return;
        }
        if (original instanceof TickableSoundInstance) {
            return;
        }
        SoundSource src = original.getSource();
        if (src == SoundSource.MASTER || src == SoundSource.VOICE || src == SoundSource.MUSIC || src == SoundSource.WEATHER) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            return;
        }
        double sx = original.getX();
        double sy = original.getY();
        double sz = original.getZ();

        // In F8 RTS mode: keep sounds strictly inside the active gray village border (or battle arena)
        if (RtsCameraController.isEnabled()) {
            if (ClientBattleData.isActive()) {
                Vec3 anchor = RtsCameraController.getActiveTownHallAnchor();
                if (anchor == null) {
                    return;
                }
                double cheb = VillageTerritory.borderChebyshevDistance(anchor.x, anchor.z, sx, sz);
                if (cheb > VillageFx.BATTLE_AUDIO_HALF) {
                    event.setSound(null);
                    return;
                }
                event.setSound(new ScaledSoundInstance(original, BATTLE_RTS_VOLUME, false));
                return;
            }

            BuildingInstance th = ClientVillageData.getTownHall();
            String dimId = mc.level.dimension().location().toString();
            if (th != null && dimId.equals(ClientVillageData.getHomeDimensionId())) {
                if (!VillageTerritory.isInsideVillageBorder(th, sx, sy, sz)) {
                    event.setSound(null);
                    return;
                }
                double cx = VillageTerritory.centerX(th) + 0.5;
                double cz = VillageTerritory.centerZ(th) + 0.5;
                double cheb = VillageTerritory.borderChebyshevDistance(cx, cz, sx, sz);
                double fadeStart = VillageTerritory.BUILD_HALF - 2.0;
                float scale;
                if (cheb <= fadeStart) {
                    scale = VILLAGE_RTS_VOLUME;
                } else {
                    double t = Math.min(1.0, (cheb - fadeStart) / (VillageTerritory.VILLAGE_BORDER_HALF - fadeStart));
                    scale = (float) (VILLAGE_RTS_VOLUME - t * (VILLAGE_RTS_VOLUME - VILLAGE_RTS_EDGE_VOLUME));
                }
                event.setSound(new ScaledSoundInstance(original, scale, false));
            }
            return;
        }

        // On foot: village sounds are slightly quieter inside the gray border and completely silent outside it
        BuildingInstance th = ClientVillageData.getTownHall();
        String dimId = mc.level.dimension().location().toString();
        if (th != null && dimId.equals(ClientVillageData.getHomeDimensionId())) {
            boolean soundInVillage = VillageTerritory.isInsideVillageBorder(th, sx, sy, sz);
            boolean playerInVillage = VillageTerritory.isInsideVillageBorder(
                    th, mc.player.getX(), mc.player.getY(), mc.player.getZ());
            if (soundInVillage && !playerInVillage) {
                event.setSound(null);
            } else if (soundInVillage) {
                event.setSound(new ScaledSoundInstance(original, VILLAGE_FOOT_VOLUME, true));
            }
        }
    }

    @SubscribeEvent
    public static void onPlaySoundSource(PlaySoundSourceEvent event) {
        if (RtsCameraController.isEnabled()
                && event.getSound() != null
                && event.getSound().getAttenuation() == SoundInstance.Attenuation.LINEAR) {
            event.getChannel().linearAttenuation(32.0F);
        }
    }
}
