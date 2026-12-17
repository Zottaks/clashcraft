package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.army.TroopType;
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
        String homeDimensionId,
        long gold,
        long elixir,
        long darkElixir,
        long emeralds,
        long goldCapacity,
        long elixirCapacity,
        long darkElixirCapacity,
        int buildersTotal,
        int buildersBusy,
        long serverGameTime,
        long totalGoldCollected,
        long totalElixirCollected,
        int totalUpgradesCompleted,
        int totalDefenseKills,
        int totalTroopsTrained,
        int totalBattlesWon,
        int totalBattleStars,
        Set<String> claimedAchievements,
        List<BuildingInstance> buildings,
        int[] armyCounts,
        int[] troopLevels,
        List<TroopType> trainingQueue,
        long trainingStartTick,
        long trainingEndTick,
        int researchTroopOrdinal,
        long researchStartTick,
        long researchEndTick,
        String baseSkinId,
        Set<String> unlockedBaseSkinIds
) implements CustomPacketPayload {

    public static final Type<SyncVillagePayload> TYPE = new Type<>(ClashCraftMod.id("sync_village"));

    public static final StreamCodec<FriendlyByteBuf, SyncVillagePayload> STREAM_CODEC = StreamCodec.of(
            SyncVillagePayload::encode,
            SyncVillagePayload::decode
    );

    private static void encode(FriendlyByteBuf buf, SyncVillagePayload msg) {
        buf.writeUtf(msg.homeDimensionId != null ? msg.homeDimensionId : "minecraft:overworld", 128);
        buf.writeVarLong(msg.gold);
        buf.writeVarLong(msg.elixir);
        buf.writeVarLong(msg.darkElixir);
        buf.writeVarLong(msg.emeralds);
        buf.writeVarLong(msg.goldCapacity);
        buf.writeVarLong(msg.elixirCapacity);
        buf.writeVarLong(msg.darkElixirCapacity);
        buf.writeVarInt(msg.buildersTotal);
        buf.writeVarInt(msg.buildersBusy);
        buf.writeVarLong(msg.serverGameTime);
        buf.writeVarLong(msg.totalGoldCollected);
        buf.writeVarLong(msg.totalElixirCollected);
        buf.writeVarInt(msg.totalUpgradesCompleted);
        buf.writeVarInt(msg.totalDefenseKills);
        buf.writeVarInt(msg.totalTroopsTrained);
        buf.writeVarInt(msg.totalBattlesWon);
        buf.writeVarInt(msg.totalBattleStars);
        buf.writeVarInt(msg.claimedAchievements.size());
        for (String id : msg.claimedAchievements) {
            buf.writeUtf(id, 64);
        }
        buf.writeVarInt(msg.buildings.size());
        for (BuildingInstance b : msg.buildings) {
            b.writeToBuf(buf);
        }
        int troopLen = TroopType.values().length;
        for (int i = 0; i < troopLen; i++) {
            buf.writeVarInt(i < msg.armyCounts.length ? msg.armyCounts[i] : 0);
            buf.writeVarInt(i < msg.troopLevels.length ? msg.troopLevels[i] : 1);
        }
        buf.writeVarInt(msg.trainingQueue.size());
        for (TroopType t : msg.trainingQueue) {
            buf.writeVarInt(t.ordinal());
        }
        buf.writeVarLong(msg.trainingStartTick);
        buf.writeVarLong(msg.trainingEndTick);
        buf.writeVarInt(msg.researchTroopOrdinal);
        buf.writeVarLong(msg.researchStartTick);
        buf.writeVarLong(msg.researchEndTick);
        buf.writeUtf(msg.baseSkinId, 32);
        buf.writeVarInt(msg.unlockedBaseSkinIds.size());
        for (String id : msg.unlockedBaseSkinIds) buf.writeUtf(id, 32);
    }

    private static SyncVillagePayload decode(FriendlyByteBuf buf) {
        String homeDim = buf.readUtf(128);
        long gold = buf.readVarLong();
        long elixir = buf.readVarLong();
        long darkElixir = buf.readVarLong();
        long emeralds = buf.readVarLong();
        long goldCap = buf.readVarLong();
        long elixirCap = buf.readVarLong();
        long darkElixirCap = buf.readVarLong();
        int buildersTotal = buf.readVarInt();
        int buildersBusy = buf.readVarInt();
        long serverGameTime = buf.readVarLong();
        long totalGold = buf.readVarLong();
        long totalElixir = buf.readVarLong();
        int totalUpgrades = buf.readVarInt();
        int totalKills = buf.readVarInt();
        int totalTrained = buf.readVarInt();
        int totalWins = buf.readVarInt();
        int totalStars = buf.readVarInt();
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
        int troopLen = TroopType.values().length;
        int[] armyCounts = new int[troopLen];
        int[] troopLevels = new int[troopLen];
        for (int i = 0; i < troopLen; i++) {
            armyCounts[i] = Math.max(0, buf.readVarInt());
            troopLevels[i] = Math.max(1, buf.readVarInt());
        }
        int qLen = Math.min(256, Math.max(0, buf.readVarInt()));
        List<TroopType> queue = new ArrayList<>(qLen);
        for (int i = 0; i < qLen; i++) {
            TroopType t = TroopType.byOrdinal(buf.readVarInt());
            if (t != null) queue.add(t);
        }
        long trainStart = buf.readVarLong();
        long trainEnd = buf.readVarLong();
        int researchOrd = buf.readVarInt();
        long resStart = buf.readVarLong();
        long resEnd = buf.readVarLong();
        String baseSkinId = buf.readUtf(32);
        int skinCount = Math.min(16, Math.max(0, buf.readVarInt()));
        Set<String> unlockedBaseSkinIds = new HashSet<>();
        for (int i = 0; i < skinCount; i++) unlockedBaseSkinIds.add(buf.readUtf(32));

        return new SyncVillagePayload(
                homeDim,
                gold, elixir, darkElixir, emeralds, goldCap, elixirCap, darkElixirCap,
                buildersTotal, buildersBusy, serverGameTime,
                totalGold, totalElixir, totalUpgrades, totalKills, totalTrained,
                totalWins, totalStars,
                claimed, buildings,
                armyCounts, troopLevels, queue, trainStart, trainEnd,
                researchOrd, resStart, resEnd, baseSkinId, unlockedBaseSkinIds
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
