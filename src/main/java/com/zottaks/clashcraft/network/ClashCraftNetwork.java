package com.zottaks.clashcraft.network;

import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ClashCraftNetwork {

    private ClashCraftNetwork() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("10");

        registrar.playToClient(SyncVillagePayload.TYPE, SyncVillagePayload.STREAM_CODEC, SyncVillagePayload::handle);
        registrar.playToClient(SyncBattlePayload.TYPE, SyncBattlePayload.STREAM_CODEC, SyncBattlePayload::handle);
        registrar.playToClient(ActionFeedbackPayload.TYPE, ActionFeedbackPayload.STREAM_CODEC, ActionFeedbackPayload::handle);

        registrar.playToServer(PlaceBuildingPayload.TYPE, PlaceBuildingPayload.STREAM_CODEC, PlaceBuildingPayload::handle);
        registrar.playToServer(PlaceWallLinePayload.TYPE, PlaceWallLinePayload.STREAM_CODEC, PlaceWallLinePayload::handle);
        registrar.playToServer(UpgradeBuildingPayload.TYPE, UpgradeBuildingPayload.STREAM_CODEC, UpgradeBuildingPayload::handle);
        registrar.playToServer(RotateBuildingPayload.TYPE, RotateBuildingPayload.STREAM_CODEC, RotateBuildingPayload::handle);
        registrar.playToServer(MoveBuildingPayload.TYPE, MoveBuildingPayload.STREAM_CODEC, MoveBuildingPayload::handle);
        registrar.playToServer(UpgradeWallsPayload.TYPE, UpgradeWallsPayload.STREAM_CODEC, UpgradeWallsPayload::handle);
        registrar.playToServer(CollectResourcePayload.TYPE, CollectResourcePayload.STREAM_CODEC, CollectResourcePayload::handle);
        registrar.playToServer(CollectAllPayload.TYPE, CollectAllPayload.STREAM_CODEC, CollectAllPayload::handle);
        registrar.playToServer(DemolishBuildingPayload.TYPE, DemolishBuildingPayload.STREAM_CODEC, DemolishBuildingPayload::handle);
        registrar.playToServer(ClaimAchievementPayload.TYPE, ClaimAchievementPayload.STREAM_CODEC, ClaimAchievementPayload::handle);
        registrar.playToServer(SelectBaseSkinPayload.TYPE, SelectBaseSkinPayload.STREAM_CODEC, SelectBaseSkinPayload::handle);
        registrar.playToServer(StartRaidPayload.TYPE, StartRaidPayload.STREAM_CODEC, StartRaidPayload::handle);
        registrar.playToServer(TrainTroopPayload.TYPE, TrainTroopPayload.STREAM_CODEC, TrainTroopPayload::handle);
        registrar.playToServer(CancelTrainPayload.TYPE, CancelTrainPayload.STREAM_CODEC, CancelTrainPayload::handle);
        registrar.playToServer(DismissTroopPayload.TYPE, DismissTroopPayload.STREAM_CODEC, DismissTroopPayload::handle);
        registrar.playToServer(StartResearchPayload.TYPE, StartResearchPayload.STREAM_CODEC, StartResearchPayload::handle);
        registrar.playToServer(FindBattlePayload.TYPE, FindBattlePayload.STREAM_CODEC, FindBattlePayload::handle);
        registrar.playToServer(DeployTroopPayload.TYPE, DeployTroopPayload.STREAM_CODEC, DeployTroopPayload::handle);
        registrar.playToServer(EndBattlePayload.TYPE, EndBattlePayload.STREAM_CODEC, EndBattlePayload::handle);
        registrar.playToServer(ReturnHomePayload.TYPE, ReturnHomePayload.STREAM_CODEC, ReturnHomePayload::handle);
        registrar.playToServer(RequestSyncPayload.TYPE, RequestSyncPayload.STREAM_CODEC, RequestSyncPayload::handle);
    }
}
