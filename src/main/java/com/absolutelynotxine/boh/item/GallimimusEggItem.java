package com.absolutelynotxine.boh.item;

import com.absolutelynotxine.boh.entity.GallimimusEggEntity;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class GallimimusEggItem extends Item {
    public GallimimusEggItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
        if (!level.isEmptyBlock(pos) || level.getBlockState(pos.below()).isAir()) {
            return InteractionResult.FAIL;
        }

        if (!level.isClientSide) {
            GallimimusEggEntity egg = ModEntityTypes.GALLIMIMUS_EGG_ENTITY.get().create(level);
            if (egg == null) {
                return InteractionResult.FAIL;
            }

            egg.moveTo(
                    pos.getX() + 0.5D,
                    pos.getY() + 0.1D,
                    pos.getZ() + 0.5D,
                    context.getPlayer() == null ? 0.0F : context.getPlayer().getYRot(),
                    0.0F
            );
            if (!level.addFreshEntity(egg)) {
                return InteractionResult.FAIL;
            }

            ItemStack stack = context.getItemInHand();
            if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
                stack.shrink(1);
            }
        }

        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
