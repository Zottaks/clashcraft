package com.zottaks.clashcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.entity.AlliedTroopEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

/** Crimson hot-air balloon with gold seams, rope rigging, and a woven basket. */
public final class BalloonTroopModel extends EntityModel<AlliedTroopEntity> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(
            ClashCraftMod.id("balloon_troop"), "main");
    public static final ResourceLocation TEXTURE = ClashCraftMod.id("textures/entity/balloon.png");

    private final ModelPart root;

    public BalloonTroopModel(ModelPart root) {
        this.root = root;
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("canopy_crown", CubeListBuilder.create().texOffs(0, 42)
                        .addBox(-4.0F, -27.0F, -4.0F, 8.0F, 4.0F, 8.0F),
                PartPose.ZERO);
        root.addOrReplaceChild("canopy_upper", CubeListBuilder.create().texOffs(64, 0)
                        .addBox(-6.0F, -24.0F, -6.0F, 12.0F, 7.0F, 12.0F),
                PartPose.ZERO);
        root.addOrReplaceChild("canopy_mid", CubeListBuilder.create().texOffs(0, 0)
                        .addBox(-8.0F, -18.0F, -8.0F, 16.0F, 9.0F, 16.0F),
                PartPose.ZERO);
        root.addOrReplaceChild("canopy_lower", CubeListBuilder.create().texOffs(64, 32)
                        .addBox(-6.0F, -10.0F, -6.0F, 12.0F, 6.0F, 12.0F),
                PartPose.ZERO);
        root.addOrReplaceChild("canopy_neck", CubeListBuilder.create().texOffs(32, 42)
                        .addBox(-4.0F, -5.0F, -4.0F, 8.0F, 4.0F, 8.0F),
                PartPose.ZERO);
        root.addOrReplaceChild("rope_left_front", CubeListBuilder.create().texOffs(120, 48)
                        .addBox(-6.0F, -7.0F, -6.0F, 1.0F, 7.0F, 1.0F), PartPose.ZERO);
        root.addOrReplaceChild("rope_right_front", CubeListBuilder.create().texOffs(120, 48)
                        .addBox(5.0F, -7.0F, -6.0F, 1.0F, 7.0F, 1.0F), PartPose.ZERO);
        root.addOrReplaceChild("rope_left_back", CubeListBuilder.create().texOffs(120, 48)
                        .addBox(-6.0F, -7.0F, 5.0F, 1.0F, 7.0F, 1.0F), PartPose.ZERO);
        root.addOrReplaceChild("rope_right_back", CubeListBuilder.create().texOffs(120, 48)
                        .addBox(5.0F, -7.0F, 5.0F, 1.0F, 7.0F, 1.0F), PartPose.ZERO);
        root.addOrReplaceChild("basket", CubeListBuilder.create().texOffs(96, 48)
                        .addBox(-3.0F, -1.0F, -3.0F, 6.0F, 4.0F, 6.0F),
                PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(AlliedTroopEntity entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        float bob = (float) Math.sin(ageInTicks * 0.045F) * 0.22F;
        root.y = bob;
        root.xRot = 0.0F;
        root.yRot = netHeadYaw * ((float) Math.PI / 180.0F) * 0.15F;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer vertexConsumer,
                               int packedLight, int packedOverlay, int color) {
        root.render(poseStack, vertexConsumer, packedLight, packedOverlay, color);
    }
}
