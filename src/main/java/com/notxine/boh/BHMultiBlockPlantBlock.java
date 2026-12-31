package com.notxine.boh;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BHMultiBlockPlantBlock extends Block {
    private final String[] parts;
    private final int index;

    public BHMultiBlockPlantBlock(BlockBehaviour.Properties properties, String[] parts, int index) {
        super(properties.noCollission());
        this.parts = parts.clone();
        this.index = index;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level.isClientSide || index != 0 || oldState.is(this)) {
            return;
        }
        for (int i = 1; i < parts.length; i++) {
            if (!level.getBlockState(pos.above(i)).isAir()) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                return;
            }
        }
        for (int i = 1; i < parts.length; i++) {
            var block = BHRegistries.REGISTERED_BLOCKS.get(parts[i]);
            if (block == null) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                return;
            }
            level.setBlock(pos.above(i), block.get().defaultBlockState(), 3);
        }
    }

    @Override
    public void neighborChanged(BlockState state, Level level, BlockPos pos,
                                Block neighborBlock, BlockPos neighborPos, boolean movedByPiston) {
        super.neighborChanged(state, level, pos, neighborBlock, neighborPos, movedByPiston);
        if (level.isClientSide || index == 0) {
            return;
        }
        var support = BHRegistries.REGISTERED_BLOCKS.get(parts[index - 1]);
        if (support == null || !level.getBlockState(pos.below()).is(support.get())) {
            level.destroyBlock(pos, false);
        }
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!level.isClientSide && !state.is(newState.getBlock())) {
            for (int i = index - 1; i >= 0; i--) {
                var below = BHRegistries.REGISTERED_BLOCKS.get(parts[i]);
                if (below == null) continue;
                BlockPos candidate = pos.below(index - i);
                if (level.getBlockState(candidate).is(below.get())) {
                    level.destroyBlock(candidate, false);
                }
            }
            for (int i = index + 1; i < parts.length; i++) {
                var above = BHRegistries.REGISTERED_BLOCKS.get(parts[i]);
                if (above == null) continue;
                BlockPos candidate = pos.above(i - index);
                if (level.getBlockState(candidate).is(above.get())) {
                    level.destroyBlock(candidate, false);
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }
}
