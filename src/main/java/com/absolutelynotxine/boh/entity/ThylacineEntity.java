package com.absolutelynotxine.boh.entity;

import net.minecraft.world.entity.AgeableMob;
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
import net.minecraft.world.level.Level;

public final class ThylacineEntity extends GroundCreatureEntity {
    public ThylacineEntity(EntityType<? extends ThylacineEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.15D, true));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(
                this,
                LivingEntity.class,
                10,
                true,
                false,
                this::isSmallPrey
        ));
    }

    private boolean isSmallPrey(LivingEntity target) {
        if (this.isTame() || !target.isAlive() || target == this || target instanceof Player) {
            return false;
        }

        if (target instanceof AgeableMob ageable && ageable.isBaby()) {
            return true;
        }

        return target instanceof net.minecraft.world.entity.animal.Chicken
                || target instanceof net.minecraft.world.entity.animal.Rabbit
                || target instanceof net.minecraft.world.entity.animal.Cat
                || target instanceof net.minecraft.world.entity.animal.Ocelot
                || target instanceof net.minecraft.world.entity.animal.Fox
                || target instanceof net.minecraft.world.entity.ambient.Bat
                || target instanceof net.minecraft.world.entity.animal.Bee
                || target instanceof net.minecraft.world.entity.animal.frog.Frog
                || target instanceof net.minecraft.world.entity.animal.frog.Tadpole
                || target instanceof net.minecraft.world.entity.animal.Cod
                || target instanceof net.minecraft.world.entity.animal.Salmon
                || target instanceof net.minecraft.world.entity.animal.TropicalFish
                || target instanceof net.minecraft.world.entity.animal.Pufferfish
                || target instanceof net.minecraft.world.entity.monster.Silverfish
                || target instanceof net.minecraft.world.entity.monster.Endermite
                || target instanceof net.minecraft.world.entity.animal.axolotl.Axolotl;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 14.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.FOLLOW_RANGE, 20.0D);
    }
}
