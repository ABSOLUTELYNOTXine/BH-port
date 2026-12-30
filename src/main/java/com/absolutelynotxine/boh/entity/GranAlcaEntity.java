package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.entity.control.CreatureSwimmingMoveControl;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;

public final class GranAlcaEntity extends GroundCreatureEntity {
    public GranAlcaEntity(EntityType<? extends GranAlcaEntity> type, Level level) {
        super(type, level);
        this.moveControl = new CreatureSwimmingMoveControl(this, 45, 7, 0.95F, 0.8F, true, 5.0F);
    }

    private int nextFoodSearch;

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || this.isOrderedToSit()
                || this.tickCount < this.nextFoodSearch) {
            return;
        }

        this.nextFoodSearch = this.tickCount + 10;
        ItemEntity food = this.level().getEntitiesOfClass(
                ItemEntity.class,
                this.getBoundingBox().inflate(8.0D),
                item -> this.isFishFood(item.getItem())
        ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);

        if (food == null) {
            return;
        }

        if (this.distanceToSqr(food) > 4.0D) {
            this.getNavigation().moveTo(food, 1.0D);
            return;
        }

        this.getNavigation().stop();
        ItemStack stack = food.getItem();
        if (stack.getCount() <= 1) {
            food.discard();
        } else {
            stack.shrink(1);
            food.setItem(stack);
        }
        this.heal(4.0F);

        if (!this.isTame()) {
            Player owner = this.level().getEntitiesOfClass(
                    Player.class,
                    this.getBoundingBox().inflate(16.0D),
                    player -> player.isAlive()
                            && !player.isSpectator()
                            && this.distanceToSqr(player) >= 25.0D
                            && this.distanceToSqr(player) <= 256.0D
            ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);

            if (owner != null && this.random.nextFloat() < (1.0F / 6.0F)) {
                this.tame(owner);
                this.setTarget(null);
                this.setOrderedToSit(true);
            }
        }
    }

    private boolean isFishFood(ItemStack stack) {
        return stack.is(Items.COD)
                || stack.is(Items.SALMON)
                || stack.is(Items.TROPICAL_FISH)
                || stack.is(Items.PUFFERFISH)
                || stack.is(Items.COOKED_COD)
                || stack.is(Items.COOKED_SALMON)
                || stack.is(ModItems.CONTENT_ITEMS.get("raw_small_fish_meat").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("cooked_small_fish_meat").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("raw_medium_fish_meat").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("cooked_medium_fish_meat").get());
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        AmphibiousPathNavigation navigation = new AmphibiousPathNavigation(this, level);
        navigation.setCanFloat(true);
        return navigation;
    }
}
