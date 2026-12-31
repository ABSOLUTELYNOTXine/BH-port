package com.notxine.boh;

import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public final class BHTossableEggItem extends Item {
    private final String projectileId;

    public BHTossableEggItem(Properties properties, String projectileId) {
        super(properties);
        this.projectileId = projectileId;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            var projectileType = BHRegistries.PROJECTILES.get(projectileId);
            if (projectileType != null) {
                BHThrownEggEntity projectile = new BHThrownEggEntity(projectileType.get(), level, player);
                projectile.setItem(stack.copyWithCount(1));
                projectile.shootFromRotation(player, player.getXRot(), player.getYRot(), 0.0F, 1.5F, 1.0F);
                level.addFreshEntity(projectile);
            }
        }
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
