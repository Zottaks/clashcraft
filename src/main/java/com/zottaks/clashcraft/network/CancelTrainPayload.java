package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.village.ArmyService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record CancelTrainPayload(TroopType troop) implements CustomPacketPayload {
    public static final Type<CancelTrainPayload> TYPE = new Type<>(ClashCraftMod.id("cancel_train"));
    public static final StreamCodec<FriendlyByteBuf, CancelTrainPayload> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> buf.writeVarInt(msg.troop.ordinal()),
            buf -> new CancelTrainPayload(TroopType.byOrdinal(buf.readVarInt()))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(CancelTrainPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                ArmyService.tryCancelTrain(player, payload.troop());
            }
        });
    }
}
