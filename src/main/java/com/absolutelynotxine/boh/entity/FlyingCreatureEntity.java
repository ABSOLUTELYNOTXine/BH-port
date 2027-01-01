package com.absolutelynotxine.boh.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.absolutelynotxine.boh.entity.control.SmoothFlyingMoveControl;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

public class FlyingCreatureEntity extends TamableAnimal {
    private static final EntityDataAccessor<Integer> BEDROCK_SKIN_VARIANT =
            SynchedEntityData.defineId(FlyingCreatureEntity.class, EntityDataSerializers.INT);
    private final String species;

    public FlyingCreatureEntity(EntityType<? extends FlyingCreatureEntity> type, Level level) {
        super(type, level);
        this.species = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
        this.moveControl = new SmoothFlyingMoveControl(this, 12, true, this.getTurnRate());
        this.setNoGravity(true);
        int variantCount = this.getBedrockSkinVariantCount();
        if (!level.isClientSide && variantCount > 1) {
            this.entityData.set(BEDROCK_SKIN_VARIANT, this.random.nextInt(variantCount));
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(BEDROCK_SKIN_VARIANT, 0);
    }

    public int getBedrockSkinVariant() {
        return this.entityData.get(BEDROCK_SKIN_VARIANT);
    }

    private int getBedrockSkinVariantCount() {
        return switch (this.species) {
            case "anurognathus", "ichtyornis" -> 3;
            default -> 1;
        };
    }

    private float getTurnRate() {
        return switch (this.species) {
            case "huehuecanauhtlus" -> 3.5F;
            case "ara", "ichtyornis", "anurognathus" -> 7.0F;
            default -> 5.0F;
        };
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new FlyingPathNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        Item[] food = this.getTemptItems();
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(2, new PanicGoal(this, 1.4D));
        if (this.getBreedingItems().length > 0) {
            this.goalSelector.addGoal(3, new BreedGoal(this, 1.0D));
            this.goalSelector.addGoal(4, new FollowParentGoal(this, 1.1D));
        }
        if (food.length > 0) {
            this.goalSelector.addGoal(5, new TemptGoal(this, 1.1D, Ingredient.of(food), false));
        }
        this.goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.1D, 10.0F, 2.0F, false));
        this.goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createAttributes(12.0D);
    }

    public static AttributeSupplier.Builder createAttributes(double maxHealth) {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, maxHealth)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.FLYING_SPEED, 0.35D)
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
            case "ara", "microraptor" -> new Item[]{
                    Items.WHEAT_SEEDS, Items.PUMPKIN_SEEDS, Items.BEETROOT_SEEDS,
                    Items.MELON_SEEDS, Items.TORCHFLOWER_SEEDS, Items.PITCHER_POD
            };
            case "ichtyornis", "gran_alca" -> new Item[]{
                    Items.COD, Items.SALMON, Items.TROPICAL_FISH, Items.PUFFERFISH,
                    Items.COOKED_COD, Items.COOKED_SALMON
            };
            case "huehuecanauhtlus" -> new Item[]{Items.TORCHFLOWER};
            default -> new Item[0];
        };
    }

    protected Item[] getTamingItems() {
        return switch (this.species) {
            case "ara" -> new Item[]{
                    Items.WHEAT_SEEDS, Items.PUMPKIN_SEEDS, Items.BEETROOT_SEEDS,
                    Items.MELON_SEEDS, Items.TORCHFLOWER_SEEDS, Items.PITCHER_POD
            };
            case "huehuecanauhtlus" -> new Item[]{Items.TORCHFLOWER};
            case "ichtyornis" -> new Item[]{
                    Items.COD, Items.SALMON, Items.TROPICAL_FISH, Items.PUFFERFISH,
                    Items.COOKED_COD, Items.COOKED_SALMON
            };
            default -> new Item[0];
        };
    }

    protected boolean canBeTamedAtCurrentAge() {
        return this.species.equals("huehuecanauhtlus") ? this.isBaby() : true;
    }

    protected float getTameChance() {
        return switch (this.species) {
            case "ara" -> 0.33F;
            case "ichtyornis" -> 0.33F;
            default -> 0.7F;
        };
    }

    protected Item[] getTemptItems() {
        List<Item> items = new ArrayList<>();
        for (Item item : this.getBreedingItems()) {
            if (!items.contains(item)) items.add(item);
        }
        for (Item item : this.getTamingItems()) {
            if (!items.contains(item)) items.add(item);
        }
        return items.toArray(Item[]::new);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BedrockSkinVariant", this.getBedrockSkinVariant());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(
                BEDROCK_SKIN_VARIANT,
                Math.floorMod(tag.getInt("BedrockSkinVariant"), this.getBedrockSkinVariantCount())
        );
    }
}
