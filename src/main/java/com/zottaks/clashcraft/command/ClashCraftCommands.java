package com.zottaks.clashcraft.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.zottaks.clashcraft.battle.BattleService;
import com.zottaks.clashcraft.village.PlayerVillage;
import com.zottaks.clashcraft.village.VillageSavedData;
import com.zottaks.clashcraft.village.VillageService;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

public final class ClashCraftCommands {

    private ClashCraftCommands() {
    }

    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
                Commands.literal("clashcraft")
                        .then(Commands.literal("info")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    PlayerVillage village = VillageSavedData.get(BattleService.getHomeLevel(player)).getOrCreate(player.getUUID());
                                    ctx.getSource().sendSuccess(() -> Component.translatable(
                                            "cmd.clashcraft.info",
                                            village.getGold(),
                                            village.getGoldCapacity(),
                                            village.getElixir(),
                                            village.getElixirCapacity(),
                                            village.getEmeralds(),
                                            village.getBuilderCount() - village.getBusyBuilders(),
                                            village.getBuilderCount(),
                                            village.getBuildings().size(),
                                            village.getArmyUsed(),
                                            village.getArmyCapacity(),
                                            village.getTotalBattleStars()
                                    ), false);
                                    return 1;
                                }))
                        .then(Commands.literal("give")
                                .requires(src -> src.hasPermission(2))
                                .then(Commands.literal("gold")
                                        .then(Commands.argument("amount", LongArgumentType.longArg(1, 1_000_000))
                                                .executes(ctx -> {
                                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                                    long amount = LongArgumentType.getLong(ctx, "amount");
                                                    VillageSavedData data = VillageSavedData.get(player.serverLevel());
                                                    PlayerVillage village = data.getOrCreate(player.getUUID());
                                                    village.addGoldUncapped(amount);
                                                    data.setDirty();
                                                    VillageService.syncPlayer(player);
                                                    ctx.getSource().sendSuccess(() -> Component.translatable(
                                                            "cmd.clashcraft.give",
                                                            Component.translatable("gui.clashcraft.gold"),
                                                            amount
                                                    ), false);
                                                    return 1;
                                                })))
                                .then(Commands.literal("elixir")
                                        .then(Commands.argument("amount", LongArgumentType.longArg(1, 1_000_000))
                                                .executes(ctx -> {
                                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                                    long amount = LongArgumentType.getLong(ctx, "amount");
                                                    VillageSavedData data = VillageSavedData.get(player.serverLevel());
                                                    PlayerVillage village = data.getOrCreate(player.getUUID());
                                                    village.addElixirUncapped(amount);
                                                    data.setDirty();
                                                    VillageService.syncPlayer(player);
                                                    ctx.getSource().sendSuccess(() -> Component.translatable(
                                                            "cmd.clashcraft.give",
                                                            Component.translatable("gui.clashcraft.elixir"),
                                                            amount
                                                    ), false);
                                                    return 1;
                                                })))
                                .then(Commands.literal("dark_elixir")
                                        .then(Commands.argument("amount", LongArgumentType.longArg(1, 1_000_000))
                                                .executes(ctx -> {
                                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                                    long amount = LongArgumentType.getLong(ctx, "amount");
                                                    VillageSavedData data = VillageSavedData.get(player.serverLevel());
                                                    PlayerVillage village = data.getOrCreate(player.getUUID());
                                                    village.addDarkElixirUncapped(amount);
                                                    data.setDirty();
                                                    VillageService.syncPlayer(player);
                                                    ctx.getSource().sendSuccess(() -> Component.translatable(
                                                            "cmd.clashcraft.give",
                                                            Component.translatable("gui.clashcraft.dark_elixir"),
                                                            amount
                                                    ), false);
                                                    return 1;
                                                })))
                                .then(Commands.literal("emeralds")
                                        .then(Commands.argument("amount", LongArgumentType.longArg(1, 1_000_000))
                                                .executes(ctx -> {
                                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                                    long amount = LongArgumentType.getLong(ctx, "amount");
                                                    VillageSavedData data = VillageSavedData.get(player.serverLevel());
                                                    PlayerVillage village = data.getOrCreate(player.getUUID());
                                                    village.addEmeraldsUncapped(amount);
                                                    data.setDirty();
                                                    VillageService.syncPlayer(player);
                                                    ctx.getSource().sendSuccess(() -> Component.translatable(
                                                            "cmd.clashcraft.give",
                                                            Component.translatable("gui.clashcraft.emeralds"),
                                                            amount
                                                    ), false);
                                                    return 1;
                                                }))))
                        .then(Commands.literal("raid")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    return VillageService.tryStartRaid(player, 0, false);
                                })
                                .then(Commands.argument("tier", IntegerArgumentType.integer(1, 3))
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                                            int tier = IntegerArgumentType.getInteger(ctx, "tier");
                                            return VillageService.tryStartRaid(player, tier, false);
                                        })))
                        .then(Commands.literal("finish")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    int count = VillageService.finishAllTasks(player);
                                    ctx.getSource().sendSuccess(() -> Component.translatable("cmd.clashcraft.finish", count), false);
                                    return 1;
                                }))
                        .then(Commands.literal("terraform")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    boolean ok = VillageService.terraformExistingVillage(player);
                                    if (!ok) {
                                        ctx.getSource().sendFailure(Component.translatable("msg.clashcraft.err.need_th"));
                                        return 0;
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.translatable("cmd.clashcraft.terraform"), false);
                                    return 1;
                                }))
                        .then(Commands.literal("rebuild")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    int count = VillageService.rebuildAllBuildings(player);
                                    ctx.getSource().sendSuccess(() -> Component.translatable("cmd.clashcraft.rebuild", count), false);
                                    return 1;
                                }))
                        .then(Commands.literal("home")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    BattleService.tryReturnHome(player);
                                    return 1;
                                }))
                        .then(Commands.literal("clear")
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    int count = VillageService.clearVillage(player);
                                    ctx.getSource().sendSuccess(() -> Component.translatable("cmd.clashcraft.clear", count), false);
                                    return 1;
                                }))
        );
    }
}
