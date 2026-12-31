package com.notxine.boh;

import com.notxine.boh.generated.BHGeneratedCatalog;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.SpawnPlacementRegisterEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;

@Mod.EventBusSubscriber(modid = BHMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BHModEvents {
    private BHModEvents() {
    }

    @SubscribeEvent
    public static void registerSpawnPlacements(SpawnPlacementRegisterEvent event) {
        for (BHGeneratedCatalog.EntitySpec spec : BHGeneratedCatalog.ENTITIES) {
            if (!spec.spawnable() || spec.projectile() || spec.incubatingEgg()) {
                continue;
            }
            var registryEntry = BHRegistries.ENTITIES.get(spec.id());
            if (registryEntry == null) {
                continue;
            }
            boolean aquatic = "WATER_CREATURE".equals(spec.category()) || "WATER_AMBIENT".equals(spec.category());
            SpawnPlacements.Type placement = aquatic ? SpawnPlacements.Type.IN_WATER : SpawnPlacements.Type.ON_GROUND;
            Heightmap.Types heightmap = aquatic
                    ? Heightmap.Types.MOTION_BLOCKING
                    : Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
            event.register(
                    registryEntry.get(),
                    placement,
                    heightmap,
                    (entityType, level, reason, pos, random) -> {
                        if (reason == MobSpawnType.NATURAL && "maip".equals(spec.id())
                                && level.getLevel().dimension() == Level.OVERWORLD) {
                            long timeOfDay = Math.floorMod(level.getLevel().getDayTime(), 24000L);
                            if (timeOfDay < 13000L || timeOfDay >= 23000L) {
                                return false;
                            }
                        }

                        if (reason == MobSpawnType.NATURAL && "sacabambaspis".equals(spec.id())
                                && !hasLiveCoralNearby(level, pos)) {
                            return false;
                        }

                        if (aquatic) {
                            return level.getFluidState(pos).is(FluidTags.WATER);
                        }
                        BlockPos below = pos.below();
                        return level.getBlockState(pos).isAir()
                                && level.getBlockState(below).isFaceSturdy(level, below, net.minecraft.core.Direction.UP)
                                && level.getFluidState(pos).isEmpty();
                    },
                    SpawnPlacementRegisterEvent.Operation.REPLACE
            );
        }
    }

    private static boolean hasLiveCoralNearby(net.minecraft.world.level.ServerLevelAccessor level, BlockPos origin) {
        for (int dx = -6; dx <= 6; dx += 2) {
            for (int dz = -6; dz <= 6; dz += 2) {
                for (int dy = -10; dy <= 1; dy++) {
                    BlockPos check = origin.offset(dx, dy, dz);
                    String blockId = BuiltInRegistries.BLOCK.getKey(level.getBlockState(check).getBlock()).getPath();
                    if (blockId.contains("coral") && !blockId.contains("dead_")) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void registerAttributes(EntityAttributeCreationEvent event) {
        for (BHGeneratedCatalog.EntitySpec spec : BHGeneratedCatalog.ENTITIES) {
            RegistryObject<EntityType<BHCreatureEntity>> entity = BHRegistries.ENTITIES.get(spec.id());
            if (entity != null) {
                event.put(entity.get(), BHCreatureEntity.createAttributes(spec).build());
            }
            var eggEntity = BHRegistries.INCUBATING_EGGS.get(spec.id());
            if (eggEntity != null) {
                event.put(eggEntity.get(), BHCreatureEntity.createAttributes(spec).build());
            }
        }
    }
}
