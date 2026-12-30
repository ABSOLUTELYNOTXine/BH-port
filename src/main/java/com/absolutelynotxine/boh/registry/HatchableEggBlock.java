package com.absolutelynotxine.boh.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import java.util.function.Supplier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.server.level.ServerLevel;

public final class HatchableEggBlock extends Block {
    public static final IntegerProperty HATCH = BlockStateProperties.HATCH;

    private final Supplier<? extends EntityType<? extends Mob>> hatchType;

    public HatchableEggBlock(Supplier<? extends EntityType<? extends Mob>> hatchType, BlockBehaviour.Properties properties) {
        super(properties);
        this.hatchType = hatchType;
        this.registerDefaultState(this.stateDefinition.any().setValue(HATCH, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HATCH);
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return state.getValue(HATCH) < 2;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) != 0) {
            return;
        }

        int stage = state.getValue(HATCH);
        if (stage < 2) {
            level.setBlock(pos, state.setValue(HATCH, stage + 1), 3);
            return;
        }

        Mob hatchling = this.hatchType.get().create(level);
        if (hatchling != null) {
            hatchling.moveTo(
                    pos.getX() + 0.5D,
                    pos.getY() + 0.1D,
                    pos.getZ() + 0.5D,
                    random.nextFloat() * 360.0F,
                    0.0F
            );
            level.addFreshEntity(hatchling);
        }

        level.removeBlock(pos, false);
    }
}
