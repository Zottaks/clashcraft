package com.zottaks.clashcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
 * Renders {@link MortarShellEntity} as a clean, heavy Clash of Clans-style cast-iron cannonball
 * (no fuse) with subtle height-based scale lift so the high arc reads smoothly even in the
 * orthographic RTS camera, plus a contracting ground shadow and warning ring at the target.
 */
public class MortarShellRenderer extends EntityRenderer<MortarShellEntity> {
    private static final ResourceLocation WHITE_TEX =
            ResourceLocation.withDefaultNamespace("textures/block/white_concrete.png");

    // Fixed world-space sun direction for smooth, steady metallic shading
    private static final float LIGHT_X = 0.45F;
    private static final float LIGHT_Y = 0.80F;
    private static final float LIGHT_Z = 0.39F;

    public MortarShellRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    @Override
    public boolean shouldRender(MortarShellEntity entity, Frustum camera, double camX, double camY, double camZ) {
        return entity.isClientReady();
    }

    @Override
    public ResourceLocation getTextureLocation(MortarShellEntity entity) {
        return WHITE_TEX;
    }

    @Override
    public void render(MortarShellEntity entity, float entityYaw, float partialTick,
                       PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        if (!entity.isClientReady()) {
            return;
        }
        double t = entity.getSmoothProgress(partialTick);

        // Match LevelRenderer.renderEntity's exact xOld/yOld/zOld interpolation offset
        double rx = Mth.lerp(partialTick, entity.xOld, entity.getX());
        double ry = Mth.lerp(partialTick, entity.yOld, entity.getY());
        double rz = Mth.lerp(partialTick, entity.zOld, entity.getZ());

        Vec3 arcPos = entity.getArcPosition(t);
        Vec3 target = entity.getTargetPosition();
        int lv = entity.getShellLevel();

        // Subtle orthographic perspective cue: swells slightly near apex, tightens as it slams down
        float apexFactor = (float) Math.sin(t * Math.PI);
        float radius = 0.46F + 0.24F * apexFactor + (lv - 1) * 0.03F;

        // Pass 1: smooth solid cast-iron cannonball (no fuse, steady lighting so it never flickers)
        poseStack.pushPose();
        poseStack.translate(arcPos.x - rx, arcPos.y - ry, arcPos.z - rz);

        VertexConsumer solid = buffer.getBuffer(RenderType.entityCutoutNoCull(WHITE_TEX));
        if (lv >= 3) {
            // Heavy forged dark-iron shell with subtle warm metallic highlight
            drawShadedSphere(poseStack, solid, radius, 10, 14,
                    0.18F, 0.16F, 0.16F, 0.88F, 0.56F, 0.30F, LightTexture.FULL_BRIGHT);
        } else if (lv == 2) {
            // Tempered dark steel cannonball
            drawShadedSphere(poseStack, solid, radius, 10, 14,
                    0.20F, 0.22F, 0.26F, 0.84F, 0.88F, 0.96F, packedLight);
        } else {
            // Classic dark cast-iron cannonball
            drawShadedSphere(poseStack, solid, radius, 10, 14,
                    0.15F, 0.15F, 0.18F, 0.72F, 0.74F, 0.80F, packedLight);
        }
        poseStack.popPose();

        // Pass 2: contracting ground shadow & subtle impact ring at target
        poseStack.pushPose();
        poseStack.translate(target.x - rx, target.y - ry + 0.06, target.z - rz);
        VertexConsumer trans = buffer.getBuffer(RenderType.entityTranslucent(WHITE_TEX));

        float shadowR = Mth.lerp((float) t, 1.05F, 0.44F);
        float shadowAlpha = Mth.lerp((float) t, 0.16F, 0.55F);
        drawGroundRing(poseStack, trans, 0.0F, shadowR, 0.0F, 20, 0.05F, 0.04F, 0.04F, shadowAlpha, LightTexture.FULL_BRIGHT);

        if (t > 0.45) {
            float rt = (float) ((t - 0.45) / 0.55);
            float outer = Mth.lerp(rt, 2.35F, 0.55F);
            float inner = Math.max(0.05F, outer - 0.16F);
            float ringAlpha = 0.22F + 0.52F * rt;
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
