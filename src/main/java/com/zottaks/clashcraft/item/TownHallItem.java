package com.zottaks.clashcraft.item;

import com.zottaks.clashcraft.building.BuildingType;
import com.zottaks.clashcraft.village.VillageService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Craftable Town Hall foundation item. Right-clicking on the ground builds the Level 1 Town Hall,
 * transforms the surrounding area into a Clash of Clans village clearing with borders and citizens,
 * and unlocks RTS mode (F8).
 */
public class TownHallItem extends Item {

    public TownHallItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.PASS;
        }
        BlockPos clicked = context.getClickedPos();
        int half = BuildingType.TOWN_HALL.getSizeX() / 2;
        BlockPos origin = new BlockPos(clicked.getX() - half, clicked.getY(), clicked.getZ() - half);

        boolean placed = VillageService.tryPlaceTownHallFromItem(player, origin);
        if (placed) {
            if (!player.getAbilities().instabuild) {
                context.getItemInHand().shrink(1);
            }
            return InteractionResult.CONSUME;
        }
        return InteractionResult.FAIL;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.clashcraft.town_hall.tip1").withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("item.clashcraft.town_hall.tip2").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.clashcraft.town_hall.tip3").withStyle(ChatFormatting.GREEN));
    }
}
