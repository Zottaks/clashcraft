package com.zottaks.clashcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zottaks.clashcraft.entity.ClashTroopEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

public class ClashTroopRenderer<T extends ClashTroopEntity> extends HumanoidMobRenderer<T, HumanoidModel<T>> {
    private final ResourceLocation texture;
    private final float visualScale;

    public ClashTroopRenderer(EntityRendererProvider.Context context, ResourceLocation texture, float shadowRadius, float visualScale) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), shadowRadius);
        this.texture = texture;
        this.visualScale = visualScale;
    }

    @Override
    protected void scale(T entity, PoseStack poseStack, float partialTickTime) {
        if (visualScale != 1.0F) {
            poseStack.scale(visualScale, visualScale, visualScale);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return texture;
    }
}
