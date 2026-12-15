package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.village.VillageService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CollectAllPayload() implements CustomPacketPayload {
    public static final Type<CollectAllPayload> TYPE = new Type<>(ClashCraftMod.id("collect_all"));
    public static final CollectAllPayload INSTANCE = new CollectAllPayload();

    public static final StreamCodec<FriendlyByteBuf, CollectAllPayload> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
            },
            buf -> INSTANCE
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CollectAllPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                VillageService.tryCollectAll(serverPlayer);
            }
        });
    }
}
