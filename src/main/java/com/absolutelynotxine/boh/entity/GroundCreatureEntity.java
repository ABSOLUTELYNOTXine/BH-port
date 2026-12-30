package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.entity.control.SmoothMoveControl;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

public class GroundCreatureEntity extends TamableAnimal {
    private final String species;

    public GroundCreatureEntity(EntityType<? extends GroundCreatureEntity> type, Level level) {
        super(type, level);
        this.species = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
        this.moveControl = new SmoothMoveControl(this, 6.0F);
    }

    @Override
    protected void registerGoals() {
        Item[] food = this.getTemptItems();
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(2, new PanicGoal(this, 1.3D));
        if (this.getBreedingItems().length > 0) {
            this.goalSelector.addGoal(3, new BreedGoal(this, 1.0D));
            this.goalSelector.addGoal(4, new FollowParentGoal(this, 1.1D));
        }
        if (food.length > 0) {
            this.goalSelector.addGoal(5, new TemptGoal(this, 1.1D, Ingredient.of(food), false));
        }
        this.goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.1D, 10.0F, 2.0F, false));
        this.goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.85D));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 7.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createAttributes(20.0D);
    }

    public static AttributeSupplier.Builder createAttributes(double maxHealth) {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, maxHealth)
                .add(Attributes.MOVEMENT_SPEED, 0.24D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Item[] tamingItems = this.getTamingItems();

        if (!this.isTame() && tamingItems.length > 0 && this.canBeTamedAtCurrentAge()
                && this.matches(stack, tamingItems)) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                if (this.random.nextFloat() < this.getTameChance()) {
                    this.tame(player);
                    this.navigation.stop();
                    this.setTarget(null);
                    this.setOrderedToSit(true);
                    this.level().broadcastEntityEvent(this, (byte) 7);
                } else {
                    this.level().broadcastEntityEvent(this, (byte) 6);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (this.isOwnedBy(player) && stack.isEmpty()) {
            if (!this.level().isClientSide) {
                this.setOrderedToSit(!this.isOrderedToSit());
                this.navigation.stop();
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return this.matches(stack, this.getBreedingItems());
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return (AgeableMob) this.getType().create(level);
    }

    protected String getSpecies() {
        return this.species;
    }

    protected boolean matches(ItemStack stack, Item[] items) {
        for (Item item : items) {
            if (stack.is(item)) {
                return true;
            }
        }
        return false;
    }

    protected Item[] getBreedingItems() {
        return switch (this.species) {
            case "baluar" -> new Item[]{Items.SWEET_BERRIES, Items.GLOW_BERRIES};
            case "crab" -> new Item[]{Items.SEAGRASS, Items.KELP};
            case "gallimimus" -> new Item[]{Items.WHEAT_SEEDS, Items.BEETROOT_SEEDS, Items.MELON_SEEDS, Items.PUMPKIN_SEEDS};
            case "gran_alca" -> new Item[]{
                    Items.COD, Items.SALMON, Items.TROPICAL_FISH, Items.PUFFERFISH,
                    Items.COOKED_COD, Items.COOKED_SALMON,
                    ModItems.CONTENT_ITEMS.get("raw_small_fish_meat").get(),
                    ModItems.CONTENT_ITEMS.get("cooked_small_fish_meat").get(),
                    ModItems.CONTENT_ITEMS.get("raw_medium_fish_meat").get(),
                    ModItems.CONTENT_ITEMS.get("cooked_medium_fish_meat").get()
            };
            case "lambeosaurus" -> new Item[]{Items.CARROT, Items.WHEAT, Items.APPLE};
            case "maip", "hutaraptor", "stenonichus", "thylacine" -> new Item[]{Items.BONE};
            case "microraptor" -> new Item[]{
                    Items.WHEAT_SEEDS, Items.PUMPKIN_SEEDS, Items.BEETROOT_SEEDS,
                    Items.MELON_SEEDS, Items.TORCHFLOWER_SEEDS, Items.PITCHER_POD
            };
            case "postosuchus" -> new Item[]{
                    Items.BEEF, Items.PORKCHOP, Items.MUTTON, Items.CHICKEN, Items.RABBIT
            };
            case "pebasiconcha" -> new Item[]{
                    Items.DANDELION, Items.POPPY, Items.BLUE_ORCHID, Items.ALLIUM,
                    Items.AZURE_BLUET, Items.RED_TULIP, Items.ORANGE_TULIP, Items.WHITE_TULIP,
                    Items.PINK_TULIP, Items.OXEYE_DAISY, Items.CORNFLOWER, Items.LILY_OF_THE_VALLEY,
                    Items.WITHER_ROSE, Items.SUNFLOWER, Items.LILAC, Items.ROSE_BUSH,
                    Items.PEONY, Items.TORCHFLOWER, Items.PITCHER_PLANT
            };
            default -> new Item[0];
        };
    }

    protected Item[] getTamingItems() {
        return switch (this.species) {
            case "baluar" -> new Item[]{Items.SWEET_BERRIES, Items.GLOW_BERRIES};
            case "gallimimus" -> new Item[]{Items.GOLDEN_CARROT, Items.GOLDEN_APPLE, Items.MUSHROOM_STEW};
            case "lambeosaurus" -> new Item[]{Items.APPLE, Items.GOLDEN_APPLE, Items.BEETROOT};
            case "microraptor" -> new Item[]{
                    Items.WHEAT_SEEDS, Items.PUMPKIN_SEEDS, Items.BEETROOT_SEEDS,
                    Items.MELON_SEEDS, Items.TORCHFLOWER_SEEDS, Items.PITCHER_POD
            };
            case "hutaraptor" -> new Item[]{
                    Items.RABBIT_FOOT, Items.COOKED_RABBIT, Items.RABBIT, Items.COOKED_CHICKEN, Items.CHICKEN
            };
            case "stenonichus", "thylacine" -> new Item[]{
                    ModItems.CONTENT_ITEMS.get("raw_big_beast_meat").get(),
                    ModItems.CONTENT_ITEMS.get("raw_medium_beast_meat").get(),
                    ModItems.CONTENT_ITEMS.get("raw_small_beast_meat").get(),
                    Items.BEEF, Items.COOKED_BEEF, Items.PORKCHOP, Items.COOKED_PORKCHOP,
                    Items.MUTTON, Items.COOKED_MUTTON, Items.CHICKEN, Items.COOKED_CHICKEN,
                    Items.RABBIT, Items.COOKED_RABBIT
            };
            default -> new Item[0];
        };
    }

    protected boolean canBeTamedAtCurrentAge() {
        return switch (this.species) {
            case "gallimimus", "lambeosaurus", "thylacine" -> this.isBaby();
            default -> true;
        };
    }

    protected float getTameChance() {
        return switch (this.species) {
            case "gallimimus" -> 0.5F;
            default -> 0.7F;
        };
    }

    protected Item[] getTemptItems() {
        List<Item> items = new ArrayList<>();
        for (Item item : this.getBreedingItems()) {
            if (!items.contains(item)) {
                items.add(item);
            }
        }
        for (Item item : this.getTamingItems()) {
            if (!items.contains(item)) {
                items.add(item);
            }
        }
        return items.toArray(Item[]::new);
    }
}
