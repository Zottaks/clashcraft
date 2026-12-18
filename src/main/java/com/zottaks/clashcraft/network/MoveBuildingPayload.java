package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.village.VillageService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record MoveBuildingPayload(UUID buildingId, BlockPos origin) implements CustomPacketPayload {
    public static final Type<MoveBuildingPayload> TYPE = new Type<>(ClashCraftMod.id("move_building"));
    public static final StreamCodec<FriendlyByteBuf, MoveBuildingPayload> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                buf.writeUUID(msg.buildingId);
                buf.writeBlockPos(msg.origin);
            },
            buf -> new MoveBuildingPayload(buf.readUUID(), buf.readBlockPos())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(MoveBuildingPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                VillageService.tryMoveBuilding(player, payload.buildingId(), payload.origin());
            }
        });
    }
}
