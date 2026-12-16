package com.zottaks.clashcraft.client;

import com.zottaks.clashcraft.building.BuildingInstance;
import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.network.SyncVillagePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Client-side mirror of the local player's village state.
 * Intentionally avoids referencing {@code net.minecraft.client.*} classes so payload handlers stay server-safe.
 */
public final class ClientVillageData {
    private static long gold;
    private static long elixir;
    private static long goldCapacity = 1000L;
    private static long elixirCapacity = 1000L;
    private static int buildersTotal = 2;
    private static int buildersBusy = 0;
    private static long syncedServerTick = 0L;
    private static long syncedAtMillis = 0L;
    private static boolean synced = false;
    private static List<BuildingInstance> buildings = new ArrayList<>();

    private static Component toastMessage = null;
    private static boolean toastIsError = false;
    private static long toastExpiresAtMillis = 0L;
    private static Component pendingActionbarMessage = null;

    private ClientVillageData() {
    }

    public static void applySync(SyncVillagePayload payload) {
        gold = payload.gold();
        elixir = payload.elixir();
        goldCapacity = Math.max(1L, payload.goldCapacity());
        elixirCapacity = Math.max(1L, payload.elixirCapacity());
        buildersTotal = Math.max(1, payload.buildersTotal());
        buildersBusy = Math.max(0, payload.buildersBusy());
        syncedServerTick = payload.serverGameTime();
        syncedAtMillis = System.currentTimeMillis();
        buildings = new ArrayList<>(payload.buildings());
        synced = true;
    }

    public static void clear() {
        gold = 0;
        elixir = 0;
        goldCapacity = 1000L;
        elixirCapacity = 1000L;
        buildersTotal = 2;
        buildersBusy = 0;
        syncedServerTick = 0L;
        syncedAtMillis = 0L;
        synced = false;
        buildings.clear();
        toastMessage = null;
        toastExpiresAtMillis = 0L;
        pendingActionbarMessage = null;
    }

    public static void pushFeedback(String key, List<String> rawArgs, boolean isError) {
        Object[] resolved = new Object[rawArgs.size()];
        for (int i = 0; i < rawArgs.size(); i++) {
            resolved[i] = resolveArg(rawArgs.get(i));
        }
        Component message = Component.translatable(key, resolved);
        toastMessage = message;
        toastIsError = isError;
        toastExpiresAtMillis = System.currentTimeMillis() + (isError ? 3200L : 2600L);
        pendingActionbarMessage = message;
    }

    private static Object resolveArg(String raw) {
        if (raw.startsWith("key:")) {
            return Component.translatable(raw.substring(4));
        }
        if (raw.startsWith("time:")) {
            try {
                int seconds = Integer.parseInt(raw.substring(5));
                return formatDuration(seconds);
            } catch (NumberFormatException ignored) {
                return raw.substring(5);
            }
        }
        return raw;
    }

    public static Component formatDuration(int totalSeconds) {
        int clamped = Math.max(0, totalSeconds);
        if (clamped < 60) {
            return Component.translatable("gui.clashcraft.time_sec", clamped);
        }
        return Component.translatable("gui.clashcraft.time_min_sec", clamped / 60, clamped % 60);
    }

    public static Component consumePendingActionbar() {
        Component msg = pendingActionbarMessage;
        pendingActionbarMessage = null;
        return msg;
    }

    public static Component getActiveToast() {
        if (toastMessage != null && System.currentTimeMillis() < toastExpiresAtMillis) {
            return toastMessage;
        }
        return null;
    }

    public static boolean isToastError() {
        return toastIsError;
    }

    public static float getToastAlpha() {
        if (toastMessage == null) {
            return 0.0F;
        }
        long remaining = toastExpiresAtMillis - System.currentTimeMillis();
        if (remaining <= 0) {
            return 0.0F;
        }
        if (remaining < 400L) {
            return remaining / 400.0F;
        }
        return 1.0F;
    }

    public static boolean isSynced() {
        return synced;
    }

    public static long getGold() {
        return gold;
    }

    public static long getElixir() {
        return elixir;
    }

    public static long getGoldCapacity() {
        return goldCapacity;
    }

    public static long getElixirCapacity() {
        return elixirCapacity;
    }

    public static int getBuildersTotal() {
        return buildersTotal;
    }

    public static int getBuildersBusy() {
        return buildersBusy;
    }

    public static int getBuildersFree() {
        return Math.max(0, buildersTotal - buildersBusy);
    }

    public static long getEstimatedServerTick() {
        if (!synced) {
            return 0L;
        }
        long elapsedMs = Math.max(0L, System.currentTimeMillis() - syncedAtMillis);
        // Cap client extrapolation to 2 seconds to avoid wild drift if server is paused
        long extraTicks = Math.min(40L, elapsedMs / 50L);
        return syncedServerTick + extraTicks;
    }

    public static List<BuildingInstance> getBuildings() {
        return Collections.unmodifiableList(buildings);
    }

    public static BuildingInstance findBuilding(UUID id) {
        if (id == null) {
            return null;
        }
        for (BuildingInstance b : buildings) {
            if (b.getId().equals(id)) {
                return b;
            }
        }
        return null;
    }

    public static BuildingInstance getTownHall() {
        for (BuildingInstance b : buildings) {
            if (b.getType() == BuildingType.TOWN_HALL) {
                return b;
            }
        }
        return null;
    }

    public static int getTownHallLevel() {
        BuildingInstance th = getTownHall();
        return th == null ? 0 : th.getLevel();
    }

    public static int countByType(BuildingType type) {
        int count = 0;
        for (BuildingInstance b : buildings) {
            if (b.getType() == type) {
                count++;
            }
        }
        return count;
    }

    public static boolean overlapsAny(BlockPos origin, BuildingType type) {
        for (BuildingInstance b : buildings) {
            if (b.overlapsFootprint(origin, type.getSizeX(), type.getSizeZ())) {
                return true;
            }
        }
        return false;
    }

    public static boolean canAfford(long goldCost, long elixirCost) {
        return gold >= goldCost && elixir >= elixirCost;
    }

    public static int getTotalCollectable() {
        int sum = 0;
        for (BuildingInstance b : buildings) {
            if (b.getType().isCollector()) {
                sum += b.getStoredWhole();
            }
        }
        return sum;
    }

    public static int getAvailableShopCount() {
        int thLevel = getTownHallLevel();
        int available = 0;
        for (BuildingType type : BuildingType.values()) {
            if (type != BuildingType.TOWN_HALL && thLevel < 1) {
                continue;
            }
            if (countByType(type) < type.getMaxCount(thLevel)) {
                available++;
            }
        }
        return available;
    }

    public static int getAvailableShopCount(com.zottaks.clashcraft.building.ShopCategory category) {
        int thLevel = getTownHallLevel();
        int available = 0;
        for (BuildingType type : BuildingType.values()) {
            if (!type.matchesCategory(category)) {
                continue;
            }
            if (type != BuildingType.TOWN_HALL && thLevel < 1) {
                continue;
            }
            if (countByType(type) < type.getMaxCount(thLevel)) {
                available++;
            }
        }
        return available;
    }
}
