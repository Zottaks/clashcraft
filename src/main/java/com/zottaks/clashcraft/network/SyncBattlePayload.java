package com.zottaks.clashcraft.network;

import com.zottaks.clashcraft.ClashCraftMod;
import com.zottaks.clashcraft.army.TroopType;
import com.zottaks.clashcraft.battle.BattleBuilding;
import com.zottaks.clashcraft.battle.BattlePhase;
import com.zottaks.clashcraft.client.ClientBattleData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;

public record SyncBattlePayload(
        boolean active,
        int battleGeneration,
        BattlePhase phase,
        int enemyNameIndex,
        int enemyThLevel,
        int centerX,
        int groundY,
        int centerZ,
        long phaseEndTick,
        long serverGameTime,
        int totalGoldAvailable,
        int totalElixirAvailable,
        int goldLooted,
        int elixirLooted,
        int destructionPercent,
        int stars,
        boolean townHallDestroyed,
        int nextSearchCost,
        int[] deployedTroops,
        List<BattleBuilding> buildings
) implements CustomPacketPayload {

    public static final Type<SyncBattlePayload> TYPE = new Type<>(ClashCraftMod.id("sync_battle"));

    public static final StreamCodec<FriendlyByteBuf, SyncBattlePayload> STREAM_CODEC = StreamCodec.of(
            SyncBattlePayload::encode,
            SyncBattlePayload::decode
    );

    public static SyncBattlePayload inactive() {
        return new SyncBattlePayload(
                false, 0, BattlePhase.NONE, 0, 1, 0, 63, 0, 0L, 0L,
                0, 0, 0, 0, 0, 0, false, 0, new int[TroopType.values().length], List.of()
        );
    }

    private static void encode(FriendlyByteBuf buf, SyncBattlePayload msg) {
        buf.writeBoolean(msg.active);
        if (!msg.active) return;
        buf.writeVarInt(msg.battleGeneration);
        buf.writeVarInt(msg.phase.ordinal());
        buf.writeVarInt(msg.enemyNameIndex);
        buf.writeVarInt(msg.enemyThLevel);
        buf.writeVarInt(msg.centerX);
        buf.writeVarInt(msg.groundY);
        buf.writeVarInt(msg.centerZ);
        buf.writeVarLong(msg.phaseEndTick);
        buf.writeVarLong(msg.serverGameTime);
        buf.writeVarInt(msg.totalGoldAvailable);
        buf.writeVarInt(msg.totalElixirAvailable);
        buf.writeVarInt(msg.goldLooted);
        buf.writeVarInt(msg.elixirLooted);
        buf.writeVarInt(msg.destructionPercent);
        buf.writeVarInt(msg.stars);
        buf.writeBoolean(msg.townHallDestroyed);
        buf.writeVarInt(msg.nextSearchCost);
        int n = TroopType.values().length;
        for (int i = 0; i < n; i++) {
            buf.writeVarInt(i < msg.deployedTroops.length ? msg.deployedTroops[i] : 0);
        }
        buf.writeVarInt(msg.buildings.size());
        for (BattleBuilding b : msg.buildings) {
            b.writeToBuf(buf);
        }
    }

    private static SyncBattlePayload decode(FriendlyByteBuf buf) {
        boolean active = buf.readBoolean();
        if (!active) return inactive();
        int gen = buf.readVarInt();
        BattlePhase phase = BattlePhase.byOrdinal(buf.readVarInt());
        int nameIdx = buf.readVarInt();
        int thLv = buf.readVarInt();
        int cx = buf.readVarInt();
        int gy = buf.readVarInt();
        int cz = buf.readVarInt();
        long endTick = buf.readVarLong();
        long nowTick = buf.readVarLong();
        int tGold = buf.readVarInt();
        int tElix = buf.readVarInt();
        int gLoot = buf.readVarInt();
        int eLoot = buf.readVarInt();
        int pct = buf.readVarInt();
        int stars = buf.readVarInt();
        boolean thDead = buf.readBoolean();
        int nextCost = buf.readVarInt();
        int n = TroopType.values().length;
        int[] deployed = new int[n];
        for (int i = 0; i < n; i++) {
            deployed[i] = Math.max(0, buf.readVarInt());
        }
        int count = Math.min(256, Math.max(0, buf.readVarInt()));
        List<BattleBuilding> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(BattleBuilding.readFromBuf(buf));
        }
        return new SyncBattlePayload(true, gen, phase, nameIdx, thLv, cx, gy, cz, endTick, nowTick,
                tGold, tElix, gLoot, eLoot, pct, stars, thDead, nextCost, deployed, list);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncBattlePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> ClientBattleData.applySync(payload));
    }
}
