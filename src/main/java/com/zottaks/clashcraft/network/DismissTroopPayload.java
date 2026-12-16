package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.village.ArmyService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DismissTroopPayload(TroopType troop) implements CustomPacketPayload {
    public static final Type<DismissTroopPayload> TYPE = new Type<>(ClashCraftMod.id("dismiss_troop"));
    public static final StreamCodec<FriendlyByteBuf, DismissTroopPayload> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> buf.writeVarInt(msg.troop.ordinal()),
            buf -> new DismissTroopPayload(TroopType.byOrdinal(buf.readVarInt()))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DismissTroopPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                ArmyService.tryDismissTroop(player, payload.troop());
            }
        });
    }
}
