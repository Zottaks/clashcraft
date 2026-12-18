package com.zottaks.clashcraft.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.entity.AlliedTroopEntity;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

public class AlliedTroopRenderer extends HumanoidMobRenderer<AlliedTroopEntity, HumanoidModel<AlliedTroopEntity>> {
    private static final ResourceLocation TEX_BARBARIAN = ClashCraftMod.id("textures/entity/barbarian.png");
    private static final ResourceLocation TEX_ARCHER = ClashCraftMod.id("textures/entity/archer.png");
    private static final ResourceLocation TEX_GOBLIN = ClashCraftMod.id("textures/entity/goblin.png");
    private static final ResourceLocation TEX_GIANT = ClashCraftMod.id("textures/entity/giant.png");
    private static final ResourceLocation TEX_WALL_BREAKER = ClashCraftMod.id("textures/entity/wall_breaker.png");
    private static final ResourceLocation TEX_WIZARD = ClashCraftMod.id("textures/entity/wizard.png");
    private static final ResourceLocation TEX_BARBARIAN_KING = ClashCraftMod.id("textures/entity/barbarian_king.png");
    private static final ResourceLocation TEX_ARCHER_QUEEN = ClashCraftMod.id("textures/entity/archer_queen.png");
    private final BalloonTroopRenderer balloonRenderer;

    public AlliedTroopRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.48F);
        this.balloonRenderer = new BalloonTroopRenderer(context);
        this.addLayer(new HumanoidArmorLayer<>(this,
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)),
                context.getModelManager()));
        this.addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override
    protected void scale(AlliedTroopEntity entity, PoseStack poseStack, float partialTickTime) {
        float s = entity.getTroopType().getVisualScale();
        this.shadowRadius = 0.48F * s;
        if (s != 1.0F) {
            poseStack.scale(s, s, s);
        }
    }

    @Override
    public void render(AlliedTroopEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource buffer, int packedLight) {
        if (entity.getTroopType().isAirUnit()) {
            balloonRenderer.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
            return;
        }
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(AlliedTroopEntity entity) {
        TroopType t = entity.getTroopType();
        return switch (t) {
            case BARBARIAN -> TEX_BARBARIAN;
            case ARCHER -> TEX_ARCHER;
            case GOBLIN -> TEX_GOBLIN;
            case GIANT -> TEX_GIANT;
            case WALL_BREAKER -> TEX_WALL_BREAKER;
            case WIZARD -> TEX_WIZARD;
            case BALLOON -> TEX_WIZARD;
            case BARBARIAN_KING -> TEX_BARBARIAN_KING;
            case ARCHER_QUEEN -> TEX_ARCHER_QUEEN;
        };
    }
}
