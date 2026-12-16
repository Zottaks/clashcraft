package com.zottaks.clashcraft.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4fStack;

import java.util.UUID;

public final class RtsWorldRenderer {

    private RtsWorldRenderer() {
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        if (!RtsCameraController.isEnabled()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!(mc.screen instanceof RtsScreen screen) || mc.level == null) {
            return;
        }

        UUID selectedId = screen.getSelectedBuildingId();
        UUID hoveredId = screen.getHoveredBuildingId();
        BuildingType placingType = screen.getPlacingType();
        BlockPos ghostOrigin = screen.getGhostOrigin();
        boolean hasGhost = placingType != null && ghostOrigin != null;

        BuildingInstance selectedBuilding = null;
        BuildingInstance hoveredBuilding = null;
        if (selectedId != null || (hoveredId != null && placingType == null)) {
            for (BuildingInstance b : ClientVillageData.getBuildings()) {
                if (b.getId().equals(selectedId)) {
                    selectedBuilding = b;
                } else if (placingType == null && b.getId().equals(hoveredId)) {
                    hoveredBuilding = b;
                }
            }
        }

        if (!hasGhost && selectedBuilding == null && hoveredBuilding == null) {
            return;
        }

        Matrix4fStack mvStack = RenderSystem.getModelViewStack();
        mvStack.pushMatrix();
        try {
            mvStack.set(event.getModelViewMatrix());
            RenderSystem.applyModelViewMatrix();

            PoseStack poseStack = new PoseStack();
            Vec3 camPos = event.getCamera().getPosition();
            poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

            MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
            RenderSystem.enableDepthTest();

            // IMPORTANT (MC 1.21+): debugFilledBox() and lines() both use BufferSource's shared
            // BufferBuilder. Never hold two VertexConsumers from BufferSource at the same time —
            // requesting a second shared RenderType immediately ends the first BufferBuilder.

            // Pass 1: filled translucent boxes (each flushed independently to avoid TRIANGLE_STRIP chaining)
            if (selectedBuilding != null) {
                AABB box = selectedBuilding.getBoundingBox().inflate(0.06);
                drawFilledBox(
                        bufferSource, poseStack,
                        box.minX, box.minY + 0.02, box.minZ,
                        box.maxX, box.minY + 1.04, box.maxZ,
                        1.0F, 0.82F, 0.18F, 0.22F
                );
            }

            if (hasGhost) {
                boolean ghostValid = screen.isGhostValid();
                float r = ghostValid ? 0.18F : 0.95F;
                float g = ghostValid ? 0.92F : 0.22F;
                float b = ghostValid ? 0.34F : 0.22F;

                double x0 = ghostOrigin.getX();
                double y0 = ghostOrigin.getY();
                double z0 = ghostOrigin.getZ();
                double x1 = x0 + placingType.getSizeX();
                double y1 = y0 + placingType.getStats(1).height();
                double z1 = z0 + placingType.getSizeZ();

                // Translucent ground pad
                drawFilledBox(
                        bufferSource, poseStack,
                        x0 + 0.01, y0 + 0.02, z0 + 0.01,
                        x1 - 0.01, y0 + 1.04, z1 - 0.01,
                        r, g, b, 0.34F
                );
                // Soft translucent bounding volume preview
                drawFilledBox(
                        bufferSource, poseStack,
                        x0 + 0.03, y0 + 1.04, z0 + 0.03,
                        x1 - 0.03, y1, z1 - 0.03,
                        r, g, b, 0.14F
                );
            }

            // Pass 2: wireframe outlines and placement footprint grid
            VertexConsumer lineConsumer = bufferSource.getBuffer(RenderType.lines());

            if (selectedBuilding != null) {
                LevelRenderer.renderLineBox(
                        poseStack, lineConsumer,
                        selectedBuilding.getBoundingBox().inflate(0.06),
                        1.0F, 0.86F, 0.22F, 0.98F
                );
                if (selectedBuilding.getType().isDefense()) {
                    double range = selectedBuilding.getCurrentStats().attackRange();
                    if (range > 0.0) {
                        double cx = selectedBuilding.getOrigin().getX() + selectedBuilding.getType().getSizeX() * 0.5;
                        double cz = selectedBuilding.getOrigin().getZ() + selectedBuilding.getType().getSizeZ() * 0.5;
                        float cy = (float) (selectedBuilding.getOrigin().getY() + 1.09);
                        boolean wiz = selectedBuilding.getType() == BuildingType.WIZARD_TOWER;
                        drawCircle(poseStack, lineConsumer, cx, cy, cz, range,
                                wiz ? 0.85F : 0.45F, wiz ? 0.45F : 0.92F, 1.0F, 0.75F);
                    }
                }
            }
            if (hoveredBuilding != null) {
                LevelRenderer.renderLineBox(
                        poseStack, lineConsumer,
                        hoveredBuilding.getBoundingBox().inflate(0.06),
                        0.72F, 0.92F, 1.0F, 0.85F
                );
            }

            if (hasGhost) {
                boolean ghostValid = screen.isGhostValid();
                float r = ghostValid ? 0.18F : 0.95F;
                float g = ghostValid ? 0.92F : 0.22F;
                float b = ghostValid ? 0.34F : 0.22F;

                int sx = placingType.getSizeX();
                int sz = placingType.getSizeZ();
                int h = placingType.getStats(1).height();

                double x0 = ghostOrigin.getX();
                double y0 = ghostOrigin.getY();
                double z0 = ghostOrigin.getZ();
                double x1 = x0 + sx;
                double y1 = y0 + h;
                double z1 = z0 + sz;

                LevelRenderer.renderLineBox(poseStack, lineConsumer, new AABB(x0, y0, z0, x1, y1, z1), r, g, b, 0.95F);

                // 1x1 block grid lines across top of the ground pad (normals match line tangent)
                PoseStack.Pose pose = poseStack.last();
                float gridY = (float) (y0 + 1.05);
                for (int dx = 0; dx <= sx; dx++) {
                    float gx = (float) (x0 + dx);
                    lineConsumer.addVertex(pose, gx, gridY, (float) z0).setColor(r, g, b, 0.85F).setNormal(pose, 0.0F, 0.0F, 1.0F);
                    lineConsumer.addVertex(pose, gx, gridY, (float) z1).setColor(r, g, b, 0.85F).setNormal(pose, 0.0F, 0.0F, 1.0F);
                }
                for (int dz = 0; dz <= sz; dz++) {
                    float gz = (float) (z0 + dz);
                    lineConsumer.addVertex(pose, (float) x0, gridY, gz).setColor(r, g, b, 0.85F).setNormal(pose, 1.0F, 0.0F, 0.0F);
                    lineConsumer.addVertex(pose, (float) x1, gridY, gz).setColor(r, g, b, 0.85F).setNormal(pose, 1.0F, 0.0F, 0.0F);
                }

                // 3-block required spacing perimeter for non-wall buildings
                if (!placingType.isWall()) {
                    double m = BuildingInstance.MIN_BUILDING_SPACING;
                    boolean spacingBad = ClientVillageData.violatesSpacing(ghostOrigin, placingType);
                    float sr = spacingBad ? 1.0F : 1.0F;
                    float sg = spacingBad ? 0.2F : 0.9F;
                    float sb = spacingBad ? 0.2F : 0.35F;
                    float sa = spacingBad ? 0.95F : 0.45F;
                    drawRect(poseStack, lineConsumer, x0 - m, gridY + 0.02F, z0 - m, x1 + m, z1 + m, sr, sg, sb, sa);
                }

                // Defense attack range ring preview
                if (placingType.isDefense()) {
                    double range = placingType.getStats(1).attackRange();
                    if (range > 0.0) {
                        double cx = x0 + sx * 0.5;
                        double cz = z0 + sz * 0.5;
                        drawCircle(poseStack, lineConsumer, cx, gridY + 0.04F, cz, range,
                                ghostValid ? 0.55F : 0.95F, ghostValid ? 0.95F : 0.28F, ghostValid ? 1.0F : 0.28F, 0.72F);
                    }
                }
            }

            bufferSource.endBatch(RenderType.lines());
        } finally {
            mvStack.popMatrix();
            RenderSystem.applyModelViewMatrix();
        }
    }

    private static void drawRect(PoseStack poseStack, VertexConsumer consumer,
                                 double x0, float y, double z0, double x1, double z1,
                                 float r, float g, float b, float a) {
        PoseStack.Pose pose = poseStack.last();
        consumer.addVertex(pose, (float) x0, y, (float) z0).setColor(r, g, b, a).setNormal(pose, 1, 0, 0);
        consumer.addVertex(pose, (float) x1, y, (float) z0).setColor(r, g, b, a).setNormal(pose, 1, 0, 0);
        consumer.addVertex(pose, (float) x1, y, (float) z0).setColor(r, g, b, a).setNormal(pose, 0, 0, 1);
        consumer.addVertex(pose, (float) x1, y, (float) z1).setColor(r, g, b, a).setNormal(pose, 0, 0, 1);
        consumer.addVertex(pose, (float) x1, y, (float) z1).setColor(r, g, b, a).setNormal(pose, -1, 0, 0);
        consumer.addVertex(pose, (float) x0, y, (float) z1).setColor(r, g, b, a).setNormal(pose, -1, 0, 0);
        consumer.addVertex(pose, (float) x0, y, (float) z1).setColor(r, g, b, a).setNormal(pose, 0, 0, -1);
        consumer.addVertex(pose, (float) x0, y, (float) z0).setColor(r, g, b, a).setNormal(pose, 0, 0, -1);
    }

    private static void drawCircle(PoseStack poseStack, VertexConsumer consumer,
                                   double cx, float y, double cz, double radius,
                                   float r, float g, float b, float a) {
        PoseStack.Pose pose = poseStack.last();
        int segments = 56;
        for (int i = 0; i < segments; i++) {
            double a0 = (Math.PI * 2.0 * i) / segments;
            double a1 = (Math.PI * 2.0 * (i + 1)) / segments;
            float x0 = (float) (cx + Math.cos(a0) * radius);
            float z0 = (float) (cz + Math.sin(a0) * radius);
            float x1 = (float) (cx + Math.cos(a1) * radius);
            float z1 = (float) (cz + Math.sin(a1) * radius);
            float nx = x1 - x0;
            float nz = z1 - z0;
            float len = (float) Math.hypot(nx, nz);
            if (len > 1e-5F) {
                nx /= len;
                nz /= len;
            }
            consumer.addVertex(pose, x0, y, z0).setColor(r, g, b, a).setNormal(pose, nx, 0, nz);
            consumer.addVertex(pose, x1, y, z1).setColor(r, g, b, a).setNormal(pose, nx, 0, nz);
        }
    }

    private static void drawFilledBox(
            MultiBufferSource.BufferSource bufferSource,
            PoseStack poseStack,
            double minX, double minY, double minZ,
            double maxX, double maxY, double maxZ,
            float r, float g, float b, float a
    ) {
        VertexConsumer consumer = bufferSource.getBuffer(RenderType.debugFilledBox());
        LevelRenderer.addChainedFilledBoxVertices(poseStack, consumer, minX, minY, minZ, maxX, maxY, maxZ, r, g, b, a);
        bufferSource.endBatch(RenderType.debugFilledBox());
    }
}
