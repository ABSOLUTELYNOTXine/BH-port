package com.absolutelynotxine.boh.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

import java.util.function.Supplier;

public final class PuyaBaseBlock extends BushBlock {
    private final Supplier<? extends Block> trunk;
    private final Supplier<? extends Block> flower;

    public PuyaBaseBlock(
            Supplier<? extends Block> trunk,
            Supplier<? extends Block> flower,
            BlockBehaviour.Properties properties
    ) {
        super(properties);
        this.trunk = trunk;
        this.flower = flower;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (state == null || !level.isEmptyBlock(pos.above()) || !level.isEmptyBlock(pos.above(2))) {
            return null;
        }
        return state;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        BlockPos trunkPos = pos.above();
        BlockPos flowerPos = pos.above(2);
        if (level.isClientSide || !level.isEmptyBlock(trunkPos) || !level.isEmptyBlock(flowerPos)) {
            return;
        }

        level.setBlock(trunkPos, trunk.get().defaultBlockState(), 3);
        level.setBlock(flowerPos, flower.get().defaultBlockState(), 3);
    }
}
