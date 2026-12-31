package com.notxine.boh;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.BlockBehaviour;

public final class BHEggBlock extends Block {
    public static final IntegerProperty CRACK_STAGE = IntegerProperty.create("crack_stage", 0, 2);
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, 15);

    private final String species;

    public BHEggBlock(BlockBehaviour.Properties properties, String species) {
        super(properties);
        this.species = species;
        BlockState defaultState = stateDefinition.any().setValue(CRACK_STAGE, 0);
        if ("archelon_egg".equals(species)) {
            defaultState = defaultState.setValue(AGE, 0);
        }
        registerDefaultState(defaultState);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CRACK_STAGE);
        if ("archelon_egg".equals(species)) {
            builder.add(AGE);
        }
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!level.isClientSide && "archelon_egg".equals(species) && oldState.getBlock() != this) {
            level.scheduleTick(pos, this, 1000);
        }
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!"archelon_egg".equals(species) || !level.getBlockState(pos).is(this)) {
            return;
        }

        int age = state.getValue(AGE);
        if (age < 15) {
            level.setBlock(pos, state.setValue(AGE, age + 1), 3);
            level.scheduleTick(pos, this, 1000);
            return;
        }

        int stage = state.getValue(CRACK_STAGE);
        if (stage < 2) {
            level.setBlock(pos, state.setValue(AGE, 0).setValue(CRACK_STAGE, stage + 1), 3);
            crackEffect(level, pos);
            level.scheduleTick(pos, this, 1000);
            return;
        }

        hatch(level, pos, random);
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!"baluar_egg".equals(species) || !level.getBlockState(pos).is(this)) {
            return;
        }

        BlockState below = level.getBlockState(pos.below());
        float chance = below.is(Blocks.MOSS_BLOCK) ? 0.4F : 0.1F;
        if (random.nextFloat() >= chance) {
            return;
        }

        int stage = state.getValue(CRACK_STAGE);
        if (stage < 2) {
            level.setBlock(pos, state.setValue(CRACK_STAGE, stage + 1), 3);
            crackEffect(level, pos);
        } else {
            hatch(level, pos, random);
        }
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (level.isClientSide || !"archelon_egg".equals(species) || !entity.isAlive()) {
            return;
        }
        if (entity instanceof Player player && player.isShiftKeyDown()) {
            return;
        }
        if (entity instanceof BHCreatureEntity creature && "archelon".equals(creature.getSpeciesId())) {
            return;
        }
        if (level.random.nextFloat() < 0.2F) {
            level.playSound(null, pos, SoundEvents.TURTLE_EGG_BREAK,
                    SoundSource.BLOCKS, 0.8F, 0.9F + level.random.nextFloat() * 0.2F);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            if (level instanceof ServerLevel server) {
                server.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        pos.getX() + 0.5D, pos.getY() + 0.3D, pos.getZ() + 0.5D,
                        4, 0.15D, 0.1D, 0.15D, 0.0D);
            }
        }
    }

    private void crackEffect(ServerLevel level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.TURTLE_EGG_CRACK, SoundSource.BLOCKS, 0.8F, 1.0F);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                3, 0.15D, 0.15D, 0.15D, 0.0D);
    }

    private void hatch(ServerLevel level, BlockPos pos, RandomSource random) {
        var registry = BHRegistries.ENTITIES.get(species.equals("archelon_egg") ? "archelon" : "baluar");
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        level.playSound(null, pos, SoundEvents.TURTLE_EGG_HATCH, SoundSource.BLOCKS, 1.0F, 1.0F);
        if (registry == null) {
            return;
        }
        EntityType<BHCreatureEntity> type = registry.get();
        BHCreatureEntity baby = type.create(level);
        if (baby == null) {
            return;
        }
        baby.moveTo(pos.getX() + 0.5D, pos.getY() + 0.1D, pos.getZ() + 0.5D, random.nextFloat() * 360.0F, 0.0F);
        baby.setBaby(true);
        level.addFreshEntity(baby);
    }
}
