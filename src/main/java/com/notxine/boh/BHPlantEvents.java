package com.notxine.boh;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;

@Mod.EventBusSubscriber(modid = BHMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BHPlantEvents {
    private static final Map<String, String[]> PLANT_SEGMENTS = Map.of(
            "cattail_bottom", new String[] {"cattail_bottom", "cattail_top"},
            "puya_alpestris_base", new String[] {"puya_alpestris_base", "puya_alpestris_trunk", "puya_alpestris"},
            "golden_puya_alpestris_base", new String[] {
                    "golden_puya_alpestris_base", "golden_puya_alpestris_trunk", "golden_puya_alpestris"
            }
    );

    private BHPlantEvents() {
    }

    @SubscribeEvent
    public static void placePlant(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide) {
            return;
        }

        BlockState placed = event.getPlacedBlock();
        BlockPos origin = event.getPos();
        String id = BuiltInRegistries.BLOCK.getKey(placed.getBlock()).getPath();

        if (placed.getBlock() instanceof BHGiantPuyaBlock giantBlock) {
            if (placed.getValue(BHGiantPuyaBlock.PART) != 0) {
                return;
            }
            for (int i = 1; i < 7; i++) {
                if (!level.getBlockState(origin.above(i)).isAir()) {
                    event.setCanceled(true);
                    return;
                }
            }
            for (int i = 1; i < 7; i++) {
                level.setBlock(origin.above(i), giantBlock.defaultBlockState().setValue(BHGiantPuyaBlock.PART, i), 3);
            }
            return;
        }

        String[] segments = PLANT_SEGMENTS.get(id);
        if (segments == null || segments.length < 2) {
            return;
        }
        for (int i = 1; i < segments.length; i++) {
            if (!level.getBlockState(origin.above(i)).isAir()) {
                event.setCanceled(true);
                return;
            }
        }
        for (int i = 1; i < segments.length; i++) {
            var registryObject = BHRegistries.REGISTERED_BLOCKS.get(segments[i]);
            if (registryObject != null) {
                level.setBlock(origin.above(i), registryObject.get().defaultBlockState(), 3);
            }
        }
    }

    @SubscribeEvent
    public static void breakPlant(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof Level level) || level.isClientSide) {
            return;
        }
        BlockState broken = event.getState();
        BlockPos position = event.getPos();
        String id = BuiltInRegistries.BLOCK.getKey(broken.getBlock()).getPath();

        if (broken.getBlock() instanceof BHGiantPuyaBlock) {
            int part = broken.getValue(BHGiantPuyaBlock.PART);
            BlockPos base = position.below(part);
            for (int i = 0; i < 7; i++) {
                BlockPos target = base.above(i);
                if (!target.equals(position) && level.getBlockState(target).getBlock() instanceof BHGiantPuyaBlock) {
                    level.destroyBlock(target, true);
                }
            }
            return;
        }

        String[] segments = null;
        int brokenIndex = -1;
        for (String[] group : PLANT_SEGMENTS.values()) {
            for (int i = 0; i < group.length; i++) {
                if (group[i].equals(id)) {
                    segments = group;
                    brokenIndex = i;
                    break;
                }
            }
            if (segments != null) {
                break;
            }
        }
        if (segments == null) {
            return;
        }

        BlockPos base = position.below(brokenIndex);
        for (int i = 0; i < segments.length; i++) {
            BlockPos target = base.above(i);
            if (target.equals(position)) {
                continue;
            }
            var registryObject = BHRegistries.REGISTERED_BLOCKS.get(segments[i]);
            if (registryObject != null && level.getBlockState(target).is(registryObject.get())) {
                level.destroyBlock(target, true);
            }
        }
    }
}
