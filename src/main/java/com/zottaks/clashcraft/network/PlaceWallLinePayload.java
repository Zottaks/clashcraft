package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.village.VillageService;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.VarInt;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

/**
 * Places a Clash of Clans-style straight horizontal or vertical line of walls in a single request.
 */
public record PlaceWallLinePayload(List<BlockPos> positions) implements CustomPacketPayload {
    public static final int MAX_WALLS_PER_LINE = 100;
    public static final Type<PlaceWallLinePayload> TYPE =
            new Type<>(ClashCraftMod.id("place_wall_line"));

    public static final StreamCodec<ByteBuf, PlaceWallLinePayload> STREAM_CODEC = new StreamCodec<>() {
        @Override
        public PlaceWallLinePayload decode(ByteBuf buf) {
            int count = Math.min(MAX_WALLS_PER_LINE, Math.max(0, VarInt.read(buf)));
            List<BlockPos> list = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                list.add(BlockPos.STREAM_CODEC.decode(buf));
            }
            return new PlaceWallLinePayload(list);
        }

        @Override
        public void encode(ByteBuf buf, PlaceWallLinePayload payload) {
            List<BlockPos> list = payload.positions();
            int count = Math.min(MAX_WALLS_PER_LINE, list.size());
            VarInt.write(buf, count);
            for (int i = 0; i < count; i++) {
                BlockPos.STREAM_CODEC.encode(buf, list.get(i));
            }
        }
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(PlaceWallLinePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                VillageService.tryPlaceWallLine(player, payload.positions());
            }
        });
    }
}
