package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.village.VillageService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record RotateBuildingPayload(UUID buildingId, int rotation) implements CustomPacketPayload {
    public static final Type<RotateBuildingPayload> TYPE = new Type<>(ClashCraftMod.id("rotate_building"));
    public static final StreamCodec<FriendlyByteBuf, RotateBuildingPayload> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                buf.writeUUID(msg.buildingId);
                buf.writeVarInt(msg.rotation);
            },
            buf -> new RotateBuildingPayload(buf.readUUID(), buf.readVarInt())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RotateBuildingPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                VillageService.rotateBuilding(player, payload.buildingId(), payload.rotation());
            }
        });
    }
}
