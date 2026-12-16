package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.battle.BattleService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record EndBattlePayload() implements CustomPacketPayload {
    public static final EndBattlePayload INSTANCE = new EndBattlePayload();
    public static final Type<EndBattlePayload> TYPE = new Type<>(ClashCraftMod.id("end_battle"));
    public static final StreamCodec<FriendlyByteBuf, EndBattlePayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(EndBattlePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                BattleService.tryEndBattle(player);
            }
        });
    }
}
