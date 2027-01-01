package com.absolutelynotxine.boh.item;

import com.absolutelynotxine.boh.entity.AraEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class AraFeatherItem extends Item {
    public AraFeatherItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Entity vehicle = player.getVehicle();
        if (!(vehicle instanceof AraEntity ara)
                || ara.isBaby()
                || ara.isAttached()
                || ara.isSleeping()) {
            return InteractionResultHolder.pass(stack);
        }

        if (!level.isClientSide && !ara.launchMissile(player)) {
            return InteractionResultHolder.pass(stack);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
