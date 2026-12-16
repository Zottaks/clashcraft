package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.client.ClientVillageData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public record SyncVillagePayload(
        long gold,
        long elixir,
        long emeralds,
        long goldCapacity,
        long elixirCapacity,
        int buildersTotal,
        int buildersBusy,
        long serverGameTime,
        long totalGoldCollected,
        long totalElixirCollected,
        int totalUpgradesCompleted,
        int totalDefenseKills,
        Set<String> claimedAchievements,
        List<BuildingInstance> buildings
) implements CustomPacketPayload {

    public static final Type<SyncVillagePayload> TYPE = new Type<>(ClashCraftMod.id("sync_village"));

    public static final StreamCodec<FriendlyByteBuf, SyncVillagePayload> STREAM_CODEC = StreamCodec.of(
            SyncVillagePayload::encode,
            SyncVillagePayload::decode
    );

    private static void encode(FriendlyByteBuf buf, SyncVillagePayload msg) {
        buf.writeVarLong(msg.gold);
        buf.writeVarLong(msg.elixir);
        buf.writeVarLong(msg.emeralds);
        buf.writeVarLong(msg.goldCapacity);
        buf.writeVarLong(msg.elixirCapacity);
        buf.writeVarInt(msg.buildersTotal);
        buf.writeVarInt(msg.buildersBusy);
        buf.writeVarLong(msg.serverGameTime);
        buf.writeVarLong(msg.totalGoldCollected);
        buf.writeVarLong(msg.totalElixirCollected);
        buf.writeVarInt(msg.totalUpgradesCompleted);
        buf.writeVarInt(msg.totalDefenseKills);
        buf.writeVarInt(msg.claimedAchievements.size());
        for (String id : msg.claimedAchievements) {
            buf.writeUtf(id, 64);
        }
        buf.writeVarInt(msg.buildings.size());
        for (BuildingInstance b : msg.buildings) {
            b.writeToBuf(buf);
        }
    }

    private static SyncVillagePayload decode(FriendlyByteBuf buf) {
        long gold = buf.readVarLong();
        long elixir = buf.readVarLong();
        long emeralds = buf.readVarLong();
        long goldCap = buf.readVarLong();
        long elixirCap = buf.readVarLong();
        int buildersTotal = buf.readVarInt();
        int buildersBusy = buf.readVarInt();
        long serverGameTime = buf.readVarLong();
        long totalGold = buf.readVarLong();
        long totalElixir = buf.readVarLong();
        int totalUpgrades = buf.readVarInt();
        int totalKills = buf.readVarInt();
        int achCount = buf.readVarInt();
        Set<String> claimed = new HashSet<>(Math.min(achCount, 128));
        for (int i = 0; i < achCount; i++) {
            claimed.add(buf.readUtf(64));
        }
        int count = buf.readVarInt();
        List<BuildingInstance> buildings = new ArrayList<>(Math.min(count, 256));
        for (int i = 0; i < count; i++) {
            buildings.add(BuildingInstance.readFromBuf(buf));
        }
        return new SyncVillagePayload(
                gold, elixir, emeralds, goldCap, elixirCap,
                buildersTotal, buildersBusy, serverGameTime,
                totalGold, totalElixir, totalUpgrades, totalKills,
                claimed, buildings
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncVillagePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientVillageData.applySync(payload));
    }
}
