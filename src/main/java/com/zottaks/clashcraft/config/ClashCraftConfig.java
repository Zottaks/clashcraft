package com.zottaks.clashcraft.config;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class ClashCraftConfig {
    public static final ModConfigSpec COMMON_SPEC;
    public static final Common COMMON;

    public static final ModConfigSpec CLIENT_SPEC;
    public static final Client CLIENT;

    static {
        ModConfigSpec.Builder commonBuilder = new ModConfigSpec.Builder();
        COMMON = new Common(commonBuilder);
        COMMON_SPEC = commonBuilder.build();

        ModConfigSpec.Builder clientBuilder = new ModConfigSpec.Builder();
        CLIENT = new Client(clientBuilder);
        CLIENT_SPEC = clientBuilder.build();
    }

    private ClashCraftConfig() {
    }

    public static final class Common {
        public final ModConfigSpec.LongValue startingGold;
        public final ModConfigSpec.LongValue startingElixir;
        public final ModConfigSpec.LongValue startingEmeralds;
        public final ModConfigSpec.IntValue startingBuilders;
        public final ModConfigSpec.DoubleValue buildTimeMultiplier;
        public final ModConfigSpec.DoubleValue productionMultiplier;
        public final ModConfigSpec.IntValue maxTerrainSlope;
        public final ModConfigSpec.BooleanValue protectBuildings;

        private Common(ModConfigSpec.Builder builder) {
            builder.push("village");
            startingGold = builder
                    .comment("Starting gold given to a new player village.")
                    .defineInRange("startingGold", 500L, 0L, 1_000_000L);
            startingElixir = builder
                    .comment("Starting elixir given to a new player village.")
                    .defineInRange("startingElixir", 500L, 0L, 1_000_000L);
            startingEmeralds = builder
                    .comment("Starting emeralds given to a new player village (normally earned from achievements).")
                    .defineInRange("startingEmeralds", 0L, 0L, 1_000_000L);
            startingBuilders = builder
                    .comment("Base number of builders available before building Builder's Huts.")
                    .defineInRange("startingBuilders", 1, 1, 10);
            buildTimeMultiplier = builder
                    .comment("Multiplier applied to construction and upgrade durations (1.0 = fast default, 0.2 = 5x faster, 6.0 = slower).")
                    .defineInRange("buildTimeMultiplier", 1.0, 0.05, 100.0);
            productionMultiplier = builder
                    .comment("Multiplier applied to Gold Mine and Elixir Collector output per minute.")
                    .defineInRange("productionMultiplier", 1.0, 0.1, 100.0);
            maxTerrainSlope = builder
                    .comment("Maximum surface height difference (in blocks) allowed across a building footprint.")
                    .defineInRange("maxTerrainSlope", 2, 0, 8);
            protectBuildings = builder
                    .comment("Prevent blocks belonging to ClashCraft buildings from being broken or exploded.")
                    .define("protectBuildings", true);
            builder.pop();
        }
    }

    public static final class Client {
        public final ModConfigSpec.DoubleValue panSpeed;
        public final ModConfigSpec.DoubleValue zoomSpeed;
        public final ModConfigSpec.DoubleValue rotateSpeed;
        public final ModConfigSpec.DoubleValue defaultZoom;
        public final ModConfigSpec.BooleanValue edgePanning;

        private Client(ModConfigSpec.Builder builder) {
            builder.push("camera");
            panSpeed = builder
                    .comment("RTS camera panning speed multiplier.")
                    .defineInRange("panSpeed", 1.0, 0.2, 4.0);
            zoomSpeed = builder
                    .comment("RTS camera mouse-wheel zoom speed multiplier.")
                    .defineInRange("zoomSpeed", 1.0, 0.2, 4.0);
            rotateSpeed = builder
                    .comment("RTS camera rotation speed multiplier.")
                    .defineInRange("rotateSpeed", 1.0, 0.2, 4.0);
            defaultZoom = builder
                    .comment("Default orthographic half-height (in blocks) when opening RTS view.")
                    .defineInRange("defaultZoom", 24.0, 10.0, 64.0);
            edgePanning = builder
                    .comment("Enable panning the RTS camera when moving the cursor to the edge of the screen.")
                    .define("edgePanning", false);
            builder.pop();
        }
    }

    public static int scaledBuildTicks(int baseSeconds) {
        if (baseSeconds <= 0) {
            return 0;
        }
        double mult = COMMON_SPEC.isLoaded() ? COMMON.buildTimeMultiplier.get() : 1.0;
        int ticks = (int) Math.round(baseSeconds * 20.0 * mult);
        return Math.max(20, ticks);
    }

    public static double scaledProductionPerMinute(int basePerMinute) {
        double mult = COMMON_SPEC.isLoaded() ? COMMON.productionMultiplier.get() : 1.0;
        return basePerMinute * mult;
    }
}
