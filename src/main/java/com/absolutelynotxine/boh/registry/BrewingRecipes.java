package com.absolutelynotxine.boh.registry;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod.EventBusSubscriber(modid = "boh", bus = Mod.EventBusSubscriber.Bus.MOD)
public final class BrewingRecipes {
    private BrewingRecipes() {
    }

    @SubscribeEvent
    public static void register(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            BrewingRecipeRegistry.addRecipe(
                    Ingredient.of(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.AWKWARD)),
                    Ingredient.of(ModItems.CONTENT_ITEMS.get("raw_dunkleosteus_gills").get()),
                    PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER_BREATHING)
            );

            BrewingRecipeRegistry.addRecipe(
                    Ingredient.of(PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.AWKWARD)),
                    Ingredient.of(ModItems.CONTENT_ITEMS.get("cooked_dunkleosteus_gills").get()),
                    PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.LONG_WATER_BREATHING)
            );
        });
    }
}
