package com.absolutelynotxine.boh.item;

import com.absolutelynotxine.boh.entity.HuehuecanauhtlusEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class HuehuecanauhtlusHoofItem extends Item {
    private static final int DASH_COOLDOWN_TICKS = 100;

    public HuehuecanauhtlusHoofItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player.getVehicle() instanceof HuehuecanauhtlusEntity huehue)
                || huehue.getControllingPassenger() != player
                || player.getCooldowns().isOnCooldown(this)) {
            return InteractionResultHolder.pass(stack);
        }

        if (!level.isClientSide) {
            huehue.startDash(player);
        }
        player.getCooldowns().addCooldown(this, DASH_COOLDOWN_TICKS);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
