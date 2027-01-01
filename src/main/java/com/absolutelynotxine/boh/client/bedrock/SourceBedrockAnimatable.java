package com.absolutelynotxine.boh.client.bedrock;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.PlayState;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.HashMap;
import java.util.Map;

public final class SourceBedrockAnimatable implements GeoReplacedEntity {
    private final EntityType<?> replacingType;
    private final String species;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Map<String, RawAnimation> animationCache = new HashMap<>();
    private Entity currentEntity;

    public SourceBedrockAnimatable(EntityType<?> replacingType, String species) {
        this.replacingType = replacingType;
        this.species = species;
    }

    @Override
    public EntityType<?> getReplacingEntityType() {
        return this.replacingType;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "bedrock_source_controller", 4, this::selectAnimation));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    public Entity getCurrentEntity() {
        return this.currentEntity;
    }

    public void setCurrentEntity(Entity entity) {
        this.currentEntity = entity;
    }

    private PlayState selectAnimation(AnimationState<SourceBedrockAnimatable> state) {
        Entity entity = this.currentEntity;
        if (!(entity instanceof LivingEntity living) || !entity.isAlive()) {
            return PlayState.STOP;
        }

        String animationId;
        if (living.isSleeping()) {
            animationId = BedrockAssetCatalog.animation(this.species, "sleep", "sleep_baby", "asslep");
        } else if (entity.isPassenger() || entity instanceof Mob mob && mob.isOrderedToSit()) {
            animationId = BedrockAssetCatalog.animation(this.species, "sit", "ride", "idle");
        } else if (isEating(entity)) {
            animationId = BedrockAssetCatalog.animation(this.species, "eat", "feeding", "idle");
        } else if (living.isInWater()) {
            boolean moving = entity.getDeltaMovement().horizontalDistanceSqr() > 0.0008;
            animationId = moving
                    ? BedrockAssetCatalog.animation(this.species, "swim", "move", "idle_swim")
                    : BedrockAssetCatalog.animation(this.species, "idle_swim", "idle", "swim");
        } else if (entity instanceof Mob mob && mob.getTarget() != null) {
            animationId = BedrockAssetCatalog.animation(this.species, "attack", "run", "walk", "move");
        } else if (!entity.onGround() && hasAnimation("fly", "glide", "fall")) {
            animationId = BedrockAssetCatalog.animation(this.species, "fly", "glide", "fall");
        } else if (entity.getDeltaMovement().horizontalDistanceSqr() > 0.0008) {
            boolean running = entity.isSprinting()
                    || entity.getDeltaMovement().horizontalDistanceSqr() > 0.035;
            animationId = running
                    ? BedrockAssetCatalog.animation(this.species, "run", "walk", "move")
                    : BedrockAssetCatalog.animation(this.species, "walk", "move", "run");
        } else {
            animationId = BedrockAssetCatalog.animation(this.species, "idle", "idle_swim", "move", "walk");
        }

        if (animationId == null) {
            return PlayState.STOP;
        }

        RawAnimation animation = this.animationCache.computeIfAbsent(
                animationId,
                id -> RawAnimation.begin().thenLoop(id)
        );
        return state.setAndContinue(animation);
    }

    private boolean hasAnimation(String... aliases) {
        return BedrockAssetCatalog.animation(this.species, aliases) != null;
    }

    private static boolean isEating(Entity entity) {
        try {
            return Boolean.TRUE.equals(entity.getClass().getMethod("isEating").invoke(entity));
        } catch (ReflectiveOperationException ignored) {
            return false;
        }
    }
}
