package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.battle.BattleService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record FindBattlePayload() implements CustomPacketPayload {
    public static final FindBattlePayload INSTANCE = new FindBattlePayload();
    public static final Type<FindBattlePayload> TYPE = new Type<>(ClashCraftMod.id("find_battle"));
    public static final StreamCodec<FriendlyByteBuf, FindBattlePayload> STREAM_CODEC =
            StreamCodec.unit(INSTANCE);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(FindBattlePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                BattleService.tryFindBattle(player);
            }
        });
    }
}
