package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.entity.control.SmoothMoveControl;
import com.absolutelynotxine.boh.entity.control.CreatureSwimmingMoveControl;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PlayerRideable;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.EatBlockGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.sounds.SoundSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

public class GroundCreatureEntity extends TamableAnimal implements PlayerRideable, Saddleable {
    private static final EntityDataAccessor<Boolean> SADDLED =
            SynchedEntityData.defineId(GroundCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private final String species;

    public GroundCreatureEntity(EntityType<? extends GroundCreatureEntity> type, Level level) {
        super(type, level);
        this.species = BuiltInRegistries.ENTITY_TYPE.getKey(type).getPath();
        this.moveControl = new SmoothMoveControl(this, this.getTurnRate());
    }

    private boolean isGrazer() {
        return this.species.equals("baluar")
                || this.species.equals("lambeosaurus")
                || this.species.equals("gallimimus");
    }

    private boolean isPredatorySpecies() {
        return this.species.equals("majungasaurus")
                || this.species.equals("postosuchus")
                || this.species.equals("stenonichus");
    }

    private boolean canHunt(LivingEntity target) {
        if (!target.isAlive() || target == this || target.getType() == this.getType()
                || (this.species.equals("stenonichus") && this.isTame())) {
            return false;
        }
        if (target instanceof TamableAnimal tameable && tameable.isTame()) {
            return false;
        }
        if (this.species.equals("stenonichus")) {
            if (target instanceof Player
                    || target instanceof net.minecraft.world.entity.npc.Villager
                    || target instanceof net.minecraft.world.entity.monster.Pillager) {
                return true;
            }
            if (!(target instanceof Animal)) {
                return false;
            }
            String prey = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getPath();
            return switch (prey) {
                case "sheep", "cow", "pig", "llama", "rabbit",
                        "baluar", "gallimimus", "lambeosaurus" -> true;
                default -> false;
            };
        }
        if (target instanceof Player) {
            return false;
        }
        return target instanceof Animal || target instanceof Monster;
    }

    private float getTurnRate() {
        return switch (this.species) {
            case "lambeosaurus", "maip", "majungasaurus", "postosuchus" -> 3.5F;
            case "gallimimus", "hutaraptor", "stenonichus", "baluar" -> 5.0F;
            default -> 7.5F;
        };
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SADDLED, false);
    }

    @Override
    protected void registerGoals() {
        Item[] food = this.getTemptItems();
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
        if (this.isPredatorySpecies()) {
            this.goalSelector.addGoal(2, new MeleeAttackGoal(
                    this,
                    this.species.equals("stenonichus") ? 2.3D : 1.15D,
                    true
            ));
        } else {
            this.goalSelector.addGoal(2, new PanicGoal(this, 1.3D));
        }
        if (this.getBreedingItems().length > 0) {
            this.goalSelector.addGoal(3, new BreedGoal(this, 1.0D));
            this.goalSelector.addGoal(4, new FollowParentGoal(this, 1.1D));
        }
        if (food.length > 0) {
            this.goalSelector.addGoal(5, new TemptGoal(this, 1.1D, Ingredient.of(food), false));
        }
        this.goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.1D, 10.0F, 2.0F, false));
        if (this.isGrazer()) {
            this.goalSelector.addGoal(7, new EatBlockGoal(this));
        }
        if (this.species.equals("gran_alca")) {
            this.goalSelector.addGoal(7, new RandomSwimmingGoal(this, 1.0D, 40));
        }
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.85D));
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 7.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));
        if (this.isPredatorySpecies()) {
            int targetPriority = this.species.equals("stenonichus") ? 2 : 1;
            this.targetSelector.addGoal(targetPriority, new NearestAttackableTargetGoal<>(
                    this,
                    LivingEntity.class,
                    10,
                    true,
                    this.species.equals("stenonichus"),
                    this::canHunt
            ));
        }
        if (!this.species.equals("stenonichus")) {
            this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
            this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        }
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

        if (this.isSaddleable() && stack.is(Items.SADDLE)) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                this.equipSaddle(SoundSource.NEUTRAL);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (this.isOwnedBy(player) && stack.isEmpty()) {
            if (!this.level().isClientSide) {
                if (this.isSaddled() && !this.isVehicle()) {
                    this.setOrderedToSit(false);
                    player.startRiding(this);
                } else {
                    this.setOrderedToSit(!this.isOrderedToSit());
                    this.navigation.stop();
                }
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

    @Override
    public boolean isSaddleable() {
        return this.isTame() && !this.isBaby() && this.isRideableSpecies() && !this.isSaddled();
    }

    @Override
    public boolean isSaddled() {
        return this.entityData.get(SADDLED);
    }

    @Override
    public void equipSaddle(SoundSource soundSource) {
        this.entityData.set(SADDLED, true);
        if (soundSource != null) {
            this.playSound(this.getSaddleSoundEvent(), 0.5F, 1.0F);
        }
    }

    public void removeSaddle() {
        if (!this.isSaddled() || this.isVehicle()) {
            return;
        }
        this.entityData.set(SADDLED, false);
        this.spawnAtLocation(Items.SADDLE);
        this.playSound(SoundEvents.SHEEP_SHEAR, 0.6F, 1.0F);
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return this.isSaddled() && this.getFirstPassenger() instanceof Player player ? player : null;
    }

    @Override
    protected void tickRidden(Player player, Vec3 travelVector) {
        super.tickRidden(player, travelVector);
        this.setRot(player.getYRot(), player.getXRot() * 0.5F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 travelVector) {
        float strafe = player.xxa * 0.5F;
        float forward = player.zza;
        if (forward <= 0.0F) {
            forward *= 0.25F;
        }
        return new Vec3(strafe, travelVector.y, forward);
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        return this.isSaddled() ? (float) this.getAttributeValue(Attributes.MOVEMENT_SPEED) : 0.0F;
    }

    @Override
    protected void dropEquipment() {
        super.dropEquipment();
        if (this.isSaddled()) {
            this.spawnAtLocation(Items.SADDLE);
            this.entityData.set(SADDLED, false);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("Saddled", this.isSaddled());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.entityData.set(SADDLED, tag.getBoolean("Saddled"));
    }

    private boolean isRideableSpecies() {
        return switch (this.species) {
            case "gallimimus", "lambeosaurus", "maip", "hutaraptor" -> true;
            default -> false;
        };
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
            case "stenonichus" -> new Item[]{
                    ModItems.CONTENT_ITEMS.get("raw_big_beast_meat").get(),
                    ModItems.CONTENT_ITEMS.get("raw_medium_beast_meat").get(),
                    ModItems.CONTENT_ITEMS.get("raw_small_beast_meat").get(),
                    Items.BEEF, Items.COOKED_BEEF, Items.PORKCHOP, Items.COOKED_PORKCHOP,
                    Items.MUTTON, Items.COOKED_MUTTON, Items.CHICKEN, Items.COOKED_CHICKEN,
                    Items.RABBIT, Items.COOKED_RABBIT
            };
            case "thylacine" -> new Item[]{
                    ModItems.CONTENT_ITEMS.get("thyla_treat").get(),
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
        if (this.species.equals("stenonichus") && !items.contains(Items.ROTTEN_FLESH)) {
            items.add(Items.ROTTEN_FLESH);
        }
        return items.toArray(Item[]::new);
    }
}
