package com.absolutelynotxine.boh.event;

import com.absolutelynotxine.boh.entity.DodoEntity;
import com.absolutelynotxine.boh.entity.FertileDodoEggEntity;
import com.absolutelynotxine.boh.entity.GallimimusEggEntity;
import com.absolutelynotxine.boh.entity.GallimimusEntity;
import com.absolutelynotxine.boh.entity.PebasiconchaEntity;
import com.absolutelynotxine.boh.entity.ArchelonEntity;
import net.minecraft.core.registries.BuiltInRegistries;
import com.absolutelynotxine.boh.registry.ModBlocks;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.living.BabyEntitySpawnEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "boh", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CreatureBreedingEvents {
    private CreatureBreedingEvents() {
    }

    @SubscribeEvent
    public static void onBabySpawn(BabyEntitySpawnEvent event) {
        Mob first = event.getParentA();
        Mob second = event.getParentB();
        if (!(first.level() instanceof ServerLevel level)) {
            return;
        }

        if (first instanceof DodoEntity && second instanceof DodoEntity) {
            FertileDodoEggEntity egg = ModEntityTypes.FERTILE_DODO_EGG.get().create(level);
            if (egg == null) {
                return;
            }

            egg.moveTo(
                    (first.getX() + second.getX()) * 0.5D,
                    Math.max(first.getY(), second.getY()) + 0.15D,
                    (first.getZ() + second.getZ()) * 0.5D,
                    first.getYRot(),
                    0.0F
            );
            event.setCanceled(true);
            level.addFreshEntity(egg);
            return;
        }

        if (first instanceof GallimimusEntity && second instanceof GallimimusEntity) {
            GallimimusEggEntity egg = ModEntityTypes.GALLIMIMUS_EGG_ENTITY.get().create(level);
            if (egg == null) {
                return;
            }

            egg.moveTo(
                    (first.getX() + second.getX()) * 0.5D,
                    Math.max(first.getY(), second.getY()) + 0.15D,
                    (first.getZ() + second.getZ()) * 0.5D,
                    first.getYRot(),
                    0.0F
            );
            event.setCanceled(true);
            level.addFreshEntity(egg);
            return;
        }

        String firstType = BuiltInRegistries.ENTITY_TYPE.getKey(first.getType()).getPath();
        String secondType = BuiltInRegistries.ENTITY_TYPE.getKey(second.getType()).getPath();

        if (firstType.equals(secondType)) {
            String eggId = switch (firstType) {
                case "ara" -> "ara_erythrocephala_egg";
                case "huehuecanauhtlus" -> "huehuecanauhtlus_egg";
                case "ichtyornis" -> "ichtyornis_egg";
                case "lambeosaurus" -> "lambeosaurus_egg";
                case "maip" -> "maip_egg";
                case "microraptor" -> "microraptor_egg";
                case "postosuchus" -> "postosuchus_egg";
                case "hutaraptor" -> "hutaraptor_egg";
                case "stenonichus" -> "stenonichus_egg";
                case "gran_alca" -> "gran_alca_egg";
                default -> null;
            };
            if (eggId != null) {
                event.setCanceled(true);
                spawnEgg(level, first, second, eggId);
                return;
            }
        }

        if (first instanceof ArchelonEntity firstArchelon && second instanceof ArchelonEntity secondArchelon) {
            ArchelonEntity gestatingParent = !firstArchelon.isPregnant()
                    ? firstArchelon
                    : !secondArchelon.isPregnant() ? secondArchelon : null;
            if (gestatingParent != null) {
                event.setCanceled(true);
                gestatingParent.setPregnant(true);
            }
            return;
        }

        if (firstType.equals("baluar") && secondType.equals("baluar")) {
            BlockPos spot = findEggSpot(level, first, second, java.util.Set.of("dirt", "grass_block", "sand"), 10);
            if (spot != null) {
                event.setCanceled(true);
                level.setBlock(spot, ModBlocks.BLOCKS_BY_ID.get("baluar_egg").get().defaultBlockState(), 3);
            }
            return;
        }

        if (first instanceof PebasiconchaEntity && second instanceof PebasiconchaEntity) {
            BlockPos spot = findEggSpot(level, first, second);
            if (spot != null) {
                event.setCanceled(true);
                level.setBlock(
                        spot,
                        ModBlocks.BLOCKS_BY_ID.get("pebasiconcha_eggs").get().defaultBlockState(),
                        3
                );
            }
        }
    }

    private static void spawnEgg(ServerLevel level, Mob first, Mob second, String itemId) {
        var item = com.absolutelynotxine.boh.registry.ModItems.CONTENT_ITEMS.get(itemId);
        if (item == null) {
            return;
        }

        net.minecraft.world.entity.item.ItemEntity egg = new net.minecraft.world.entity.item.ItemEntity(
                level,
                (first.getX() + second.getX()) * 0.5D,
                Math.max(first.getY(), second.getY()) + 0.2D,
                (first.getZ() + second.getZ()) * 0.5D,
                new net.minecraft.world.item.ItemStack(item.get())
        );
        egg.setDefaultPickUpDelay();
        level.addFreshEntity(egg);
    }

    private static BlockPos findEggSpot(ServerLevel level, Mob first, Mob second) {
        return findEggSpot(level, first, second, null);
    }

    private static BlockPos findEggSpot(ServerLevel level, Mob first, Mob second, java.util.Set<String> allowedBlocks) {
        return findEggSpot(level, first, second, allowedBlocks, 2);
    }

    private static BlockPos findEggSpot(
            ServerLevel level,
            Mob first,
            Mob second,
            java.util.Set<String> allowedBlocks,
            int maxRadius
    ) {
        BlockPos center = BlockPos.containing(
                (first.getX() + second.getX()) * 0.5D,
                (first.getY() + second.getY()) * 0.5D,
                (first.getZ() + second.getZ()) * 0.5D
        );

        for (int radius = 0; radius <= maxRadius; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.abs(x) != radius && Math.abs(z) != radius && radius != 0) {
                        continue;
                    }

                    for (int y : new int[]{0, 1, -1, 2, -2, 3, -3}) {
                        BlockPos pos = center.offset(x, y, z);
                        BlockState above = level.getBlockState(pos);
                        BlockState below = level.getBlockState(pos.below());
                        if (!above.isAir() || below.isAir() || !below.isSolid() || !below.getFluidState().isEmpty()) {
                            continue;
                        }

                        String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK
                                .getKey(below.getBlock()).getPath();
                        if (name.matches(".*(leaves|carpet|slab|stairs|fence|wall|pane|trapdoor|chest|snow|ice|web|vine).*")) {
                            continue;
                        }
                        if (allowedBlocks != null && !allowedBlocks.contains(name)) {
                            continue;
                        }
                        return pos;
                    }
                }
            }
        }
        return null;
    }
}
