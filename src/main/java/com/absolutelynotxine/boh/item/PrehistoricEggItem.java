package com.absolutelynotxine.boh.item;

import com.absolutelynotxine.boh.entity.PrehistoricEggProjectileEntity;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.function.Supplier;

public final class PrehistoricEggItem extends Item {
    private final Supplier<? extends EntityType<? extends Mob>> hatchType;

    public PrehistoricEggItem(Properties properties, Supplier<? extends EntityType<? extends Mob>> hatchType) {
        super(properties.stacksTo(16));
        this.hatchType = hatchType;
    }

    public EntityType<? extends Mob> getHatchType() {
        return this.hatchType.get();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide) {
            ItemStack projectileStack = stack.copyWithCount(1);
            PrehistoricEggProjectileEntity projectile =
                    new PrehistoricEggProjectileEntity(level, player, projectileStack);
            projectile.shootFromRotation(
                    player,
                    player.getXRot(),
                    player.getYRot(),
                    -20.0F,
                    1.5F,
                    1.0F
            );
            level.addFreshEntity(projectile);
        }

        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
