package com.notxine.boh;

import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;

public final class BHToolTier implements Tier {
    private final int uses;
    private final int enchantmentValue;

    public BHToolTier(int uses, int enchantmentValue) {
        this.uses = Math.max(1, uses);
        this.enchantmentValue = Math.max(0, enchantmentValue);
    }

    @Override
    public int getUses() {
        return uses;
    }

    @Override
    public float getSpeed() {
        return 6.0F;
    }

    @Override
    public float getAttackDamageBonus() {
        return 0.0F;
    }

    @Override
    public int getLevel() {
        return 2;
    }

    @Override
    public int getEnchantmentValue() {
        return enchantmentValue;
    }

    @Override
    public Ingredient getRepairIngredient() {
        return Ingredient.EMPTY;
    }
}
