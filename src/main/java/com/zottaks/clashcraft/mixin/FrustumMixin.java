package com.zottaks.clashcraft.mixin;

import com.zottaks.clashcraft.client.RtsCameraController;
import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Frustum.class)
public class FrustumMixin {

    /**
     * Vanilla's offsetToFullyIncludeCameraCube steps the frustum backwards until the camera cube fits
     * inside the perspective cone. With parallel orthographic planes, that loop can stall indefinitely.
     */
    @Inject(
            method = "offsetToFullyIncludeCameraCube(I)Lnet/minecraft/client/renderer/culling/Frustum;",
            at = @At("HEAD"),
            cancellable = true
    )
    private void clashcraft$skipOrthoFrustumOffset(int offset, CallbackInfoReturnable<Frustum> cir) {
        if (RtsCameraController.isEnabled()) {
            cir.setReturnValue((Frustum) (Object) this);
        }
    }
}
