package com.absolutelynotxine.boh.registry;

import com.absolutelynotxine.boh.item.AraFeatherItem;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import com.absolutelynotxine.boh.item.BestiaryItem;
import com.absolutelynotxine.boh.item.PrehistoricEggItem;
import com.absolutelynotxine.boh.item.SlovenicusFlaskItem;
import com.absolutelynotxine.boh.item.GallimimusEggItem;
import com.absolutelynotxine.boh.item.GoldenPufferfishItem;
import com.absolutelynotxine.boh.item.HuehuecanauhtlusHoofItem;
import net.minecraft.world.item.Tiers;
import com.absolutelynotxine.boh.item.GoldenPufferfishItem;
import com.absolutelynotxine.boh.item.BestiaryItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.MobBucketItem;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, BeastsOfTheHorizon.MOD_ID);

    public static final Map<String, RegistryObject<Item>> CONTENT_ITEMS = registerContentItems();
    public static final Map<String, RegistryObject<Item>> BLOCK_ITEMS = registerBlockItems();
    public static final Map<String, RegistryObject<Item>> SPAWN_EGGS = registerSpawnEggs();

    private ModItems() {
    }

    private static Map<String, RegistryObject<Item>> registerContentItems() {
        Map<String, RegistryObject<Item>> items = new LinkedHashMap<>();
        items.put("apple_on_a_stick", ITEMS.register("apple_on_a_stick", () -> new Item(new Item.Properties())));
        items.put("ara_erythrocephala_egg", ITEMS.register("ara_erythrocephala_egg", () -> new PrehistoricEggItem(new Item.Properties(), ModEntityTypes.ARA)));
        items.put("ara_feather", ITEMS.register("ara_erythrocephala_feather", () -> new AraFeatherItem(new Item.Properties())));
        items.put("archelon_egg_item", ITEMS.register("archelon_egg_item", () -> new net.minecraft.world.item.BlockItem(
                ModBlocks.BLOCKS_BY_ID.get("archelon_egg").get(), new Item.Properties()
        )));
        items.put("archelon_scale_blue", ITEMS.register("archelon_scale_blue", () -> new Item(new Item.Properties())));
        items.put("archelon_scale_red", ITEMS.register("archelon_scale_red", () -> new Item(new Item.Properties())));
        items.put("baluar_egg_item", ITEMS.register("baluar_egg_item", () -> new net.minecraft.world.item.BlockItem(
                ModBlocks.BLOCKS_BY_ID.get("baluar_egg").get(), new Item.Properties()
        )));
        items.put("baluar_feather", ITEMS.register("baluar_feather", () -> new Item(new Item.Properties())));
        items.put("cattail_item", ITEMS.register("cattail_item", () -> new net.minecraft.world.item.BlockItem(
                ModBlocks.BLOCKS_BY_ID.get("cattail_bottom").get(), new Item.Properties()
        )));
        items.put("cooked_baluar_thigh", ITEMS.register("cooked_baluar_thigh", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationMod(0.6F).meat().build()))));
        items.put("cooked_big_beast_meat", ITEMS.register("cooked_big_beast_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(8).saturationMod(1.0F).meat().build()))));
        items.put("cooked_big_fish_meat", ITEMS.register("cooked_big_fish_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(6).saturationMod(0.8F).build()))));
        items.put("cooked_dunkleosteus_gills", ITEMS.register("cooked_dunkleosteus_gills", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationMod(0.6F).build()))));
        items.put("cooked_fish_skewers_with_cod", ITEMS.register("cooked_fish_skewers_with_cod", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(8).saturationMod(0.8F).build()))));
        items.put("cooked_fish_skewers_with_tropical_fish", ITEMS.register("cooked_fish_skewers_with_tropical_fish", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(8).saturationMod(0.8F).build()))));
        items.put("cooked_lambeo_meat", ITEMS.register("cooked_lambeosaurus_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(6).saturationMod(0.8F).meat().build()))));
        items.put("cooked_majungasaurus_tail", ITEMS.register("cooked_majungasaurus_tail", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(8).saturationMod(1.0F).meat().build()))));
        items.put("cooked_medium_beast_meat", ITEMS.register("cooked_medium_beast_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(6).saturationMod(0.8F).meat().build()))));
        items.put("cooked_medium_fish_meat", ITEMS.register("cooked_medium_fish_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationMod(0.6F).build()))));
        items.put("cooked_palaeo", ITEMS.register("cooked_palaeoniscum", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationMod(0.6F).build()))));
        items.put("cooked_small_beast_meat", ITEMS.register("cooked_small_beast_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationMod(0.6F).meat().build()))));
        items.put("cooked_small_fish_meat", ITEMS.register("cooked_small_fish_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationMod(0.4F).build()))));
        items.put("copper_ara_helmet", ITEMS.register("copper_ara_erythrocephala_helmet", () -> new ArmorItem(ArmorMaterials.IRON, ArmorItem.Type.HELMET, new Item.Properties())));
        items.put("diamond_ara_helmet", ITEMS.register("diamond_ara_erythrocephala_helmet", () -> new ArmorItem(ArmorMaterials.DIAMOND, ArmorItem.Type.HELMET, new Item.Properties())));
        items.put("diplocaulus_bucket", ITEMS.register("diplocaulus_bucket", () -> new MobBucketItem(
                ModEntityTypes.DIPLOCAULUS, () -> Fluids.WATER, () -> SoundEvents.BUCKET_EMPTY_FISH,
                new Item.Properties().stacksTo(1)
        )));
        items.put("dodo_egg", ITEMS.register("dodo_egg", () -> new PrehistoricEggItem(new Item.Properties(), ModEntityTypes.DODO)));
        items.put("dodo_feather", ITEMS.register("dodo_feather", () -> new Item(new Item.Properties())));
        items.put("dunkleosteus_bucket", ITEMS.register("dunkleosteus_bucket", () -> new MobBucketItem(
                ModEntityTypes.DUNKLEOSTEUS, () -> Fluids.WATER, () -> SoundEvents.BUCKET_EMPTY_FISH,
                new Item.Properties().stacksTo(1)
        )));
        items.put("gallimimus_egg", ITEMS.register("gallimimus_egg", () -> new GallimimusEggItem(new Item.Properties().stacksTo(16))));
        items.put("gallimimus_feather", ITEMS.register("gallimimus_feather", () -> new Item(new Item.Properties())));
        items.put("gold_ara_helmet", ITEMS.register("gold_ara_erythrocephala_helmet", () -> new ArmorItem(ArmorMaterials.GOLD, ArmorItem.Type.HELMET, new Item.Properties())));
        items.put("clawed_glove", ITEMS.register("clawed_glove", () -> new SwordItem(Tiers.IRON, 4, -2.4F, new Item.Properties().durability(1250))));
        items.put("lambeosaurus_axe", ITEMS.register("lambeosaurus_axe", () -> new AxeItem(Tiers.DIAMOND, 5.0F, -3.0F, new Item.Properties().durability(2045))));
        items.put("maip_claw", ITEMS.register("maip_claw", () -> new Item(new Item.Properties())));
        items.put("hutaraptor_claw", ITEMS.register("hutaraptor_claw", () -> new Item(new Item.Properties())));
        items.put("hutaraptor_dagger", ITEMS.register("hutaraptor_dagger", () -> new SwordItem(Tiers.IRON, 3, -2.4F, new Item.Properties().durability(1250))));
        items.put("sabertooth_harpoon", ITEMS.register("sabertooth_harpoon", () -> new TridentItem(new Item.Properties().durability(350))));
        items.put("stenonichus_claw", ITEMS.register("stenonichus_claw", () -> new Item(new Item.Properties())));
        items.put("golden_pufferfish", ITEMS.register("golden_pufferfish", () -> new GoldenPufferfishItem(new Item.Properties())));
        items.put("golden_puya_item", ITEMS.register("golden_puya_alpestris_item", () -> new net.minecraft.world.item.BlockItem(
                ModBlocks.BLOCKS_BY_ID.get("golden_puya_base").get(), new Item.Properties()
        )));
        items.put("gran_alca_egg", ITEMS.register("gran_alca_egg", () -> new PrehistoricEggItem(new Item.Properties(), ModEntityTypes.GRAN_ALCA)));
        items.put("huehuecanauhtlus_egg", ITEMS.register("huehuecanauhtlus_egg", () -> new PrehistoricEggItem(new Item.Properties(), ModEntityTypes.HUEHUECANUH_TLUS)));
        items.put("huehue_helmet", ITEMS.register("huehuecanauhtlus_helmet", () -> new ArmorItem(ArmorMaterials.IRON, ArmorItem.Type.HELMET, new Item.Properties())));
        items.put("huehue_hoof", ITEMS.register("huehuecanauhtlus_hoof", () -> new HuehuecanauhtlusHoofItem(new Item.Properties())));
        items.put("huehue_scale", ITEMS.register("huehuecanauhtlus_scale", () -> new Item(new Item.Properties())));
        items.put("ichtyornis_egg", ITEMS.register("ichtyornis_egg", () -> new PrehistoricEggItem(new Item.Properties(), ModEntityTypes.ICHTYORNIS)));
        items.put("ichtyornis_feather", ITEMS.register("ichtyornis_feather", () -> new Item(new Item.Properties())));
        items.put("iron_ara_helmet", ITEMS.register("iron_ara_erythrocephala_helmet", () -> new ArmorItem(ArmorMaterials.IRON, ArmorItem.Type.HELMET, new Item.Properties())));
        items.put("lambeosaurus_crest", ITEMS.register("lambeosaurus_crest", () -> new Item(new Item.Properties())));
        items.put("lambeosaurus_egg", ITEMS.register("lambeosaurus_egg", () -> new PrehistoricEggItem(new Item.Properties(), ModEntityTypes.LAMBEOSAURUS)));
        items.put("lambeosaurus_scale", ITEMS.register("lambeosaurus_scale", () -> new Item(new Item.Properties())));
        items.put("libro_guia_item", ITEMS.register("libro_guia_item", () -> new BestiaryItem(new Item.Properties().stacksTo(1))));
        items.put("maip_egg", ITEMS.register("maip_egg", () -> new PrehistoricEggItem(new Item.Properties(), ModEntityTypes.MAIP)));
        items.put("maip_feather", ITEMS.register("maip_feather", () -> new Item(new Item.Properties())));
        items.put("majungasaurus_tail", ITEMS.register("majungasaurus_tail", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(0).saturationMod(0.0F).alwaysEat().build()))));
        items.put("microraptor_egg", ITEMS.register("microraptor_egg", () -> new PrehistoricEggItem(new Item.Properties(), ModEntityTypes.MICRORAPTOR)));
        items.put("micro_feather", ITEMS.register("micro_feather", () -> new Item(new Item.Properties())));
        items.put("netherite_ara_helmet", ITEMS.register("netherite_ara_erythrocephala_helmet", () -> new ArmorItem(ArmorMaterials.NETHERITE, ArmorItem.Type.HELMET, new Item.Properties())));
        items.put("palaeoniscum_bucket", ITEMS.register("palaeoniscum_bucket", () -> new MobBucketItem(
                ModEntityTypes.PALA_EONISCUM, () -> Fluids.WATER, () -> SoundEvents.BUCKET_EMPTY_FISH,
                new Item.Properties().stacksTo(1)
        )));
        items.put("postosuchus_egg", ITEMS.register("postosuchus_egg", () -> new PrehistoricEggItem(new Item.Properties(), ModEntityTypes.POSTOSUCHUS)));
        items.put("pufferfish_on_a_stick", ITEMS.register("pufferfish_on_a_stick", () -> new Item(new Item.Properties())));
        items.put("puya_giant_item", ITEMS.register("puya_giant_item", () -> new net.minecraft.world.item.BlockItem(
                ModBlocks.BLOCKS_BY_ID.get("puya_alpestris_giant").get(), new Item.Properties()
        )));
        items.put("puya_item", ITEMS.register("puya_alpestris_item", () -> new net.minecraft.world.item.BlockItem(
                ModBlocks.BLOCKS_BY_ID.get("puya_base").get(), new Item.Properties()
        )));
        items.put("hutaraptor_egg", ITEMS.register("hutaraptor_egg", () -> new PrehistoricEggItem(new Item.Properties(), ModEntityTypes.HUTARAPTOR)));
        items.put("raptor_feather", ITEMS.register("hutaraptor_feather", () -> new Item(new Item.Properties())));
        items.put("raw_baluar_thigh", ITEMS.register("raw_baluar_thigh", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationMod(0.3F).meat().build()))));
        items.put("raw_big_beast_meat", ITEMS.register("raw_big_beast_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationMod(0.5F).meat().build()))));
        items.put("raw_big_fish_meat", ITEMS.register("raw_big_fish_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationMod(0.4F).build()))));
        items.put("raw_dunkleosteus_gills", ITEMS.register("raw_dunkleosteus_gills", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationMod(0.3F).build()))));
        items.put("raw_fish_skewers_with_cod", ITEMS.register("raw_fish_skewers_with_cod", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationMod(0.4F).build()))));
        items.put("raw_fish_skewers_with_tropical_fish", ITEMS.register("raw_fish_skewers_with_tropical_fish", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationMod(0.4F).build()))));
        items.put("raw_lambeo_meat", ITEMS.register("raw_lambeosaurus_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationMod(0.4F).meat().build()))));
        items.put("raw_medium_beast_meat", ITEMS.register("raw_medium_beast_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(3).saturationMod(0.4F).meat().build()))));
        items.put("raw_medium_fish_meat", ITEMS.register("raw_medium_fish_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationMod(0.3F).build()))));
        items.put("raw_palaeo", ITEMS.register("raw_palaeoniscum", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationMod(0.3F).build()))));
        items.put("raw_small_beast_meat", ITEMS.register("raw_small_beast_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationMod(0.3F).meat().build()))));
        items.put("raw_small_fish_meat", ITEMS.register("raw_small_fish_meat", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(1).saturationMod(0.2F).build()))));
        items.put("saber_bucket", ITEMS.register("sabertooth_salmon_bucket", () -> new MobBucketItem(
                ModEntityTypes.SABERTOOTH_SALMON, () -> Fluids.WATER, () -> SoundEvents.BUCKET_EMPTY_FISH,
                new Item.Properties().stacksTo(1)
        )));
        items.put("sabertooth_salmon_head", ITEMS.register("sabertooth_salmon_head", () -> new Item(new Item.Properties())));
        items.put("sacabambaspis_bucket", ITEMS.register("sacabambaspis_bucket", () -> new MobBucketItem(
                ModEntityTypes.SACABAMBASPIS, () -> Fluids.WATER, () -> SoundEvents.BUCKET_EMPTY_FISH,
                new Item.Properties().stacksTo(1)
        )));
        items.put("slovenicus_frask", ITEMS.register("slovenicus_frask", () -> new SlovenicusFlaskItem(new Item.Properties().stacksTo(1))));
        items.put("slovenicus_tail", ITEMS.register("slovenicus_tail", () -> new Item(new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationMod(0.3F).build()))));
        items.put("stenonichus_egg", ITEMS.register("stenonichus_egg", () -> new PrehistoricEggItem(new Item.Properties(), ModEntityTypes.STENONICHUS)));
        items.put("steno_feather", ITEMS.register("stenonichus_feather", () -> new Item(new Item.Properties())));
        items.put("thoracopterus_bucket", ITEMS.register("thoracopterus_bucket", () -> new MobBucketItem(
                ModEntityTypes.THORACOPTERUS, () -> Fluids.WATER, () -> SoundEvents.BUCKET_EMPTY_FISH,
                new Item.Properties().stacksTo(1)
        )));
        items.put("thyla_fur", ITEMS.register("thylacine_fur", () -> new Item(new Item.Properties())));
        items.put("thyla_treat", ITEMS.register("thylacine_treat", () -> new Item(new Item.Properties())));
        return Map.copyOf(items);
    }

    private static Map<String, RegistryObject<Item>> registerBlockItems() {
        Map<String, RegistryObject<Item>> items = new LinkedHashMap<>();
        java.util.Set<String> internalBlocks = java.util.Set.of(
                "archelon_egg",
                "baluar_egg",
                "cattail_bottom",
                "cattail_top",
                "golden_puya_alpestris",
                "golden_puya_base",
                "golden_puya_trunk",
                "puya_alpestris",
                "puya_base",
                "puya_trunk",
                "puya_alpestris_giant"
        );

        ModBlocks.BLOCKS_BY_ID.forEach((id, block) -> {
            if (internalBlocks.contains(id)) {
                return;
            }
            String itemId = id.startsWith("leefructus_") ? id + "_item" : id;
            items.put(id, ITEMS.register(itemId, () -> new net.minecraft.world.item.BlockItem(block.get(), new Item.Properties())));
        });
        return Map.copyOf(items);
    }

    private static Map<String, RegistryObject<Item>> registerSpawnEggs() {
        Map<String, RegistryObject<Item>> eggs = new LinkedHashMap<>();
        eggs.put("dodo", ITEMS.register("dodo_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.DODO,
                7701323,
                14206882,
                new Item.Properties()
        )));
        eggs.put("dunkleosteus", ITEMS.register("dunkleosteus_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.DUNKLEOSTEUS,
                3491402,
                12102042,
                new Item.Properties()
        )));
        eggs.put("baluar", ITEMS.register("baluar_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.BALUAR,
                7176276,
                10991755,
                new Item.Properties()
        )));
        eggs.put("crab", ITEMS.register("crab_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.CRAB,
                12086600,
                15126432,
                new Item.Properties()
        )));
        eggs.put("gallimimus", ITEMS.register("gallimimus_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.GALLIMIMUS,
                13944230,
                9281448,
                new Item.Properties()
        )));
        eggs.put("gran_alca", ITEMS.register("gran_alca_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.GRAN_ALCA,
                8035230,
                13744253,
                new Item.Properties()
        )));
        eggs.put("lambeosaurus", ITEMS.register("lambeosaurus_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.LAMBEOSAURUS,
                12363866,
                5524027,
                new Item.Properties()
        )));
        eggs.put("maip", ITEMS.register("maip_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.MAIP,
                6974092,
                12890784,
                new Item.Properties()
        )));
        eggs.put("majungasaurus", ITEMS.register("majungasaurus_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.MAJUNGASAURUS,
                7954763,
                10794408,
                new Item.Properties()
        )));
        eggs.put("microraptor", ITEMS.register("microraptor_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.MICRORAPTOR,
                5601864,
                7826268,
                new Item.Properties()
        )));
        eggs.put("pebasiconcha", ITEMS.register("pebasiconcha_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.PEBASICONCHA,
                10185552,
                12959920,
                new Item.Properties()
        )));
        eggs.put("postosuchus", ITEMS.register("postosuchus_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.POSTOSUCHUS,
                10521957,
                8031131,
                new Item.Properties()
        )));
        eggs.put("hutaraptor", ITEMS.register("hutaraptor_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.HUTARAPTOR,
                7701323,
                14206882,
                new Item.Properties()
        )));
        eggs.put("stenonichus", ITEMS.register("stenonichus_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.STENONICHUS,
                3491402,
                12102042,
                new Item.Properties()
        )));
        eggs.put("thylacine", ITEMS.register("thylacine_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.THYLACINE,
                7176276,
                10991755,
                new Item.Properties()
        )));
        eggs.put("anurognathus", ITEMS.register("anurognathus_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.ANUROGNATHUS,
                12086600,
                15126432,
                new Item.Properties()
        )));
        eggs.put("ara", ITEMS.register("ara_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.ARA,
                13944230,
                9281448,
                new Item.Properties()
        )));
        eggs.put("huehuecanauhtlus", ITEMS.register("huehuecanauhtlus_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.HUEHUECANUH_TLUS,
                8035230,
                13744253,
                new Item.Properties()
        )));
        eggs.put("ichtyornis", ITEMS.register("ichtyornis_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.ICHTYORNIS,
                12363866,
                5524027,
                new Item.Properties()
        )));
        eggs.put("archelon", ITEMS.register("archelon_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.ARCHELON,
                6974092,
                12890784,
                new Item.Properties()
        )));
        eggs.put("diplocaulus", ITEMS.register("diplocaulus_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.DIPLOCAULUS,
                7954763,
                10794408,
                new Item.Properties()
        )));
        eggs.put("palaeoniscum", ITEMS.register("palaeoniscum_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.PALA_EONISCUM,
                5601864,
                7826268,
                new Item.Properties()
        )));
        eggs.put("pleciosaurus", ITEMS.register("pleciosaurus_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.PLECIOSAURUS,
                10185552,
                12959920,
                new Item.Properties()
        )));
        eggs.put("sabertooth_salmon", ITEMS.register("sabertooth_salmon_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.SABERTOOTH_SALMON,
                10521957,
                8031131,
                new Item.Properties()
        )));
        eggs.put("sacabambaspis", ITEMS.register("sacabambaspis_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.SACABAMBASPIS,
                7701323,
                14206882,
                new Item.Properties()
        )));
        eggs.put("slovenicus", ITEMS.register("slovenicus_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.SLOVENICUS,
                3491402,
                12102042,
                new Item.Properties()
        )));
        eggs.put("thoracopterus", ITEMS.register("thoracopterus_spawn_egg", () -> new ForgeSpawnEggItem(
                ModEntityTypes.THORACOPTERUS,
                7176276,
                10991755,
                new Item.Properties()
        )));
        return Map.copyOf(eggs);
    }
}
