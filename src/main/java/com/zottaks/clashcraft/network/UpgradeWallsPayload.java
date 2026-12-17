package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.village.VillageService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Upgrades multiple selected Wall segments in a single atomic transaction (Clash of Clans "Select Row" style).
 */
public record UpgradeWallsPayload(List<UUID> wallIds) implements CustomPacketPayload {
    public static final int MAX_WALLS_PER_BATCH = 100;
    public static final Type<UpgradeWallsPayload> TYPE =
            new Type<>(ClashCraftMod.id("upgrade_walls"));

    public static final StreamCodec<FriendlyByteBuf, UpgradeWallsPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                List<UUID> list = payload.wallIds();
                int count = Math.min(MAX_WALLS_PER_BATCH, list.size());
                buf.writeVarInt(count);
                for (int i = 0; i < count; i++) {
                    buf.writeUUID(list.get(i));
                }
            },
            buf -> {
                int count = Math.min(MAX_WALLS_PER_BATCH, Math.max(0, buf.readVarInt()));
                List<UUID> list = new ArrayList<>(count);
                for (int i = 0; i < count; i++) {
                    list.add(buf.readUUID());
                }
                return new UpgradeWallsPayload(list);
            }
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UpgradeWallsPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                VillageService.tryUpgradeWalls(player, payload.wallIds());
            }
        });
    }
}
