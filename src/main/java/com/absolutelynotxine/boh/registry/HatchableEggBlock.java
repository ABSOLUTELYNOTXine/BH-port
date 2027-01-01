package com.absolutelynotxine.boh.registry;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.AgeableMob;
import com.absolutelynotxine.boh.entity.ArchelonEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

import java.util.function.Supplier;

public final class HatchableEggBlock extends Block {
    public static final IntegerProperty HATCH = BlockStateProperties.HATCH;
    public static final IntegerProperty AGE = BlockStateProperties.AGE_15;

    private final Supplier<? extends EntityType<? extends Mob>> hatchType;
    private final int tickInterval;
    private final int stepsPerStage;
    private final float advanceChance;
    private final float mossMultiplier;
    private final float trampleChance;

    public HatchableEggBlock(
            Supplier<? extends EntityType<? extends Mob>> hatchType,
            BlockBehaviour.Properties properties,
            int tickInterval,
            int stepsPerStage,
            float advanceChance,
            float mossMultiplier,
            float trampleChance
    ) {
        super(properties);
        this.hatchType = hatchType;
        this.tickInterval = tickInterval;
        this.stepsPerStage = stepsPerStage;
        this.advanceChance = advanceChance;
        this.mossMultiplier = mossMultiplier;
        this.trampleChance = trampleChance;
        this.registerDefaultState(this.stateDefinition.any().setValue(HATCH, 0).setValue(AGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HATCH, AGE);
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return this.tickInterval == 0;
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moving) {
        super.onPlace(state, level, pos, oldState, moving);
        if (!level.isClientSide && !oldState.is(this) && this.tickInterval > 0) {
            level.scheduleTick(pos, this, this.tickInterval);
        }
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (this.tickInterval != 0 || this.advanceChance <= 0.0F) {
            return;
        }

        float chance = this.getAdvanceChance(level, pos);
        if (random.nextFloat() < chance) {
            this.advance(state, level, pos, random, false);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (this.tickInterval <= 0) {
            return;
        }

        if (this.advanceChance > 0.0F && random.nextFloat() >= this.getAdvanceChance(level, pos)) {
            this.scheduleNext(level, pos);
            return;
        }

        this.advance(state, level, pos, random, true);
    }

    private float getAdvanceChance(ServerLevel level, BlockPos pos) {
        float chance = this.advanceChance;
        if (this.mossMultiplier > 1.0F && level.getBlockState(pos.below()).is(Blocks.MOSS_BLOCK)) {
            chance *= this.mossMultiplier;
        }
        return Math.min(chance, 1.0F);
    }

    private void advance(BlockState state, ServerLevel level, BlockPos pos, RandomSource random, boolean scheduled) {
        int age = state.getValue(AGE);
        int hatch = state.getValue(HATCH);

        if (age < this.stepsPerStage - 1) {
            level.setBlock(pos, state.setValue(AGE, age + 1), 3);
            this.scheduleNext(level, pos);
            return;
        }

        if (hatch < 2) {
            level.setBlock(pos, state.setValue(AGE, 0).setValue(HATCH, hatch + 1), 3);
            level.playSound(null, pos, SoundEvents.TURTLE_EGG_CRACK, SoundSource.BLOCKS,
                    0.7F, 0.9F + random.nextFloat() * 0.2F);
            this.scheduleNext(level, pos);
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
            if (hatchling instanceof AgeableMob ageable) {
                ageable.setBaby(true);
            }
            if (hatchling instanceof ArchelonEntity archelon) {
                archelon.initializeHatchling();
            }
            level.addFreshEntity(hatchling);
        }

        level.playSound(null, pos, SoundEvents.TURTLE_EGG_HATCH, SoundSource.BLOCKS,
                0.8F, 0.9F + random.nextFloat() * 0.2F);
        level.removeBlock(pos, false);
    }

    private void scheduleNext(ServerLevel level, BlockPos pos) {
        if (this.tickInterval > 0) {
            level.scheduleTick(pos, this, this.tickInterval);
        }
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (level.isClientSide || this.trampleChance <= 0.0F || entity.getType() == this.hatchType.get()) {
            return;
        }
        if (entity instanceof Player player && player.isCrouching()) {
            return;
        }
        if (level.random.nextFloat() < this.trampleChance) {
            level.playSound(null, pos, SoundEvents.TURTLE_EGG_BREAK, SoundSource.BLOCKS,
                    0.7F, 0.9F + level.random.nextFloat() * 0.2F);
            level.removeBlock(pos, false);
        }
    }
}
