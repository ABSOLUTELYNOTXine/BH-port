package com.notxine.boh;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class BHPebasiconchaEggBlock extends Block {
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 5);
    private static final int HATCH_INTERVAL = 600;

    public BHPebasiconchaEggBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide && oldState.getBlock() != this) {
            level.scheduleTick(pos, this, HATCH_INTERVAL);
        }
    }

    public static boolean isValidEggBase(Level level, BlockPos pos) {
        BlockState below = level.getBlockState(pos);
        if (below.isAir() || !below.getFluidState().isEmpty()
                || !below.isFaceSturdy(level, pos, Direction.UP)) {
            return false;
        }
        String id = BuiltInRegistries.BLOCK.getKey(below.getBlock()).getPath();
        return !(id.contains("leaves") || id.contains("carpet") || id.contains("slab")
                || id.contains("stairs") || id.contains("fence") || id.contains("_wall")
                || id.contains("pane") || id.contains("trapdoor") || id.contains("chest")
                || id.contains("snow") || id.equals("slime_trail") || id.contains("glass")
                || id.contains("ice") || id.contains("web") || id.contains("vine"));
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!isValidEggBase(level, pos.below())) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            return;
        }
        int age = state.getValue(AGE);
        if (age < 5) {
            level.setBlock(pos, state.setValue(AGE, age + 1), 3);
            level.scheduleTick(pos, this, HATCH_INTERVAL);
            return;
        }

        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.playSound(null, pos, SoundEvents.TURTLE_EGG_HATCH, SoundSource.BLOCKS, 0.8F, 1.0F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                pos.getX() + 0.5D, pos.getY() + 0.3D, pos.getZ() + 0.5D,
                6, 0.2D, 0.15D, 0.2D, 0.0D);
        var species = BHRegistries.ENTITIES.get("pebasiconcha");
        if (species == null) {
            return;
        }
        EntityType<BHCreatureEntity> type = species.get();
        int hatchlings = 1 + random.nextInt(3);
        for (int i = 0; i < hatchlings; i++) {
            BHCreatureEntity baby = type.create(level);
            if (baby == null) {
                continue;
            }
            double x = pos.getX() + 0.5D + (random.nextDouble() - 0.5D) * 0.5D;
            double z = pos.getZ() + 0.5D + (random.nextDouble() - 0.5D) * 0.5D;
            baby.moveTo(x, pos.getY() + 0.1D, z, random.nextFloat() * 360.0F, 0.0F);
            baby.setBaby(true);
            level.addFreshEntity(baby);
        }
        for (int i = 0; i < 5; i++) {
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                    pos.getX() + 0.5D, pos.getY() + 0.25D, pos.getZ() + 0.5D,
                    1, 0.2D, 0.1D, 0.2D, 0.0D);
        }
    }
}
