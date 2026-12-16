package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.battle.BattleService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record DeployTroopPayload(TroopType troop, double x, double z) implements CustomPacketPayload {
    public static final Type<DeployTroopPayload> TYPE = new Type<>(ClashCraftMod.id("deploy_troop"));
    public static final StreamCodec<FriendlyByteBuf, DeployTroopPayload> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> {
                buf.writeVarInt(msg.troop.ordinal());
                buf.writeDouble(msg.x);
                buf.writeDouble(msg.z);
            },
            buf -> new DeployTroopPayload(TroopType.byOrdinal(buf.readVarInt()), buf.readDouble(), buf.readDouble())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(DeployTroopPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                BattleService.tryDeployTroop(player, payload.troop(), payload.x(), payload.z());
            }
        });
    }
}
