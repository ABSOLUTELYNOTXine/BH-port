package com.absolutelynotxine.boh.worldgen;

import com.absolutelynotxine.boh.registry.CattailBottomBlock;
import com.absolutelynotxine.boh.registry.CattailTopBlock;
import com.absolutelynotxine.boh.registry.GiantPuyaBlock;
import com.absolutelynotxine.boh.registry.ModBlocks;
import com.absolutelynotxine.boh.registry.PuyaBaseBlock;
import com.absolutelynotxine.boh.registry.PuyaPartBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;

public final class MultiBlockPlantFeature extends Feature<SimpleBlockConfiguration> {
    public MultiBlockPlantFeature() {
        super(SimpleBlockConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<SimpleBlockConfiguration> context) {
        BlockState sampleState = context.config().toPlace.getState(context.random(), context.origin());
        Block sampleBlock = sampleState.getBlock();

        if (sampleBlock instanceof CattailBottomBlock) {
            return this.scatterCattails(context);
        }
        if (sampleBlock instanceof PuyaBaseBlock) {
            return this.scatterPuya(context);
        }
        if (sampleBlock instanceof GiantPuyaBlock giant) {
            return this.placeGiantPuya(context.level(), context.origin(), sampleState, giant);
        }
        return false;
    }

    private boolean scatterCattails(FeaturePlaceContext<SimpleBlockConfiguration> context) {
        RandomSource random = context.random();
        int attempts = Mth.nextInt(random, 3, 6);
        boolean placedAny = false;
        for (int i = 0; i < attempts; i++) {
            BlockPos pos = offsetGaussian(context.origin(), random, 2.5D, 0.5D, 5, 1);
            BlockState state = context.config().toPlace.getState(random, pos);
            placedAny |= this.placeCattail(context.level(), pos, state);
        }
        return placedAny;
    }

    private boolean scatterPuya(FeaturePlaceContext<SimpleBlockConfiguration> context) {
        RandomSource random = context.random();
        int attempts = Mth.nextInt(random, 2, 4);
        boolean placedAny = false;
        for (int i = 0; i < attempts; i++) {
            BlockPos pos = offsetGaussian(context.origin(), random, 2.5D, 0.5D, 5, 1);
            BlockState state = context.config().toPlace.getState(random, pos);
            String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            placedAny |= this.placePuya(context.level(), pos, state, id.equals("golden_puya_base"));
        }
        return placedAny;
    }

    private boolean placeCattail(WorldGenLevel level, BlockPos origin, BlockState rootState) {
        BlockPos topPos = origin.above();
        if (!(rootState.getBlock() instanceof CattailBottomBlock)
                || !rootState.canSurvive(level, origin)
                || !canContainWater(level, origin)
                || !canContainWater(level, topPos)) {
            return false;
        }

        BlockState lower = rootState.setValue(
                CattailBottomBlock.WATERLOGGED,
                level.getFluidState(origin).is(FluidTags.WATER)
        );
        BlockState upper = ModBlocks.BLOCKS_BY_ID.get("cattail_top").get().defaultBlockState()
                .setValue(
                        CattailTopBlock.WATERLOGGED,
                        level.getFluidState(topPos).is(FluidTags.WATER)
                );

        level.setBlock(origin, lower, 2);
        level.setBlock(topPos, upper, 2);
        return true;
    }

    private boolean placePuya(WorldGenLevel level, BlockPos origin, BlockState rootState, boolean golden) {
        BlockPos trunkPos = origin.above();
        BlockPos flowerPos = origin.above(2);
        if (!(rootState.getBlock() instanceof PuyaBaseBlock)
                || !rootState.canSurvive(level, origin)
                || !canContainWater(level, origin)
                || !canContainWater(level, trunkPos)
                || !canContainWater(level, flowerPos)) {
            return false;
        }

        String trunkId = golden ? "golden_puya_trunk" : "puya_trunk";
        String flowerId = golden ? "golden_puya_alpestris" : "puya_alpestris";
        BlockState base = rootState.setValue(
                PuyaBaseBlock.WATERLOGGED,
                level.getFluidState(origin).is(FluidTags.WATER)
        );
        BlockState trunk = ModBlocks.BLOCKS_BY_ID.get(trunkId).get().defaultBlockState()
                .setValue(PuyaPartBlock.WATERLOGGED, level.getFluidState(trunkPos).is(FluidTags.WATER));
        BlockState flower = ModBlocks.BLOCKS_BY_ID.get(flowerId).get().defaultBlockState()
                .setValue(PuyaPartBlock.WATERLOGGED, level.getFluidState(flowerPos).is(FluidTags.WATER));

        level.setBlock(origin, base, 2);
        level.setBlock(trunkPos, trunk, 2);
        level.setBlock(flowerPos, flower, 2);
        return true;
    }

    private boolean placeGiantPuya(
            WorldGenLevel level,
            BlockPos origin,
            BlockState rootState,
            GiantPuyaBlock giant
    ) {
        if (!rootState.canSurvive(level, origin) || !isGiantReplaceable(level.getBlockState(origin))) {
            return false;
        }
        for (int part = 1; part <= 6; part++) {
            if (!isGiantReplaceable(level.getBlockState(origin.above(part)))) {
                return false;
            }
        }

        level.setBlock(origin, rootState.setValue(GiantPuyaBlock.PART, 0), 2);
        for (int part = 1; part <= 6; part++) {
            level.setBlock(
                    origin.above(part),
                    giant.defaultBlockState().setValue(GiantPuyaBlock.PART, part),
                    2
            );
        }
        return true;
    }

    private static BlockPos offsetGaussian(
            BlockPos origin,
            RandomSource random,
            double horizontalDeviation,
            double verticalDeviation,
            int horizontalLimit,
            int verticalLimit
    ) {
        int x = Mth.clamp((int) Math.round(random.nextGaussian() * horizontalDeviation), -horizontalLimit, horizontalLimit);
        int y = Mth.clamp((int) Math.round(random.nextGaussian() * verticalDeviation), -verticalLimit, verticalLimit);
        int z = Mth.clamp((int) Math.round(random.nextGaussian() * horizontalDeviation), -horizontalLimit, horizontalLimit);
        return origin.offset(x, y, z);
    }

    private static boolean canContainWater(WorldGenLevel level, BlockPos pos) {
        return level.getBlockState(pos).isAir() || level.getFluidState(pos).is(FluidTags.WATER);
    }

    private static boolean isGiantReplaceable(BlockState state) {
        return state.isAir()
                || state.is(Blocks.SHORT_GRASS)
                || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.FERN)
                || state.is(Blocks.LARGE_FERN)
                || state.is(Blocks.DEAD_BUSH)
                || state.is(Blocks.SNOW);
    }
}
