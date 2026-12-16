package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.village.ArmyService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TrainTroopPayload(TroopType troop) implements CustomPacketPayload {
    public static final Type<TrainTroopPayload> TYPE = new Type<>(ClashCraftMod.id("train_troop"));
    public static final StreamCodec<FriendlyByteBuf, TrainTroopPayload> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> buf.writeVarInt(msg.troop.ordinal()),
            buf -> new TrainTroopPayload(TroopType.byOrdinal(buf.readVarInt()))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(TrainTroopPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                ArmyService.tryTrainTroop(player, payload.troop());
            }
        });
    }
}
