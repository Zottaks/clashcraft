package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.client.ClientVillageData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

public record ActionFeedbackPayload(
        String translationKey,
        List<String> args,
        boolean isError
) implements CustomPacketPayload {

    public static final Type<ActionFeedbackPayload> TYPE = new Type<>(ClashCraftMod.id("action_feedback"));

    public static final StreamCodec<FriendlyByteBuf, ActionFeedbackPayload> STREAM_CODEC = StreamCodec.of(
            ActionFeedbackPayload::encode,
            ActionFeedbackPayload::decode
    );

    private static void encode(FriendlyByteBuf buf, ActionFeedbackPayload msg) {
        buf.writeUtf(msg.translationKey, 128);
        buf.writeVarInt(msg.args.size());
        for (String arg : msg.args) {
            buf.writeUtf(arg, 128);
        }
        buf.writeBoolean(msg.isError);
    }

    private static ActionFeedbackPayload decode(FriendlyByteBuf buf) {
        String key = buf.readUtf(128);
        int size = buf.readVarInt();
        List<String> args = new ArrayList<>(Math.min(size, 16));
        for (int i = 0; i < size; i++) {
            args.add(buf.readUtf(128));
        }
        boolean isError = buf.readBoolean();
        return new ActionFeedbackPayload(key, args, isError);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(ActionFeedbackPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientVillageData.pushFeedback(payload.translationKey, payload.args, payload.isError));
    }
}
