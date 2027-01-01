package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.entity.control.CreatureSwimmingMoveControl;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Cod;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import java.util.UUID;

public class AquaticCreatureEntity extends Cod {
    private static final EntityDataAccessor<Integer> BEDROCK_SKIN_VARIANT =
            SynchedEntityData.defineId(AquaticCreatureEntity.class, EntityDataSerializers.INT);

    public AquaticCreatureEntity(EntityType<? extends Cod> type, Level level) {
        super(type, level);
        this.moveControl = new CreatureSwimmingMoveControl(
                this,
                85,
                10,
                0.1F,
                0.1F,
                true,
                this.getTurnRate()
        );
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
        String species = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                .getKey(this.getType()).getPath();
        return switch (species) {
            case "diplocaulus" -> 9;
            case "pleciosaurus" -> 3;
            case "sabertooth_salmon" -> 6;
            case "sacabambaspis" -> 3;
            default -> 1;
        };
    }

    private float getTurnRate() {
        String species = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                .getKey(this.getType()).getPath();
        return switch (species) {
            case "pleciosaurus", "diplocaulus" -> 3.5F;
            case "palaeoniscum", "thoracopterus", "sabertooth_salmon" -> 7.0F;
            default -> 5.0F;
        };
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        if (this.isSabertoothSalmon()) {
            this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0D, true));
            this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                    this,
                    LivingEntity.class,
                    10,
                    true,
                    false,
                    this::canHunt
            ));
        }
    }

    private boolean isSabertoothSalmon() {
        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                .getKey(this.getType()).getPath().equals("sabertooth_salmon");
    }

    private boolean canHunt(LivingEntity target) {
        if (this.isTamed() || !target.isAlive() || target == this
                || target.getType() == this.getType() || target instanceof Player) {
            return false;
        }
        if (target instanceof TamableAnimal tameable && tameable.isTame()) {
            return false;
        }
        return target instanceof net.minecraft.world.entity.animal.WaterAnimal;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.isPlesiosaurus() && !this.isTamed() && stack.is(Items.PUFFERFISH)) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                if (this.random.nextFloat() < 0.7F) {
                    this.getPersistentData().putUUID("Owner", player.getUUID());
                    this.setTarget(null);
                    this.setPersistenceRequired();
                    this.navigation.stop();
                    this.level().broadcastEntityEvent(this, (byte) 7);
                } else {
                    this.level().broadcastEntityEvent(this, (byte) 6);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (this.isTamed() && this.isOwnedBy(player) && stack.is(Items.PUFFERFISH)) {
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
    public void tick() {
        super.tick();
        if (this.level().isClientSide || !this.isTamed()) {
            return;
        }

        Player owner = this.level().getPlayerByUUID(this.getPersistentData().getUUID("Owner"));
        if (owner == null || owner.isSpectator()) {
            this.getNavigation().stop();
            return;
        }

        double distance = this.distanceToSqr(owner);
        if (distance > 100.0D) {
            this.getNavigation().moveTo(owner, 1.15D);
        } else if (distance < 6.25D) {
            this.getNavigation().stop();
        }
    }

    public boolean isTamed() {
        return this.isPlesiosaurus() && this.getPersistentData().hasUUID("Owner");
    }

    public boolean isOwnedBy(Player player) {
        return this.isTamed() && this.getPersistentData().getUUID("Owner").equals(player.getUUID());
    }

    private boolean isPlesiosaurus() {
        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(this.getType())
                .getPath().equals("pleciosaurus");
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.getPersistentData().hasUUID("Owner")) {
            tag.putUUID("Owner", this.getPersistentData().getUUID("Owner"));
        }
        tag.putInt("BedrockSkinVariant", this.getBedrockSkinVariant());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Owner")) {
            this.getPersistentData().putUUID("Owner", tag.getUUID("Owner"));
        }
        this.entityData.set(
                BEDROCK_SKIN_VARIANT,
                Math.floorMod(tag.getInt("BedrockSkinVariant"), this.getBedrockSkinVariantCount())
        );
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createAttributes(16.0D);
    }

    public static AttributeSupplier.Builder createAttributes(double maxHealth) {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, maxHealth)
                .add(Attributes.MOVEMENT_SPEED, 0.22D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }
}
