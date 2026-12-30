package com.absolutelynotxine.boh.registry;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.common.brewing.IBrewingRecipe;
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
            BrewingRecipeRegistry.addRecipe(new GillsBrewingRecipe(
                    ModItems.CONTENT_ITEMS.get("raw_dunkleosteus_gills").get(),
                    Potions.WATER_BREATHING
            ));
            BrewingRecipeRegistry.addRecipe(new GillsBrewingRecipe(
                    ModItems.CONTENT_ITEMS.get("cooked_dunkleosteus_gills").get(),
                    Potions.LONG_WATER_BREATHING
            ));
        });
    }

    private static final class GillsBrewingRecipe implements IBrewingRecipe {
        private final Item ingredient;
        private final Potion output;

        private GillsBrewingRecipe(Item ingredient, Potion output) {
            this.ingredient = ingredient;
            this.output = output;
        }

        @Override
        public boolean isInput(ItemStack input) {
            return input.is(Items.POTION) && PotionUtils.getPotion(input) == Potions.AWKWARD;
        }

        @Override
        public boolean isIngredient(ItemStack stack) {
            return stack.is(this.ingredient);
        }

        @Override
        public ItemStack getOutput(ItemStack input, ItemStack ingredient) {
            return PotionUtils.setPotion(new ItemStack(Items.POTION), this.output);
        }
    }
}
