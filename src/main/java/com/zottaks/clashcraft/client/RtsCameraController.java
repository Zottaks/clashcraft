package com.zottaks.clashcraft.client;

import com.mojang.blaze3d.platform.Window;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.config.ClashCraftConfig;
import com.zottaks.clashcraft.network.RequestSyncPayload;
import com.zottaks.clashcraft.village.VillageTerritory;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Matrix4f;

/**
 * Manages the Reign of Nether-style orthographic RTS camera state and transitions.
 */
public final class RtsCameraController {
    public static final float DEFAULT_YAW = 135.0F;
    public static final float DEFAULT_PITCH = 45.0F;
    public static final float MIN_PITCH = 25.0F;
    public static final float MAX_PITCH = 82.0F;
    public static final float MIN_ZOOM = 8.0F;
    public static final float MAX_ZOOM = 72.0F;
    public static final float ORTHO_NEAR = -1500.0F;
    public static final float ORTHO_FAR = 1500.0F;

    private static final class AudioCamera extends Camera {
        void updateAudioPose(Vec3 pos, float yRot, float xRot) {
            this.setPosition(pos.x, pos.y, pos.z);
            this.setRotation(yRot, xRot);
        }
    }

    private static final AudioCamera AUDIO_CAMERA = new AudioCamera();

    private static volatile boolean enabled = false;
    private static boolean initializedOnce = false;

    private static double focusX, focusY, focusZ;
    private static double prevFocusX, prevFocusY, prevFocusZ;

    private static float yaw = DEFAULT_YAW;
    private static float prevYaw = DEFAULT_YAW;
    private static float pitch = DEFAULT_PITCH;
    private static float prevPitch = DEFAULT_PITCH;

    private static float zoom = 24.0F;
    private static float targetZoom = 24.0F;
    private static float prevZoom = 24.0F;

    private static CloudStatus savedCloudStatus = null;
    private static Boolean savedSmartCull = null;

    private RtsCameraController() {
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void toggle() {
        if (enabled) {
            disable();
        } else {
            enable();
        }
    }

    public static void enable() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (enabled) {
            return;
        }
        if (ClientVillageData.getTownHall() == null) {
            // Re-request sync in case player just joined, then show clear hint to craft & place Town Hall first
            PacketDistributor.sendToServer(RequestSyncPayload.INSTANCE);
            mc.player.displayClientMessage(
                    Component.translatable("msg.clashcraft.err.need_th_to_enter").withStyle(ChatFormatting.RED),
                    true
            );
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.VILLAGER_NO, 1.0F));
            return;
        }

        if (!initializedOnce) {
            resetAngles();
            initializedOnce = true;
        }
        centerOnVillageOrPlayer(true);

        savedCloudStatus = mc.options.cloudStatus().get();
        mc.options.cloudStatus().set(CloudStatus.OFF);
        savedSmartCull = mc.smartCull;
        mc.smartCull = false;

        enabled = true;
        PacketDistributor.sendToServer(RequestSyncPayload.INSTANCE);
        mc.setScreen(new RtsScreen());
        if (mc.levelRenderer != null) {
            mc.levelRenderer.needsUpdate();
        }
    }

    public static void disable() {
        Minecraft mc = Minecraft.getInstance();
        boolean wasEnabled = enabled;
        enabled = false;
        restoreClientSettings(mc);
        if (wasEnabled && mc.screen instanceof RtsScreen) {
            mc.setScreen(null);
        }
        if (wasEnabled && mc.levelRenderer != null) {
            mc.levelRenderer.needsUpdate();
        }
    }

    public static void onScreenRemoved() {
        if (!enabled) {
            return;
        }
        enabled = false;
        Minecraft mc = Minecraft.getInstance();
        restoreClientSettings(mc);
        if (mc.levelRenderer != null) {
            mc.levelRenderer.needsUpdate();
        }
    }

    public static void onDisconnect() {
        onScreenRemoved();
        initializedOnce = false;
    }

    private static void restoreClientSettings(Minecraft mc) {
        if (savedCloudStatus != null && mc.options != null) {
            mc.options.cloudStatus().set(savedCloudStatus);
            savedCloudStatus = null;
        }
        if (savedSmartCull != null) {
            mc.smartCull = savedSmartCull;
            savedSmartCull = null;
        }
    }

    public static void resetAngles() {
        yaw = DEFAULT_YAW;
        prevYaw = DEFAULT_YAW;
        pitch = DEFAULT_PITCH;
        prevPitch = DEFAULT_PITCH;
        float defaultZ = (float) (ClashCraftConfig.CLIENT_SPEC.isLoaded() ? ClashCraftConfig.CLIENT.defaultZoom.get() : 24.0);
        targetZoom = Mth.clamp(defaultZ, MIN_ZOOM, MAX_ZOOM);
        zoom = targetZoom;
        prevZoom = targetZoom;
    }

    public static void enableForBattle() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            return;
        }
        if (!initializedOnce) {
            resetAngles();
            initializedOnce = true;
        }
        if (!enabled) {
            savedCloudStatus = mc.options.cloudStatus().get();
            mc.options.cloudStatus().set(CloudStatus.OFF);
            savedSmartCull = mc.smartCull;
            mc.smartCull = false;
            enabled = true;
        }
        centerOnActiveBattle();
        if (!(mc.screen instanceof RtsScreen)) {
            mc.setScreen(new RtsScreen());
        }
        if (mc.levelRenderer != null) {
            mc.levelRenderer.needsUpdate();
        }
    }

    public static void centerOnActiveBattle() {
        Vec3 c = ClientBattleData.getCenter();
        focusX = c.x;
        focusY = c.y;
        focusZ = c.z;
        prevFocusX = focusX;
        prevFocusY = focusY;
        prevFocusZ = focusZ;
        yaw = DEFAULT_YAW;
        prevYaw = yaw;
        pitch = 46.0F;
        prevPitch = pitch;
        targetZoom = 34.0F;
        zoom = targetZoom;
        prevZoom = targetZoom;
    }

    /**
     * Returns the world anchor of the currently active Town Hall (enemy Town Hall during a battle,
     * otherwise the player's own Town Hall, falling back to focus when none is present).
     */
    public static Vec3 getActiveTownHallAnchor() {
        if (ClientBattleData.isActive()) {
            return ClientBattleData.getTownHallAudioAnchor();
        }
        BuildingInstance th = ClientVillageData.getTownHall();
        if (th != null) {
            return new Vec3(
                    VillageTerritory.centerX(th) + 0.5,
                    th.getOrigin().getY() + 8.0,
                    VillageTerritory.centerZ(th) + 0.5
            );
        }
        return new Vec3(focusX, focusY + 6.0, focusZ);
    }

    public static void centerOnVillageOrPlayer(boolean snap) {
        if (ClientBattleData.isActive()) {
            centerOnActiveBattle();
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        if (player == null) {
            return;
        }
        BuildingInstance th = ClientVillageData.getTownHall();
        double tx;
        double ty;
        double tz;
        if (th != null) {
            Vec3 center = th.getCenter();
            tx = center.x;
            ty = th.getOrigin().getY() + 1.0;
            tz = center.z;
        } else {
            tx = player.getX();
            ty = player.getY();
            tz = player.getZ();
        }
        focusX = tx;
        focusY = ty;
        focusZ = tz;
        clampFocusToLoadedRange(mc);
        if (snap) {
            prevFocusX = focusX;
            prevFocusY = focusY;
            prevFocusZ = focusZ;
        }
    }

    public static void tick(boolean forward, boolean back, boolean left, boolean right, boolean rotLeft, boolean rotRight) {
        if (!enabled) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) {
            disable();
            return;
        }

        prevFocusX = focusX;
        prevFocusY = focusY;
        prevFocusZ = focusZ;
        prevYaw = yaw;
        prevPitch = pitch;
        prevZoom = zoom;

        double rotSpeed = 2.8 * (ClashCraftConfig.CLIENT_SPEC.isLoaded() ? ClashCraftConfig.CLIENT.rotateSpeed.get() : 1.0);
        if (rotLeft) {
            yaw -= (float) rotSpeed;
        }
        if (rotRight) {
            yaw += (float) rotSpeed;
        }

        double moveZ = (forward ? 1.0 : 0.0) - (back ? 1.0 : 0.0);
        double moveX = (right ? 1.0 : 0.0) - (left ? 1.0 : 0.0);
        if (moveX != 0.0 || moveZ != 0.0) {
            double len = Math.hypot(moveX, moveZ);
            moveX /= len;
            moveZ /= len;
            double panMult = ClashCraftConfig.CLIENT_SPEC.isLoaded() ? ClashCraftConfig.CLIENT.panSpeed.get() : 1.0;
            double speed = Math.max(0.45, zoom * 0.045) * panMult;
            panLocal(moveX * speed, moveZ * speed);
        }

        // Smooth zoom easing
        zoom = Mth.lerp(0.32F, zoom, targetZoom);

        // Smoothly follow terrain height beneath focus point (or flat battle arena ground)
        if (ClientBattleData.isActive()) {
            focusY = Mth.lerp(0.25, focusY, ClientBattleData.getGroundY() + 1.0);
        } else {
            ClientLevel level = mc.level;
            int bx = Mth.floor(focusX);
            int bz = Mth.floor(focusZ);
            if (level.hasChunkAt(new net.minecraft.core.BlockPos(bx, mc.player.getBlockY(), bz))) {
                int groundY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
                if (groundY > level.getMinBuildHeight()) {
                    focusY = Mth.lerp(0.14, focusY, groundY);
                }
            }
        }

        clampFocusToLoadedRange(mc);
    }

    public static void panLocal(double rightAmount, double forwardAmount) {
        double yawRad = Math.toRadians(yaw);
        double fwdX = -Math.sin(yawRad);
        double fwdZ = Math.cos(yawRad);
        double rightX = -fwdZ;
        double rightZ = fwdX;
        focusX += fwdX * forwardAmount + rightX * rightAmount;
        focusZ += fwdZ * forwardAmount + rightZ * rightAmount;
        clampFocusToLoadedRange(Minecraft.getInstance());
    }

    public static void panByScreenDrag(double dragX, double dragY, int guiHeight) {
        double worldPerPixel = (2.0 * zoom) / Math.max(1.0, guiHeight);
        double pitchSin = Math.max(0.35, Math.sin(Math.toRadians(pitch)));
        double rightDelta = -dragX * worldPerPixel;
        double forwardDelta = (dragY * worldPerPixel) / pitchSin;
        panLocal(rightDelta, forwardDelta);
        prevFocusX = focusX;
        prevFocusZ = focusZ;
    }

    public static void rotateByScreenDrag(double dragX, double dragY) {
        double rotMult = ClashCraftConfig.CLIENT_SPEC.isLoaded() ? ClashCraftConfig.CLIENT.rotateSpeed.get() : 1.0;
        yaw += (float) (dragX * 0.42 * rotMult);
        pitch = Mth.clamp(pitch + (float) (dragY * 0.30 * rotMult), MIN_PITCH, MAX_PITCH);
        prevYaw = yaw;
        prevPitch = pitch;
    }

    public static void adjustZoom(double scrollDelta) {
        double zoomMult = ClashCraftConfig.CLIENT_SPEC.isLoaded() ? ClashCraftConfig.CLIENT.zoomSpeed.get() : 1.0;
        float step = (float) (-scrollDelta * Math.max(1.5, targetZoom * 0.12) * zoomMult);
        targetZoom = Mth.clamp(targetZoom + step, MIN_ZOOM, MAX_ZOOM);
    }

    private static void clampFocusToLoadedRange(Minecraft mc) {
        if (ClientBattleData.isActive()) {
            double cx = ClientBattleData.getCenterX() + 0.5;
            double cz = ClientBattleData.getCenterZ() + 0.5;
            double limit = VillageTerritory.BORDER_HALF + 10.0;
            focusX = Mth.clamp(focusX, cx - limit, cx + limit);
            focusZ = Mth.clamp(focusZ, cz - limit, cz + limit);
            return;
        }
        Player player = mc.player;
        if (player == null) {
            return;
        }
        BuildingInstance th = ClientVillageData.getTownHall();
        if (th != null) {
            double cx = VillageTerritory.centerX(th) + 0.5;
            double cz = VillageTerritory.centerZ(th) + 0.5;
            double limit = VillageTerritory.BORDER_HALF + 14.0;
            focusX = Mth.clamp(focusX, cx - limit, cx + limit);
            focusZ = Mth.clamp(focusZ, cz - limit, cz + limit);
        }
        int renderDist = mc.options != null ? mc.options.getEffectiveRenderDistance() : 8;
        double maxRadius = Math.max(96.0, renderDist * 14.0);
        double dx = focusX - player.getX();
        double dz = focusZ - player.getZ();
        double dist = Math.hypot(dx, dz);
        if (dist > maxRadius) {
            double scale = maxRadius / dist;
            focusX = player.getX() + dx * scale;
            focusZ = player.getZ() + dz * scale;
        }
    }

    public static Vec3 getFocusPosition() {
        return new Vec3(focusX, focusY, focusZ);
    }

    public static Camera getAudioListenerCamera(Camera original) {
        Minecraft mc = Minecraft.getInstance();
        float pt = mc.getTimer().getGameTimeDeltaPartialTick(true);
        Vec3 anchor = getActiveTownHallAnchor();
        AUDIO_CAMERA.updateAudioPose(anchor, getYaw(pt), getPitch(pt));
        return AUDIO_CAMERA;
    }

    public static float getYaw(float partialTick) {
        return Mth.lerp(partialTick, prevYaw, yaw);
    }

    public static float getPitch(float partialTick) {
        return Mth.lerp(partialTick, prevPitch, pitch);
    }

    public static float getZoom(float partialTick) {
        return Mth.clamp(Mth.lerp(partialTick, prevZoom, zoom), MIN_ZOOM, MAX_ZOOM);
    }

    public static float getCurrentZoom() {
        Minecraft mc = Minecraft.getInstance();
        float pt = mc.getTimer().getGameTimeDeltaPartialTick(true);
        return getZoom(pt);
    }

    public static Vec3 getCameraPosition(float partialTick) {
        double fx = Mth.lerp(partialTick, prevFocusX, focusX);
        double fy = Mth.lerp(partialTick, prevFocusY, focusY);
        double fz = Mth.lerp(partialTick, prevFocusZ, focusZ);
        float y = getYaw(partialTick);
        float p = getPitch(partialTick);
        float z = getZoom(partialTick);

        double yawRad = Math.toRadians(y);
        double pitchRad = Math.toRadians(p);
        double lookX = -Math.sin(yawRad) * Math.cos(pitchRad);
        double lookY = -Math.sin(pitchRad);
        double lookZ = Math.cos(yawRad) * Math.cos(pitchRad);

        double backoff = Math.max(54.0, z * 1.4);
        return new Vec3(fx - lookX * backoff, fy - lookY * backoff, fz - lookZ * backoff);
    }

    public static Matrix4f createOrthoProjectionMatrix() {
        Window window = Minecraft.getInstance().getWindow();
        int width = Math.max(1, window.getScreenWidth());
        int height = Math.max(1, window.getScreenHeight());
        float halfH = getCurrentZoom();
        float halfW = halfH * ((float) width / (float) height);
        return new Matrix4f().setOrtho(-halfW, halfW, -halfH, halfH, ORTHO_NEAR, ORTHO_FAR);
    }
}
