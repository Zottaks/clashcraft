package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.village.VillageService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record RequestSyncPayload() implements CustomPacketPayload {
    public static final Type<RequestSyncPayload> TYPE = new Type<>(ClashCraftMod.id("request_sync"));
    public static final RequestSyncPayload INSTANCE = new RequestSyncPayload();

    public static final StreamCodec<FriendlyByteBuf, RequestSyncPayload> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
            },
            buf -> INSTANCE
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RequestSyncPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                VillageService.syncPlayer(serverPlayer);
            }
        });
    }
}
