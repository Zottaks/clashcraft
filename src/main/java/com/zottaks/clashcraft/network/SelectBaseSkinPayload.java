package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.village.VillageService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record SelectBaseSkinPayload(String skinId) implements CustomPacketPayload {
    public static final Type<SelectBaseSkinPayload> TYPE = new Type<>(ClashCraftMod.id("select_base_skin"));
    public static final StreamCodec<FriendlyByteBuf, SelectBaseSkinPayload> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> buf.writeUtf(msg.skinId, 32),
            buf -> new SelectBaseSkinPayload(buf.readUtf(32))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SelectBaseSkinPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                VillageService.selectBaseSkin(player, payload.skinId());
            }
        });
    }
}
