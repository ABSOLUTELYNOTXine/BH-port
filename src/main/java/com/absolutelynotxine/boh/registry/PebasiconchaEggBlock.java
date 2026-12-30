package com.absolutelynotxine.boh.registry;

import com.absolutelynotxine.boh.entity.PebasiconchaEntity;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class PebasiconchaEggBlock extends Block {
    public static final IntegerProperty AGE = BlockStateProperties.AGE_7;

    public PebasiconchaEggBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    public void onPlace(BlockState state, net.minecraft.world.level.Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (!level.isClientSide && !oldState.is(this)) {
            level.scheduleTick(pos, this, 600);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockState below = level.getBlockState(pos.below());
        if (!below.isSolid() || below.isAir() || !below.getFluidState().isEmpty()) {
            level.removeBlock(pos, false);
            return;
        }

        int age = state.getValue(AGE);
        if (age < 5) {
            level.setBlock(pos, state.setValue(AGE, age + 1), 3);
            level.scheduleTick(pos, this, 600);
            return;
        }

        level.removeBlock(pos, false);
        level.playSound(null, pos, net.minecraft.sounds.SoundEvents.TURTLE_EGG_HATCH,
                net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);

        int count = random.nextInt(3) + 1;
        for (int i = 0; i < count; i++) {
            PebasiconchaEntity hatchling = ModEntityTypes.PEBASICONCHA.get().create(level);
            if (hatchling == null) {
                continue;
            }

            hatchling.setBaby(true);
            hatchling.moveTo(
                    pos.getX() + 0.5D + (random.nextDouble() - 0.5D) * 0.5D,
                    pos.getY(),
                    pos.getZ() + 0.5D + (random.nextDouble() - 0.5D) * 0.5D,
                    random.nextFloat() * 360.0F,
                    0.0F
            );
            level.addFreshEntity(hatchling);
        }
    }
}
