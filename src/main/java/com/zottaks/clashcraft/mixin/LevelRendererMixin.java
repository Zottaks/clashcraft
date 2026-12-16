package com.zottaks.clashcraft.mixin;

import com.zottaks.clashcraft.client.RtsCameraController;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Bypasses vanilla's 32-block particle spawn distance cutoff measured from the pulled-back
 * orthographic camera while RTS mode is active.
 */
@Mixin(LevelRenderer.class)
public class LevelRendererMixin {

    @ModifyVariable(
            method = "addParticleInternal(Lnet/minecraft/core/particles/ParticleOptions;ZZDDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"),
            ordinal = 0,
            argsOnly = true
    )
    private boolean clashcraft$allowRtsParticles(boolean force) {
        return force || RtsCameraController.isEnabled();
    }
}
