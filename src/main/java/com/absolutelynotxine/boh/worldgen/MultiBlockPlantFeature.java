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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.SimpleBlockConfiguration;
import net.minecraft.world.level.WorldGenLevel;

public final class MultiBlockPlantFeature extends Feature<SimpleBlockConfiguration> {
    public MultiBlockPlantFeature() {
        super(SimpleBlockConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<SimpleBlockConfiguration> context) {
        WorldGenLevel level = context.level();
        BlockPos origin = context.origin();
        BlockState rootState = context.config().toPlace.getState(context.random(), origin);
        Block rootBlock = rootState.getBlock();

        if (!rootState.canSurvive(level, origin)) {
            return false;
        }

        if (rootBlock instanceof CattailBottomBlock) {
            return this.placeCattail(level, origin, rootState);
        }

        if (rootBlock instanceof PuyaBaseBlock) {
            String path = BuiltInRegistries.BLOCK.getKey(rootBlock).getPath();
            boolean golden = path.equals("golden_puya_base");
            return this.placePuya(level, origin, rootState, golden);
        }

        if (rootBlock instanceof GiantPuyaBlock giant) {
            return this.placeGiantPuya(level, origin, rootState, giant);
        }

        return false;
    }

    private boolean placeCattail(WorldGenLevel level, BlockPos origin, BlockState rootState) {
        BlockPos topPos = origin.above();
        if (!canContainWater(level, origin) || !canContainWater(level, topPos)) {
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
        if (!canContainWater(level, origin)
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
