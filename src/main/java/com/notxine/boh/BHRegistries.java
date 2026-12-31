package com.notxine.boh;

import com.notxine.boh.generated.BHGeneratedCatalog;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.Map;

public final class BHRegistries {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, BHMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, BHMod.MOD_ID);
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, BHMod.MOD_ID);

    public static final Map<String, RegistryObject<EntityType<BHCreatureEntity>>> ENTITIES = new LinkedHashMap<>();
    public static final Map<String, RegistryObject<EntityType<BHThrownEggEntity>>> PROJECTILES = new LinkedHashMap<>();
    public static final Map<String, RegistryObject<EntityType<BHIncubatingEggEntity>>> INCUBATING_EGGS = new LinkedHashMap<>();
    public static final Map<String, RegistryObject<Item>> REGISTERED_ITEMS = new LinkedHashMap<>();
    public static final Map<String, RegistryObject<Block>> REGISTERED_BLOCKS = new LinkedHashMap<>();

    static {
        for (BHGeneratedCatalog.EntitySpec spec : BHGeneratedCatalog.ENTITIES) {
            if (spec.projectile()) {
                PROJECTILES.put(spec.id(), ENTITY_TYPES.register(spec.id(), () ->
                        EntityType.Builder.<BHThrownEggEntity>of(BHThrownEggEntity::new, MobCategory.MISC)
                                .sized(Math.max(0.125F, spec.width()), Math.max(0.125F, spec.height()))
                                .clientTrackingRange(4)
                                .updateInterval(10)
                                .build(spec.id())));
            } else if (spec.incubatingEgg()) {
                INCUBATING_EGGS.put(spec.id(), ENTITY_TYPES.register(spec.id(), () ->
                        EntityType.Builder.<BHIncubatingEggEntity>of(BHIncubatingEggEntity::new, MobCategory.MISC)
                                .sized(Math.max(0.25F, spec.width()), Math.max(0.25F, spec.height()))
                                .clientTrackingRange(8)
                                .build(spec.id())));
            } else {
                ENTITIES.put(spec.id(), ENTITY_TYPES.register(spec.id(), () ->
                        EntityType.Builder.of(BHCreatureEntity::new, category(spec.category()))
                                .sized(Math.max(0.25F, spec.width()), Math.max(0.25F, spec.height()))
                                .clientTrackingRange(10)
                                .build(spec.id())));
            }
        }

        for (BHGeneratedCatalog.BlockSpec spec : BHGeneratedCatalog.BLOCKS) {
            BlockBehaviour.Properties properties = BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .friction(Math.max(0.01F, Math.min(1.0F, spec.friction())));
            if (spec.hardness() <= 0.0F) {
                properties = properties.instabreak();
            } else {
                properties = properties.strength(spec.hardness(), Math.max(0.0F, spec.resistance()));
            }
            if (spec.noCollision()) {
                properties = properties.noCollission().noOcclusion();
            }
            if (spec.eggBlock() && "baluar_egg".equals(spec.id())) {
                properties = properties.randomTicks();
            }
            BlockBehaviour.Properties finalProperties = properties;
            REGISTERED_BLOCKS.put(spec.id(), BLOCKS.register(spec.id(), () -> {
                if (spec.pebasiconchaEggs()) {
                    return new BHPebasiconchaEggBlock(finalProperties);
                }
                String blockId = spec.id();
                if ("both:cattail_bottom".equals(blockId)) {
                    return new BHMultiBlockPlantBlock(finalProperties,
                            new String[] {"both:cattail_bottom", "both:cattail_top"}, 0);
                }
                if ("both:cattail_top".equals(blockId)) {
                    return new BHMultiBlockPlantBlock(finalProperties,
                            new String[] {"both:cattail_bottom", "both:cattail_top"}, 1);
                }
                if ("both:puya_alpestris_base".equals(blockId)) {
                    return new BHMultiBlockPlantBlock(finalProperties,
                            new String[] {"both:puya_alpestris_base", "both:puya_alpestris_trunk", "both:puya_alpestris"}, 0);
                }
                if ("both:puya_alpestris_trunk".equals(blockId)) {
                    return new BHMultiBlockPlantBlock(finalProperties,
                            new String[] {"both:puya_alpestris_base", "both:puya_alpestris_trunk", "both:puya_alpestris"}, 1);
                }
                if ("both:puya_alpestris".equals(blockId)) {
                    return new BHMultiBlockPlantBlock(finalProperties,
                            new String[] {"both:puya_alpestris_base", "both:puya_alpestris_trunk", "both:puya_alpestris"}, 2);
                }
                if ("both:golden_puya_alpestris_base".equals(blockId)) {
                    return new BHMultiBlockPlantBlock(finalProperties,
                            new String[] {"both:golden_puya_alpestris_base", "both:golden_puya_alpestris_trunk", "both:golden_puya_alpestris"}, 0);
                }
                if ("both:golden_puya_alpestris_trunk".equals(blockId)) {
                    return new BHMultiBlockPlantBlock(finalProperties,
                            new String[] {"both:golden_puya_alpestris_base", "both:golden_puya_alpestris_trunk", "both:golden_puya_alpestris"}, 1);
                }
                if ("both:golden_puya_alpestris".equals(blockId)) {
                    return new BHMultiBlockPlantBlock(finalProperties,
                            new String[] {"both:golden_puya_alpestris_base", "both:golden_puya_alpestris_trunk", "both:golden_puya_alpestris"}, 2);
                }
                if (spec.slimeTrail()) {
                    return new BHSlimyTrailBlock(finalProperties);
                }
                if (spec.giantPuya()) {
                    return new BHGiantPuyaBlock(finalProperties);
                }
                if (spec.eggBlock()) {
                    return new BHEggBlock(finalProperties, spec.id());
                }
                return new Block(finalProperties);
            }));
        }

        for (BHGeneratedCatalog.ItemSpec spec : BHGeneratedCatalog.ITEMS) {
            REGISTERED_ITEMS.put(spec.id(), ITEMS.register(spec.id(), () -> {
                Item.Properties properties = new Item.Properties().stacksTo(Math.max(1, Math.min(64, spec.stack())));
                if (spec.nutrition() > 0) {
                    FoodProperties food = new FoodProperties.Builder()
                            .nutrition(spec.nutrition())
                            .saturationMod(Math.max(0.0F, spec.saturation()))
                            .build();
                    properties = properties.food(food);
                }

                if (!spec.projectileEntity().isEmpty() && PROJECTILES.containsKey(spec.projectileEntity())) {
                    return new BHTossableEggItem(properties, spec.projectileEntity());
                }

                if (spec.fishFlask()) {
                    return new BHSlovenicusFlaskItem(properties);
                }

                if (!spec.bucketEntity().isEmpty()) {
                    return new BHCreatureBucketItem(properties, spec.bucketEntity(),
                            spec.bucketOnlyBaby(), spec.bucketPlacesWater());
                }

                if (!spec.entityTarget().isEmpty()) {
                    return new BHEntityPlacerItem(properties, spec.entityTarget());
                }

                if (!spec.blockTarget().isEmpty()) {
                    RegistryObject<Block> target = REGISTERED_BLOCKS.get(spec.blockTarget());
                    if (target != null) {
                        return new BlockItem(target.get(), properties);
                    }
                }

                if (spec.attackDamage() > 0.0F) {
                    int durability = Math.max(1, spec.durability());
                    BHToolTier tier = new BHToolTier(durability, spec.enchantability());
                    return new SwordItem(tier, Math.round(spec.attackDamage()), -2.4F, properties);
                }

                if (spec.durability() > 0) {
                    properties = properties.durability(spec.durability());
                }
                return new Item(properties);
            }));
        }

        for (BHGeneratedCatalog.EntitySpec spec : BHGeneratedCatalog.ENTITIES) {
            if (spec.spawnable()) {
                String spawnEggId = spec.id() + "_spawn_egg";
                if (!REGISTERED_ITEMS.containsKey(spawnEggId)) {
                    REGISTERED_ITEMS.put(spawnEggId, ITEMS.register(spawnEggId, () ->
                            new ForgeSpawnEggItem(() -> ENTITIES.get(spec.id()).get(),
                                    0x78634A, 0xD8C49A, new Item.Properties())));
                }
            }
        }

        for (BHGeneratedCatalog.BlockSpec spec : BHGeneratedCatalog.BLOCKS) {
            if (spec.placeable() && !REGISTERED_ITEMS.containsKey(spec.id())) {
                REGISTERED_ITEMS.put(spec.id(), ITEMS.register(spec.id(), () ->
                        new BlockItem(REGISTERED_BLOCKS.get(spec.id()).get(), new Item.Properties())));
            }
        }
    }

    private BHRegistries() {
    }

    private static MobCategory category(String category) {
        try {
            return MobCategory.valueOf(category);
        } catch (IllegalArgumentException ignored) {
            return MobCategory.CREATURE;
        }
    }

    public static void register(IEventBus modBus) {
        ENTITY_TYPES.register(modBus);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
    }
}
