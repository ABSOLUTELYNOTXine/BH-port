package com.absolutelynotxine.boh.item;

import com.absolutelynotxine.boh.entity.AraEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.UUID;

public final class AraFeatherItem extends Item {
    public AraFeatherItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }

        CompoundTag data = player.getPersistentData();
        if (!data.hasUUID("boh_ara_shoulder") || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResultHolder.pass(stack);
        }

        UUID araId = data.getUUID("boh_ara_shoulder");
        Entity entity = serverLevel.getEntity(araId);
        if (!(entity instanceof AraEntity ara) || !ara.isAttached()) {
            data.remove("boh_ara_shoulder");
            return InteractionResultHolder.pass(stack);
        }

        ara.launchFromPlayer(player);
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.success(stack);
    }
}
