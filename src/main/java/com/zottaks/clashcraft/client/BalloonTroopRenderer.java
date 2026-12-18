package com.zottaks.clashcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zottaks.clashcraft.entity.AlliedTroopEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public final class BalloonTroopRenderer extends MobRenderer<AlliedTroopEntity, BalloonTroopModel> {
    public BalloonTroopRenderer(EntityRendererProvider.Context context) {
        super(context, new BalloonTroopModel(context.bakeLayer(BalloonTroopModel.LAYER)), 0.45F);
    }

    @Override
    protected void scale(AlliedTroopEntity entity, PoseStack poseStack, float partialTickTime) {
        float scale = entity.getTroopType().getVisualScale() / 1.10F;
        poseStack.scale(scale, scale, scale);
        this.shadowRadius = 0.55F * scale;
    }

    @Override
    public ResourceLocation getTextureLocation(AlliedTroopEntity entity) {
        return BalloonTroopModel.TEXTURE;
    }
}
