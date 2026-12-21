package com.zottaks.clashcraft.client;

import com.zottaks.clashcraft.building.BuildingBuilder;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

public final class RtsRaycast {

    public record Ray(Vec3 start, Vec3 end) {
    }

    private RtsRaycast() {
    }

    public static Ray screenToWorldRay(double guiMouseX, double guiMouseY, int guiWidth, int guiHeight) {
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.getMainCamera();

        double w = Math.max(1.0, guiWidth);
        double h = Math.max(1.0, guiHeight);
        double ndcX = (2.0 * guiMouseX / w) - 1.0;
        double ndcY = 1.0 - (2.0 * guiMouseY / h);

        double halfH = RtsCameraController.getCurrentZoom();
        double halfW = halfH * (w / h);

        Vec3 camPos = camera.getPosition();
        Vec3 look = new Vec3(camera.getLookVector()).normalize();
        Vec3 up = new Vec3(camera.getUpVector()).normalize();
        Vec3 right = look.cross(up).normalize();
        Vec3 orthoUp = right.cross(look).normalize();

        Vec3 planePoint = camPos
                .add(right.scale(ndcX * halfW))
                .add(orthoUp.scale(ndcY * halfH));

        Vec3 start = planePoint.subtract(look.scale(600.0));
        Vec3 end = planePoint.add(look.scale(1000.0));
        return new Ray(start, end);
    }

    public static BuildingInstance pickBuilding(Ray ray, List<BuildingInstance> buildings) {
        BuildingInstance closest = null;
        double bestDistSqr = Double.MAX_VALUE;
        for (BuildingInstance b : buildings) {
            AABB box = b.getBoundingBox().inflate(0.08);
            Optional<Vec3> hit = box.clip(ray.start(), ray.end());
            if (hit.isPresent()) {
                double distSqr = hit.get().distanceToSqr(ray.start());
                if (distSqr < bestDistSqr) {
                    bestDistSqr = distSqr;
                    closest = b;
                }
            }
        }
        return closest;
    }

    public static BlockPos pickGroundForBuilding(Ray ray, BuildingType type) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            return null;
        }
        BlockHitResult hit = level.clip(new ClipContext(
                ray.start(),
                ray.end(),
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                mc.player
        ));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        BlockPos hitPos = hit.getBlockPos();
        if (type.isWall() && hit.getDirection().getAxis().isHorizontal()
                && ClientVillageData.overlapsAny(hitPos, type)) {
            hitPos = hitPos.relative(hit.getDirection());
        }
        // Inside the village the floor is leveled to the Town Hall's base Y. A ray can hit
        // the top of a building while dragging it, so using hitPos.Y here would make the
        // destination float above the ground (and let it visually stack on another building).
        BuildingInstance townHall = ClientVillageData.getTownHall();
        int groundY;
        if (townHall != null && ClientVillageData.isInsideBorder(hitPos, type)) {
            groundY = townHall.getOrigin().getY();
        } else {
            groundY = BuildingBuilder.findGroundY(level, hitPos.getX(), hitPos.getY(), hitPos.getZ());
            if (groundY == Integer.MIN_VALUE) {
                groundY = hitPos.getY();
            }
        }
        int originX = hitPos.getX() - type.getSizeX() / 2;
        int originZ = hitPos.getZ() - type.getSizeZ() / 2;
        return new BlockPos(originX, groundY, originZ);
    }

    /**
     * Picks the raw ground tile under the cursor for starting/extending straight-line wall drags
     * without shifting sideways off an existing wall corner.
     */
    public static BlockPos pickTileForWallLine(Ray ray) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.player == null) {
            return null;
        }
        BlockHitResult hit = level.clip(new ClipContext(
                ray.start(),
                ray.end(),
                ClipContext.Block.OUTLINE,
                ClipContext.Fluid.NONE,
                mc.player
        ));
        if (hit.getType() != HitResult.Type.BLOCK) {
            return null;
        }
        BlockPos hitPos = hit.getBlockPos();
        BuildingInstance th = ClientVillageData.getTownHall();
        int hintY = th != null ? th.getOrigin().getY() : hitPos.getY();
        int groundY;
        if (th != null && ClientVillageData.isInsideBorder(hitPos, BuildingType.WALL)) {
            groundY = hintY;
        } else {
            groundY = BuildingBuilder.findGroundY(level, hitPos.getX(), hintY, hitPos.getZ());
            if (groundY == Integer.MIN_VALUE) {
                groundY = hintY;
            }
        }
        return new BlockPos(hitPos.getX(), groundY, hitPos.getZ());
    }

    /**
     * Exact ground intersection point (world X/Z) on the enemy battle arena plane for troop deployment.
     */
    public static Vec3 pickBattleGround(double guiMouseX, double guiMouseY, int guiWidth, int guiHeight, int groundY) {
        Ray ray = screenToWorldRay(guiMouseX, guiMouseY, guiWidth, guiHeight);
        Vec3 dir = ray.end().subtract(ray.start());
        if (Math.abs(dir.y) < 1.0e-5) {
            return null;
        }
        double planeY = groundY + 1.0;
        double t = (planeY - ray.start().y) / dir.y;
        if (t < 0.0 || t > 1.0) {
            return null;
        }
        return ray.start().add(dir.scale(t));
    }

    public static double[] projectToGui(Vec3 worldPos, int guiWidth, int guiHeight) {
        Minecraft mc = Minecraft.getInstance();
        Camera camera = mc.gameRenderer.getMainCamera();

        double w = Math.max(1.0, guiWidth);
        double h = Math.max(1.0, guiHeight);
        double halfH = RtsCameraController.getCurrentZoom();
        double halfW = halfH * (w / h);

        Vec3 camPos = camera.getPosition();
        Vec3 look = new Vec3(camera.getLookVector()).normalize();
        Vec3 up = new Vec3(camera.getUpVector()).normalize();
        Vec3 right = look.cross(up).normalize();
        Vec3 orthoUp = right.cross(look).normalize();

        Vec3 rel = worldPos.subtract(camPos);
        double depth = rel.dot(look);
        if (depth < RtsCameraController.ORTHO_NEAR + 50.0 || depth > RtsCameraController.ORTHO_FAR - 50.0) {
            return null;
        }
        double ndcX = rel.dot(right) / halfW;
        double ndcY = rel.dot(orthoUp) / halfH;
        if (Math.abs(ndcX) > 1.15 || Math.abs(ndcY) > 1.15) {
            return null;
        }
        double guiX = (ndcX * 0.5 + 0.5) * w;
        double guiY = (0.5 - ndcY * 0.5) * h;
        return new double[]{guiX, guiY};
    }
}
