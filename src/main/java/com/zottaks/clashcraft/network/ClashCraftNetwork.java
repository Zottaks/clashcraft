package com.zottaks.clashcraft.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ClashCraftNetwork {

    private ClashCraftNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("4");

        registrar.playToClient(SyncVillagePayload.TYPE, SyncVillagePayload.STREAM_CODEC, SyncVillagePayload::handle);
        registrar.playToClient(ActionFeedbackPayload.TYPE, ActionFeedbackPayload.STREAM_CODEC, ActionFeedbackPayload::handle);

        registrar.playToServer(PlaceBuildingPayload.TYPE, PlaceBuildingPayload.STREAM_CODEC, PlaceBuildingPayload::handle);
        registrar.playToServer(PlaceWallLinePayload.TYPE, PlaceWallLinePayload.STREAM_CODEC, PlaceWallLinePayload::handle);
        registrar.playToServer(UpgradeBuildingPayload.TYPE, UpgradeBuildingPayload.STREAM_CODEC, UpgradeBuildingPayload::handle);
        registrar.playToServer(CollectResourcePayload.TYPE, CollectResourcePayload.STREAM_CODEC, CollectResourcePayload::handle);
        registrar.playToServer(CollectAllPayload.TYPE, CollectAllPayload.STREAM_CODEC, CollectAllPayload::handle);
        registrar.playToServer(DemolishBuildingPayload.TYPE, DemolishBuildingPayload.STREAM_CODEC, DemolishBuildingPayload::handle);
        registrar.playToServer(ClaimAchievementPayload.TYPE, ClaimAchievementPayload.STREAM_CODEC, ClaimAchievementPayload::handle);
        registrar.playToServer(StartRaidPayload.TYPE, StartRaidPayload.STREAM_CODEC, StartRaidPayload::handle);
        registrar.playToServer(RequestSyncPayload.TYPE, RequestSyncPayload.STREAM_CODEC, RequestSyncPayload::handle);
    }
}
