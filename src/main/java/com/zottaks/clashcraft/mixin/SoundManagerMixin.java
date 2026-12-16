package com.zottaks.clashcraft.mixin;

import com.zottaks.clashcraft.client.RtsCameraController;
import net.minecraft.client.Camera;
import net.minecraft.client.sounds.SoundManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Places the OpenAL audio listener near the RTS ground focus instead of the pulled-back
 * orthographic camera (54-100 blocks away), so world sounds stay audible while in RTS mode.
 */
@Mixin(SoundManager.class)
public class SoundManagerMixin {

    @ModifyVariable(
            method = "updateSource(Lnet/minecraft/client/Camera;)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private Camera clashcraft$useRtsAudioCamera(Camera original) {
        if (RtsCameraController.isEnabled()) {
            return RtsCameraController.getAudioListenerCamera(original);
        }
        return original;
    }
}
