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
        boolean ghostValid = screen.isGhostValid();

        Matrix4fStack mvStack = RenderSystem.getModelViewStack();
        mvStack.pushMatrix();
        mvStack.set(event.getModelViewMatrix());
        RenderSystem.applyModelViewMatrix();

        PoseStack poseStack = new PoseStack();
        Vec3 camPos = event.getCamera().getPosition();
        poseStack.translate(-camPos.x, -camPos.y, -camPos.z);

        MultiBufferSource.BufferSource bufferSource = mc.renderBuffers().bufferSource();
        VertexConsumer fillConsumer = bufferSource.getBuffer(RenderType.debugFilledBox());
        VertexConsumer lineConsumer = bufferSource.getBuffer(RenderType.lines());

        // Selection and hover highlights for existing buildings
        for (BuildingInstance b : ClientVillageData.getBuildings()) {
            boolean isSelected = b.getId().equals(selectedId);
            boolean isHovered = b.getId().equals(hoveredId) && placingType == null;
            if (!isSelected && !isHovered) {
                continue;
            }
            AABB box = b.getBoundingBox().inflate(0.06);
            if (isSelected) {
                LevelRenderer.addChainedFilledBoxVertices(
                        poseStack, fillConsumer,
                        box.minX, box.minY + 0.02, box.minZ,
                        box.maxX, box.minY + 1.04, box.maxZ,
                        1.0F, 0.82F, 0.18F, 0.22F
                );
                LevelRenderer.renderLineBox(poseStack, lineConsumer, box, 1.0F, 0.86F, 0.22F, 0.98F);
            } else {
                LevelRenderer.renderLineBox(poseStack, lineConsumer, box, 0.72F, 0.92F, 1.0F, 0.85F);
            }
        }

        // Building placement ghost preview
        if (placingType != null && ghostOrigin != null) {
            int sx = placingType.getSizeX();
            int sz = placingType.getSizeZ();
            int h = placingType.getStats(1).height();

            float r = ghostValid ? 0.18F : 0.95F;
            float g = ghostValid ? 0.92F : 0.22F;
            float b = ghostValid ? 0.34F : 0.22F;

            double x0 = ghostOrigin.getX();
            double y0 = ghostOrigin.getY();
            double z0 = ghostOrigin.getZ();
            double x1 = x0 + sx;
            double y1 = y0 + h;
            double z1 = z0 + sz;

            // Translucent ground pad
            LevelRenderer.addChainedFilledBoxVertices(
                    poseStack, fillConsumer,
                    x0 + 0.01, y0 + 0.02, z0 + 0.01,
                    x1 - 0.01, y0 + 1.04, z1 - 0.01,
                    r, g, b, 0.34F
            );
            // Soft translucent bounding volume preview
            LevelRenderer.addChainedFilledBoxVertices(
                    poseStack, fillConsumer,
                    x0 + 0.03, y0 + 1.04, z0 + 0.03,
                    x1 - 0.03, y1, z1 - 0.03,
                    r, g, b, 0.14F
            );

            // Outer 3D wireframe
            LevelRenderer.renderLineBox(poseStack, lineConsumer, new AABB(x0, y0, z0, x1, y1, z1), r, g, b, 0.95F);

            // 1x1 block grid lines across top of the ground pad
            PoseStack.Pose pose = poseStack.last();
            float gridY = (float) (y0 + 1.05);
            for (int dx = 0; dx <= sx; dx++) {
                float gx = (float) (x0 + dx);
                lineConsumer.addVertex(pose, gx, gridY, (float) z0).setColor(r, g, b, 0.85F).setNormal(pose, 0.0F, 1.0F, 0.0F);
                lineConsumer.addVertex(pose, gx, gridY, (float) z1).setColor(r, g, b, 0.85F).setNormal(pose, 0.0F, 1.0F, 0.0F);
            }
            for (int dz = 0; dz <= sz; dz++) {
                float gz = (float) (z0 + dz);
                lineConsumer.addVertex(pose, (float) x0, gridY, gz).setColor(r, g, b, 0.85F).setNormal(pose, 0.0F, 1.0F, 0.0F);
                lineConsumer.addVertex(pose, (float) x1, gridY, gz).setColor(r, g, b, 0.85F).setNormal(pose, 0.0F, 1.0F, 0.0F);
            }
        }

        RenderSystem.enableDepthTest();
        bufferSource.endBatch(RenderType.debugFilledBox());
        bufferSource.endBatch(RenderType.lines());

        mvStack.popMatrix();
        RenderSystem.applyModelViewMatrix();
    }
}
