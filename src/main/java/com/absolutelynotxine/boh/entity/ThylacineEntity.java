package com.absolutelynotxine.boh.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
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
        if (!target.isAlive()
                || target == this
                || target.getType() == this.getType()
                || target instanceof Player
                || this.isTame()) {
            return false;
        }

        if (target instanceof TamableAnimal tameable && tameable.isTame()) {
            return false;
        }

        String id = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getPath();
        boolean baby = target instanceof AgeableMob ageable && ageable.isBaby();

        return switch (id) {
            case "ara", "dodo", "ichtyornis", "microraptor", "palaeoniscum", "slovenicus", "thylacine",
                    "thoracopterus", "chicken", "rabbit", "cat", "ocelot", "fox", "wolf",
                    "parrot", "bat", "bee", "frog", "tadpole", "cod", "salmon",
                    "tropical_fish", "pufferfish", "silverfish", "endermite", "axolotl",
                    "allay", "armadillo" -> true;
            case "archelon", "baluar", "crab", "diplocaulus", "gallimimus", "gran_alca",
                    "huehuecanauhtlus", "ichtyornis", "lambeosaurus", "maip", "hutaraptor",
                    "postosuchus", "sabertooth_salmon", "stenonichus",
                    "sheep", "pig", "cow", "mooshroom", "goat", "panda",
                    "llama", "trader_llama", "turtle", "donkey", "mule", "horse" -> baby;
            default -> false;
        };
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 14.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.FOLLOW_RANGE, 20.0D);
    }
}
