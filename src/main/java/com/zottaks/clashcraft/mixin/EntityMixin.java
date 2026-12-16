package com.zottaks.clashcraft.mixin;

import com.zottaks.clashcraft.client.RtsCameraController;
import com.zottaks.clashcraft.village.VillageTerritory;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Prevents mobs across the village (or enemy battle arena) from being culled by vanilla's
 * 64-block view-distance check while viewing from the pulled-back orthographic RTS camera
 * (which sits 54–100+ blocks away from the ground focus).
 */
@Mixin(Entity.class)
public abstract class EntityMixin {
    private static final double MAX_RTS_ENTITY_RENDER_SQR = 384.0 * 384.0;
    private static final double VILLAGE_RENDER_HALF = VillageTerritory.BORDER_HALF + 28.0;

    @Shadow
    public abstract double getX();

    @Shadow
    public abstract double getZ();

    @Inject(
            method = "shouldRenderAtSqrDistance(D)Z",
            at = @At("HEAD"),
            cancellable = true
    )
    private void clashcraft$keepVillageEntitiesVisible(double distance, CallbackInfoReturnable<Boolean> cir) {
        if (!RtsCameraController.isEnabled() || distance >= MAX_RTS_ENTITY_RENDER_SQR) {
            return;
        }
        Vec3 anchor = RtsCameraController.getActiveTownHallAnchor();
        if (anchor != null
                && Math.abs(this.getX() - anchor.x) <= VILLAGE_RENDER_HALF
                && Math.abs(this.getZ() - anchor.z) <= VILLAGE_RENDER_HALF) {
            cir.setReturnValue(true);
        }
    }
}
