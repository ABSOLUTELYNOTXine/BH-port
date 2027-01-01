package com.absolutelynotxine.boh.worldgen;

import com.absolutelynotxine.boh.registry.CattailBottomBlock;
import com.absolutelynotxine.boh.registry.CattailTopBlock;
import com.absolutelynotxine.boh.registry.GiantPuyaBlock;
import com.absolutelynotxine.boh.registry.LeefructusBlock;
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
import net.minecraft.world.level.levelgen.Heightmap;

public final class MultiBlockPlantFeature extends Feature<SimpleBlockConfiguration> {
    public MultiBlockPlantFeature() {
        super(SimpleBlockConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<SimpleBlockConfiguration> context) {
        BlockState sampleState = context.config().toPlace().getState(context.random(), context.origin());
        Block sampleBlock = sampleState.getBlock();

        if (sampleBlock instanceof LeefructusBlock) {
            return this.scatterLeefructus(context);
        }
        if (sampleBlock instanceof CattailBottomBlock) {
            return this.scatterCattails(context);
        }
        if (sampleBlock instanceof PuyaBaseBlock) {
            return this.scatterPuya(context);
        }
        if (sampleBlock instanceof GiantPuyaBlock giant) {
            return this.placeGiantPuyaCluster(context, sampleState, giant);
        }
        return false;
    }

    private boolean scatterLeefructus(FeaturePlaceContext<SimpleBlockConfiguration> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        boolean placedAny = false;
        BlockPos scatterOrigin = featureRuleOrigin(level, context.origin(), random);
        for (int i = 0; i < 64; i++) {
            BlockPos pos = offsetGaussian(scatterOrigin, random, 1.0D, 2.0D, 2, 4);
            BlockState state = context.config().toPlace().getState(random, pos);
            if (!(state.getBlock() instanceof LeefructusBlock)
                    || !level.getBlockState(pos).isAir()
                    || !state.canSurvive(level, pos)) {
                continue;
            }
            placedAny |= level.setBlock(pos, state, 2);
        }
        return placedAny;
    }

    private boolean scatterCattails(FeaturePlaceContext<SimpleBlockConfiguration> context) {
        RandomSource random = context.random();
        int attempts = Mth.nextInt(random, 3, 6);
        BlockPos scatterOrigin = featureRuleOrigin(context.level(), context.origin(), random);
        boolean placedAny = false;
        for (int i = 0; i < attempts; i++) {
            BlockPos pos = offsetGaussian(scatterOrigin, random, 2.5D, 0.5D, 5, 1);
            BlockState state = context.config().toPlace().getState(random, pos);
            placedAny |= this.placeCattail(context.level(), pos, state);
        }
        return placedAny;
    }

    private boolean scatterPuya(FeaturePlaceContext<SimpleBlockConfiguration> context) {
        RandomSource random = context.random();
        int attempts = Mth.nextInt(random, 2, 4);
        BlockPos scatterOrigin = featureRuleOrigin(context.level(), context.origin(), random);
        boolean placedAny = false;
        for (int i = 0; i < attempts; i++) {
            BlockPos pos = offsetGaussian(scatterOrigin, random, 2.5D, 0.5D, 5, 1);
            BlockState state = context.config().toPlace().getState(random, pos);
            String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
            placedAny |= this.placePuya(context.level(), pos, state, id.equals("golden_puya_base"));
        }
        return placedAny;
    }

    private boolean placeCattail(WorldGenLevel level, BlockPos target, BlockState rootState) {
        if (!(rootState.getBlock() instanceof CattailBottomBlock)) {
            return false;
        }
        BlockPos origin = findPlantSurface(level, target, rootState, 1);
        if (origin == null) {
            return false;
        }
        BlockPos topPos = origin.above();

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

    private boolean placePuya(WorldGenLevel level, BlockPos target, BlockState rootState, boolean golden) {
        if (!(rootState.getBlock() instanceof PuyaBaseBlock)) {
            return false;
        }
        BlockPos origin = findPlantSurface(level, target, rootState, 2);
        if (origin == null) {
            return false;
        }
        BlockPos trunkPos = origin.above();
        BlockPos flowerPos = origin.above(2);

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

    private boolean placeGiantPuyaCluster(
            FeaturePlaceContext<SimpleBlockConfiguration> context,
            BlockState rootState,
            GiantPuyaBlock giant
    ) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        BlockPos origin = context.origin();
        BlockPos center = findGiantPuyaSurface(level, origin, rootState);
        if (center == null || !placeGiantPuya(level, center, rootState, giant)) {
            return false;
        }

        int totalStalks = Mth.nextInt(random, 3, 5);
        for (int i = 1; i < totalStalks; i++) {
            int distance = Mth.nextInt(random, 2, 4);
            int crossOffset = Mth.nextInt(random, -2, 2);
            int verticalOffset = random.nextInt(2);
            int dx;
            int dz;
            switch (random.nextInt(4)) {
                case 0 -> {
                    dx = distance;
                    dz = crossOffset;
                }
                case 1 -> {
                    dx = -distance;
                    dz = crossOffset;
                }
                case 2 -> {
                    dx = crossOffset;
                    dz = distance;
                }
                default -> {
                    dx = crossOffset;
                    dz = -distance;
                }
            }

            BlockPos target = origin.offset(dx, verticalOffset, dz);
            BlockPos side = findGiantPuyaSurface(level, target, rootState);
            if (side != null) {
                placeGiantPuya(level, side, rootState, giant);
            }
        }
        return true;
    }

    private static BlockPos findGiantPuyaSurface(
            WorldGenLevel level,
            BlockPos target,
            BlockState rootState
    ) {
        for (int distance = 0; distance <= 3; distance++) {
            BlockPos below = target.below(distance);
            if (canPlaceGiantPuyaAt(level, below, rootState)) {
                return below;
            }
            if (distance > 0) {
                BlockPos above = target.above(distance);
                if (canPlaceGiantPuyaAt(level, above, rootState)) {
                    return above;
                }
            }
        }
        return null;
    }

    private static boolean canPlaceGiantPuyaAt(
            WorldGenLevel level,
            BlockPos origin,
            BlockState rootState
    ) {
        if (!isGiantReplaceable(level.getBlockState(origin))
                || !rootState.canSurvive(level, origin)) {
            return false;
        }
        for (int part = 1; part <= 6; part++) {
            if (!isGiantReplaceable(level.getBlockState(origin.above(part)))) {
                return false;
            }
        }
        return true;
    }

    private boolean placeGiantPuya(
            WorldGenLevel level,
            BlockPos origin,
            BlockState rootState,
            GiantPuyaBlock giant
    ) {
        if (!canPlaceGiantPuyaAt(level, origin, rootState)) {
            return false;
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

    private static BlockPos featureRuleOrigin(
            WorldGenLevel level,
            BlockPos origin,
            RandomSource random
    ) {
        int surfaceHeight = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, origin.getX(), origin.getZ());
        int maximumY = Math.max(surfaceHeight * 2, 0);
        return new BlockPos(origin.getX(), random.nextInt(maximumY + 1), origin.getZ());
    }

    private static BlockPos findPlantSurface(
            WorldGenLevel level,
            BlockPos target,
            BlockState rootState,
            int height
    ) {
        for (int distance = 0; distance <= 3; distance++) {
            if (distance == 0) {
                if (canPlacePlantAt(level, target, rootState, height)) {
                    return target;
                }
                continue;
            }
            BlockPos below = target.below(distance);
            if (canPlacePlantAt(level, below, rootState, height)) {
                return below;
            }
            BlockPos above = target.above(distance);
            if (canPlacePlantAt(level, above, rootState, height)) {
                return above;
            }
        }
        return null;
    }

    private static boolean canPlacePlantAt(
            WorldGenLevel level,
            BlockPos origin,
            BlockState rootState,
            int height
    ) {
        if (!canContainWater(level, origin) || !rootState.canSurvive(level, origin)) {
            return false;
        }
        for (int part = 1; part <= height; part++) {
            if (!canContainWater(level, origin.above(part))) {
                return false;
            }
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
                || state.is(Blocks.GRASS)
                || state.is(Blocks.TALL_GRASS)
                || state.is(Blocks.FERN)
                || state.is(Blocks.LARGE_FERN)
                || state.is(Blocks.DEAD_BUSH)
                || state.is(Blocks.SNOW);
    }
}
