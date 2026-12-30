package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModItems;
import com.absolutelynotxine.boh.entity.control.CreatureSwimmingMoveControl;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.UUID;

public final class DunkleosteusEntity extends Cod {
    private static final int GRAB_DURATION = 120;
    private static final int GRAB_DAMAGE_INTERVAL = 20;
    private static final int TAME_ITEM_RADIUS = 16;
    private static final int TAME_MIN_DISTANCE = 5;
    private static final float TAME_CHANCE = 0.7F;

    private int grabTicks;
    private int grabDamageTicks;
    private int tameSearchTick;

    public DunkleosteusEntity(EntityType<? extends Cod> type, Level level) {
        super(type, level);
        this.moveControl = new CreatureSwimmingMoveControl(this, 85, 10, 0.1F, 0.1F, true, 3.5F);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.2D, true));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this,
                LivingEntity.class,
                10,
                true,
                false,
                target -> this.canHunt(target)
        ));
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.22D)
                .add(Attributes.ATTACK_DAMAGE, 10.0D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.WATER_BUCKET) && !this.isBaby()) {
            return InteractionResult.PASS;
        }
        if (!this.isTamed() && this.isBaby() && this.isFood(stack)) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                if (this.random.nextFloat() < TAME_CHANCE) {
                    this.tame(player);
                } else {
                    this.level().broadcastEntityEvent(this, (byte) 6);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (this.isTamed() && this.isOwnedBy(player) && this.isFood(stack)) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                this.heal(4.0F);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (!hit || this.level().isClientSide || this.isTamed() || !this.isInWater()
                || !this.getPassengers().isEmpty() || target.getVehicle() != null) {
            return hit;
        }

        if (target.startRiding(this, true)) {
            this.grabTicks = GRAB_DURATION;
            this.grabDamageTicks = GRAB_DAMAGE_INTERVAL;
        }
        return hit;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.isTamed()) {
            this.followOwner();
            return;
        }

        this.searchThrownFood();
        this.updateGrab();
    }

    private void updateGrab() {
        if (this.grabTicks <= 0) {
            return;
        }

        this.grabTicks--;
        this.grabDamageTicks--;
        if (this.grabDamageTicks <= 0) {
            this.grabDamageTicks = GRAB_DAMAGE_INTERVAL;
            for (Entity passenger : List.copyOf(this.getPassengers())) {
                if (passenger instanceof LivingEntity living) {
                    living.hurt(this.damageSources().mobAttack(this), 3.0F);
                }
            }
        }

        if (this.grabTicks <= 0) {
            this.ejectPassengers();
        }
    }

    private void searchThrownFood() {
        if (!this.isBaby() || this.isTamed()) {
            return;
        }
        if (this.tickCount < this.tameSearchTick) {
            return;
        }
        this.tameSearchTick = this.tickCount + 10;

        ItemEntity food = this.level().getEntitiesOfClass(
                ItemEntity.class,
                this.getBoundingBox().inflate(TAME_ITEM_RADIUS),
                item -> this.isFood(item.getItem())
                        && item.distanceToSqr(this) >= TAME_MIN_DISTANCE * TAME_MIN_DISTANCE
                        && item.distanceToSqr(this) <= TAME_ITEM_RADIUS * TAME_ITEM_RADIUS
        ).stream().findFirst().orElse(null);

        if (food == null) {
            return;
        }

        ItemStack stack = food.getItem();
        if (stack.getCount() > 1) {
            stack.shrink(1);
        } else {
            food.discard();
        }

        Player owner = this.level().getEntitiesOfClass(
                Player.class,
                this.getBoundingBox().inflate(TAME_ITEM_RADIUS),
                player -> player.isAlive()
                        && !player.isSpectator()
                        && this.distanceToSqr(player) >= TAME_MIN_DISTANCE * TAME_MIN_DISTANCE
                        && this.distanceToSqr(player) <= TAME_ITEM_RADIUS * TAME_ITEM_RADIUS
        ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (owner != null && this.random.nextFloat() < TAME_CHANCE) {
            this.tame(owner);
        }
    }

    private boolean isFood(ItemStack stack) {
        return stack.is(Items.COD)
                || stack.is(Items.SALMON)
                || stack.is(Items.TROPICAL_FISH)
                || stack.is(Items.PUFFERFISH)
                || stack.is(Items.BONE)
                || stack.is(ModItems.CONTENT_ITEMS.get("raw_fish_skewers_with_cod").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("cooked_fish_skewers_with_cod").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("raw_fish_skewers_with_tropical_fish").get())
                || stack.is(ModItems.CONTENT_ITEMS.get("cooked_fish_skewers_with_tropical_fish").get());
    }

    private boolean canHunt(LivingEntity target) {
        if (this.isTamed() || !target.isAlive() || target == this) {
            return false;
        }
        return target instanceof Player
                || target instanceof net.minecraft.world.entity.monster.Monster
                || target instanceof net.minecraft.world.entity.animal.WaterAnimal;
    }

    private void tame(Player owner) {
        this.getPersistentData().putUUID("Owner", owner.getUUID());
        this.setTarget(null);
        this.setPersistenceRequired();
        this.navigation.stop();
    }

    private boolean isTamed() {
        return this.getPersistentData().hasUUID("Owner");
    }

    private boolean isOwnedBy(Player player) {
        return this.isTamed() && this.getPersistentData().getUUID("Owner").equals(player.getUUID());
    }

    private void followOwner() {
        UUID ownerId = this.getPersistentData().getUUID("Owner");
        Player owner = this.level().getPlayerByUUID(ownerId);
        if (owner == null || owner.isSpectator()) {
            this.navigation.stop();
            return;
        }

        double distance = this.distanceToSqr(owner);
        if (distance > 100.0D) {
            this.getNavigation().moveTo(owner, 1.0D);
        } else if (distance < 6.25D) {
            this.getNavigation().stop();
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.getPersistentData().hasUUID("Owner")) {
            tag.putUUID("Owner", this.getPersistentData().getUUID("Owner"));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Owner")) {
            this.getPersistentData().putUUID("Owner", tag.getUUID("Owner"));
        }
    }
}
