package com.absolutelynotxine.boh.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public final class MaipEntity extends GroundCreatureEntity {
    private boolean knockedOut;
    private int knockoutTicks;

    public MaipEntity(EntityType<? extends MaipEntity> type, Level level) {
        super(type, level);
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
                this::canHunt
        ));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (this.knockedOut) {
            return false;
        }

        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide && !this.isTame() && !this.isBaby()
                && this.getHealth() <= 30.0F) {
            this.enterKnockout();
        }
        return damaged;
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.knockedOut && !this.isTame() && stack.is(Items.RABBIT_STEW)) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                if (this.random.nextFloat() < 0.7F) {
                    this.leaveKnockout();
                    this.tame(player);
                    this.setOrderedToSit(true);
                    this.setTarget(null);
                    this.level().broadcastEntityEvent(this, (byte) 7);
                } else {
                    this.level().broadcastEntityEvent(this, (byte) 6);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public void tick() {
        if (!this.level().isClientSide && !this.knockedOut) {
            long dayTime = Math.floorMod(this.level().getDayTime(), 24000L);
            boolean night = dayTime >= 13000L && dayTime < 23000L;
            boolean active = this.isTame() || night;
            this.setNoAi(!active);

            if (!active) {
                this.setTarget(null);
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
            }
        }

        super.tick();
        if (this.level().isClientSide || !this.knockedOut) {
            return;
        }

        this.knockoutTicks++;
        this.setDeltaMovement(Vec3.ZERO);
        this.getNavigation().stop();
        if (this.knockoutTicks >= 600) {
            this.leaveKnockout();
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("KnockedOut", this.knockedOut);
        tag.putInt("KnockoutTicks", this.knockoutTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.knockedOut = tag.getBoolean("KnockedOut");
        this.knockoutTicks = tag.getInt("KnockoutTicks");
        if (this.knockedOut) {
            this.setNoAi(true);
        }
    }

    private void enterKnockout() {
        this.knockedOut = true;
        this.knockoutTicks = 0;
        this.setTarget(null);
        this.getNavigation().stop();
        this.setNoAi(true);
        this.setDeltaMovement(Vec3.ZERO);
    }

    private void leaveKnockout() {
        this.knockedOut = false;
        this.knockoutTicks = 0;
        this.setNoAi(false);
    }

    private boolean canHunt(LivingEntity target) {
        if (this.isTame() || !target.isAlive() || target == this || target instanceof Player) {
            return false;
        }
        return target instanceof Animal || target instanceof net.minecraft.world.entity.monster.Monster;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 100.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.28D)
                .add(Attributes.ATTACK_DAMAGE, 16.0D)
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }
}
