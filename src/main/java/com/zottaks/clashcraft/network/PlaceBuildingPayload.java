package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.village.VillageService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PlaceBuildingPayload(
        int typeOrdinal,
        BlockPos origin
) implements CustomPacketPayload {

    public static final Type<PlaceBuildingPayload> TYPE = new Type<>(ClashCraftMod.id("place_building"));

    public static final StreamCodec<FriendlyByteBuf, PlaceBuildingPayload> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                buf.writeVarInt(msg.typeOrdinal);
                buf.writeBlockPos(msg.origin);
            },
            buf -> new PlaceBuildingPayload(buf.readVarInt(), buf.readBlockPos())
    );

    public PlaceBuildingPayload(BuildingType type, BlockPos origin) {
        this(type.ordinal(), origin);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PlaceBuildingPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                BuildingType type = BuildingType.byOrdinal(payload.typeOrdinal);
                VillageService.tryPlaceBuilding(serverPlayer, type, payload.origin);
            }
        });
    }
}
