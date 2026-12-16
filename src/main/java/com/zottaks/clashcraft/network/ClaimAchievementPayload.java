package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.village.VillageService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ClaimAchievementPayload(String achievementId) implements CustomPacketPayload {
    public static final Type<ClaimAchievementPayload> TYPE = new Type<>(ClashCraftMod.id("claim_achievement"));

    public static final StreamCodec<FriendlyByteBuf, ClaimAchievementPayload> STREAM_CODEC = StreamCodec.of(
            (buf, msg) -> buf.writeUtf(msg.achievementId, 64),
            buf -> new ClaimAchievementPayload(buf.readUtf(64))
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ClaimAchievementPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                VillageService.tryClaimAchievement(player, payload.achievementId());
            }
        });
    }
}
