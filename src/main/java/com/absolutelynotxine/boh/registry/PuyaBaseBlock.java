package com.absolutelynotxine.boh.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.material.FluidState;

import java.util.function.Supplier;

public final class PuyaBaseBlock extends BushBlock implements SimpleWaterloggedBlock {
    private static final VoxelShape SHAPE = Block.box(3.0D, 0.0D, 3.0D, 13.0D, 16.0D, 13.0D);


    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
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
        this.registerDefaultState(this.stateDefinition.any().setValue(WATERLOGGED, false));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    @Override
    protected boolean mayPlaceOn(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        return super.mayPlaceOn(state, level, pos)
                || state.is(Blocks.MOSS_BLOCK)
                || state.is(Blocks.MUD)
                || state.is(Blocks.COARSE_DIRT)
                || state.is(Blocks.ROOTED_DIRT)
                || state.is(Blocks.MUDDY_MANGROVE_ROOTS);
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighbourState,
                                  net.minecraft.world.level.LevelAccessor level, BlockPos pos, BlockPos neighbourPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, direction, neighbourState, level, pos, neighbourPos);
    }

    private static boolean canContainWater(Level level, BlockPos pos) {
        return level.getBlockState(pos).isAir() || level.getFluidState(pos).is(FluidTags.WATER);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (state == null || !canContainWater(level, pos.above()) || !canContainWater(level, pos.above(2))) {
            return null;
        }
        return state.setValue(WATERLOGGED, level.getFluidState(pos).is(FluidTags.WATER));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        BlockPos trunkPos = pos.above();
        BlockPos flowerPos = pos.above(2);
        if (level.isClientSide || !canContainWater(level, trunkPos) || !canContainWater(level, flowerPos)) {
            return;
        }

        boolean trunkWaterlogged = level.getFluidState(trunkPos).is(FluidTags.WATER);
        boolean flowerWaterlogged = level.getFluidState(flowerPos).is(FluidTags.WATER);
        level.setBlock(trunkPos, trunk.get().defaultBlockState()
                .setValue(PuyaPartBlock.WATERLOGGED, trunkWaterlogged), 3);
        level.setBlock(flowerPos, flower.get().defaultBlockState()
                .setValue(PuyaPartBlock.WATERLOGGED, flowerWaterlogged), 3);
    }
}
