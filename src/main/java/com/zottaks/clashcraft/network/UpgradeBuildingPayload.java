package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.village.VillageService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.UUID;

public record UpgradeBuildingPayload(UUID buildingId) implements CustomPacketPayload {
    public static final Type<UpgradeBuildingPayload> TYPE = new Type<>(ClashCraftMod.id("upgrade_building"));

    public static final StreamCodec<FriendlyByteBuf, UpgradeBuildingPayload> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> buf.writeUUID(msg.buildingId),
            buf -> new UpgradeBuildingPayload(buf.readUUID())
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UpgradeBuildingPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                VillageService.tryUpgradeBuilding(serverPlayer, payload.buildingId);
            }
        });
    }
}
