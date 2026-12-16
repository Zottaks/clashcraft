package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.battle.BattleService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ReturnHomePayload() implements CustomPacketPayload {
    public static final ReturnHomePayload INSTANCE = new ReturnHomePayload();
    public static final Type<ReturnHomePayload> TYPE = new Type<>(ClashCraftMod.id("return_home"));
    public static final StreamCodec<FriendlyByteBuf, ReturnHomePayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ReturnHomePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                BattleService.tryReturnHome(player);
            }
        });
    }
}
