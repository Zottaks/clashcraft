package com.zottaks.clashcraft.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.zottaks.clashcraft.client.RtsCameraController;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameRenderer.class)
public class GameRendererMixin {

    @Inject(method = "getProjectionMatrix(D)Lorg/joml/Matrix4f;", at = @At("HEAD"), cancellable = true)
    private void clashcraft$applyOrthoProjection(double fov, CallbackInfoReturnable<Matrix4f> cir) {
        if (RtsCameraController.isEnabled()) {
            cir.setReturnValue(RtsCameraController.createOrthoProjectionMatrix());
        }
    }

    @Inject(method = "bobView(Lcom/mojang/blaze3d/vertex/PoseStack;F)V", at = @At("HEAD"), cancellable = true)
    private void clashcraft$disableViewBobbing(PoseStack poseStack, float partialTicks, CallbackInfo ci) {
        if (RtsCameraController.isEnabled()) {
            ci.cancel();
        }
    }
}
