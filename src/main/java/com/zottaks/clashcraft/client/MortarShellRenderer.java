package com.zottaks.clashcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.zottaks.clashcraft.entity.MortarShellEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Renders {@link MortarShellEntity} as a bold, glossy Clash of Clans-style iron cannonball
 * (glowing embers at Lv 3) with a lit tumbling fuse, subtle height-based scale lift so the
 * high arc reads clearly even in the orthographic RTS camera, plus a contracting ground
 * shadow and subtle red impact ring at the target point.
 */
public class MortarShellRenderer extends EntityRenderer<MortarShellEntity> {
    private static final ResourceLocation WHITE_TEX =
            ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");

    // Sun direction for crisp Lambert + specular shading on the cannonball
    private static final float LIGHT_X = 0.45F;
    private static final float LIGHT_Y = 0.80F;
    private static final float LIGHT_Z = 0.39F;

    public MortarShellRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public boolean shouldRender(MortarShellEntity entity, Frustum camera, double camX, double camY, double camZ) {
        return true;
    }

    @Override
    public ResourceLocation getTextureLocation(MortarShellEntity entity) {
        return WHITE_TEX;
    }

    @Override
    public void render(MortarShellEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        int flight = entity.getFlightTicks();
        double t = Mth.clamp((entity.getElapsedTicks() + partialTick) / (double) flight, 0.0, 1.0);

        double lerpX = Mth.lerp(partialTick, entity.xo, entity.getX());
        double lerpY = Mth.lerp(partialTick, entity.yo, entity.getY());
        double lerpZ = Mth.lerp(partialTick, entity.zo, entity.getZ());

        Vec3 arcPos = entity.getArcPosition(t);
        Vec3 target = entity.getTargetPosition();
        int lv = entity.getShellLevel();

        // Subtle orthographic perspective cue: grows slightly larger near the apex, shrinks as it slams down
        float apexFactor = (float) Math.sin(t * Math.PI);
        float radius = 0.44F + 0.24F * apexFactor + (lv - 1) * 0.03F;
        float spinDeg = (float) (t * 540.0);

        // Pass 1: opaque cannonball + bright lit fuse spark (entityCutoutNoCull)
        poseStack.pushPose();
        poseStack.translate(arcPos.x - lerpX, arcPos.y - lerpY, arcPos.z - lerpZ);
        poseStack.mulPose(Axis.XP.rotationDegrees(spinDeg));
        poseStack.mulPose(Axis.ZP.rotationDegrees(spinDeg * 0.6F));

        VertexConsumer solid = buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE_TEX));
        if (lv >= 3) {
            // Heavy volcanic/molten iron shell (dark charcoal with hot orange glow)
            drawShadedSphere(poseStack, solid, radius, 8, 12,
                    0.18F, 0.14F, 0.13F, 1.0F, 0.48F, 0.14F, LightTexture.FULL_BRIGHT);
        } else if (lv == 2) {
            // Dark tempered steel cannonball with bright specular sheen
            drawShadedSphere(poseStack, solid, radius, 8, 12,
                    0.20F, 0.22F, 0.26F, 0.85F, 0.88F, 0.96F, packedLight);
        } else {
            // Classic dark cast-iron Clash of Clans cannonball
            drawShadedSphere(poseStack, solid, radius, 8, 12,
                    0.14F, 0.14F, 0.16F, 0.72F, 0.72F, 0.78F, packedLight);
        }

        // Tumbling fiery fuse glow nub at the top of the shell
        poseStack.pushPose();
        poseStack.translate(0.0, radius * 0.92, 0.0);
        float pulse = 0.16F + 0.05F * (float) Math.sin((entity.tickCount + partialTick) * 1.4F);
        drawShadedSphere(poseStack, solid, pulse, 5, 8,
                1.0F, 0.58F, 0.10F, 1.0F, 0.96F, 0.55F, LightTexture.FULL_BRIGHT);
        poseStack.popPose();
        poseStack.popPose();

        // Pass 2: contracting ground shadow & warning impact ring at the target ground point
        // (acquired after finishing solid quads so shared BufferBuilders never collide)
        poseStack.pushPose();
        poseStack.translate(target.x - lerpX, target.y - lerpY + 0.06, target.z - lerpZ);
        VertexConsumer trans = buffer.getBuffer(RenderType.entityTranslucent(WHITE_TEX));

        float shadowR = Mth.lerp((float) t, 1.05F, 0.42F);
        float shadowAlpha = Mth.lerp((float) t, 0.18F, 0.58F);
        drawGroundDisk(poseStack, trans, shadowR, 0.0F, 18, 0.05F, 0.04F, 0.04F, shadowAlpha, LightTexture.FULL_BRIGHT);

        // Crisp tightening amber/red target ring during the final descent (t > 0.45)
        if (t > 0.45) {
            float rt = (float) ((t - 0.45) / 0.55);
            float outer = Mth.lerp(rt, 2.35F, 0.55F);
            float inner = Math.max(0.05F, outer - 0.18F);
            float ringAlpha = 0.25F + 0.55F * rt;
            if (entity.isEnemyShell()) {
                drawGroundRing(poseStack, trans, inner, outer, 0.02F, 24, 1.0F, 0.22F, 0.16F, ringAlpha, LightTexture.FULL_BRIGHT);
            } else {
                drawGroundRing(poseStack, trans, inner, outer, 0.02F, 24, 1.0F, 0.56F, 0.14F, ringAlpha, LightTexture.FULL_BRIGHT);
            }
        }
        poseStack.popPose();
    }

    private static void drawShadedSphere(
            PoseStack poseStack, VertexConsumer consumer,
            float radius, int stacks, int slices,
            float baseR, float baseG, float baseB,
            float specR, float specG, float specB,
            int light
    ) {
        PoseStack.Pose pose = poseStack.last();
        for (int i = 0; i < stacks; i++) {
            double phi0 = Math.PI * ((double) i / stacks - 0.5);
            double phi1 = Math.PI * ((double) (i + 1) / stacks - 0.5);
            float y0 = (float) Math.sin(phi0);
            float y1 = (float) Math.sin(phi1);
            float r0 = (float) Math.cos(phi0);
            float r1 = (float) Math.cos(phi1);

            for (int j = 0; j < slices; j++) {
                double th0 = 2.0 * Math.PI * j / slices;
                double th1 = 2.0 * Math.PI * (j + 1) / slices;
                float c0 = (float) Math.cos(th0);
                float s0 = (float) Math.sin(th0);
                float c1 = (float) Math.cos(th1);
                float s1 = (float) Math.sin(th1);

                emitSphereVertex(consumer, pose, r0 * c0, y0, r0 * s0, radius, baseR, baseG, baseB, specR, specG, specB, light);
                emitSphereVertex(consumer, pose, r0 * c1, y0, r0 * s1, radius, baseR, baseG, baseB, specR, specG, specB, light);
                emitSphereVertex(consumer, pose, r1 * c1, y1, r1 * s1, radius, baseR, baseG, baseB, specR, specG, specB, light);
                emitSphereVertex(consumer, pose, r1 * c0, y1, r1 * s0, radius, baseR, baseG, baseB, specR, specG, specB, light);
            }
        }
    }

    private static void emitSphereVertex(
            VertexConsumer consumer, PoseStack.Pose pose,
            float nx, float ny, float nz, float radius,
            float baseR, float baseG, float baseB,
            float specR, float specG, float specB,
            int light
    ) {
        float ndl = Math.max(0.0F, nx * LIGHT_X + ny * LIGHT_Y + nz * LIGHT_Z);
        float diff = 0.42F + 0.68F * ndl;
        float spec = (float) Math.pow(ndl, 6.0) * 0.55F;
        float r = Mth.clamp(baseR * diff + specR * spec, 0.0F, 1.0F);
        float g = Mth.clamp(baseG * diff + specG * spec, 0.0F, 1.0F);
        float b = Mth.clamp(baseB * diff + specB * spec, 0.0F, 1.0F);
        consumer.addVertex(pose, nx * radius, ny * radius, nz * radius)
                .setColor(r, g, b, 1.0F)
                .setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, nx, ny, nz);
    }

    private static void drawGroundDisk(
            PoseStack poseStack, VertexConsumer consumer,
            float radius, float y, int segments,
            float r, float g, float b, float a, int light
    ) {
        drawGroundRing(poseStack, consumer, 0.0F, radius, y, segments, r, g, b, a, light);
    }

    private static void drawGroundRing(
            PoseStack poseStack, VertexConsumer consumer,
            float innerR, float outerR, float y, int segments,
            float r, float g, float b, float a, int light
    ) {
        PoseStack.Pose pose = poseStack.last();
        for (int i = 0; i < segments; i++) {
            double a0 = 2.0 * Math.PI * i / segments;
            double a1 = 2.0 * Math.PI * (i + 1) / segments;
            float c0 = (float) Math.cos(a0);
            float s0 = (float) Math.sin(a0);
            float c1 = (float) Math.cos(a1);
            float s1 = (float) Math.sin(a1);

            consumer.addVertex(pose, c0 * innerR, y, s0 * innerR).setColor(r, g, b, a).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            consumer.addVertex(pose, c0 * outerR, y, s0 * outerR).setColor(r, g, b, a).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            consumer.addVertex(pose, c1 * outerR, y, s1 * outerR).setColor(r, g, b, a).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            consumer.addVertex(pose, c1 * innerR, y, s1 * innerR).setColor(r, g, b, a).setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        }
    }
}
