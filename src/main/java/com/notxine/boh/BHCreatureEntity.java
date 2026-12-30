package com.notxine.boh;

import com.notxine.boh.generated.BHGeneratedCatalog;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class BHCreatureEntity extends net.minecraft.world.entity.animal.Animal implements GeoEntity {
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);

    public BHCreatureEntity(EntityType<? extends BHCreatureEntity> type, Level level) {
        super(type, level);
    }

    public String getSpeciesId() {
        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath();
    }

    public BHGeneratedCatalog.EntitySpec getSpec() {
        BHGeneratedCatalog.EntitySpec spec = BHGeneratedCatalog.entity(getSpeciesId());
        return spec == null ? new BHGeneratedCatalog.EntitySpec(getSpeciesId(), "CREATURE", 0.9F, 1.2F, 20.0F, 0.22F, 0.0F) : spec;
    }

    @Override
    protected void registerGoals() {
        BHGeneratedCatalog.EntitySpec spec = getSpec();
        goalSelector.addGoal(0, new FloatGoal(this));
        if (spec.damage() > 0.0F) {
            goalSelector.addGoal(2, new MeleeAttackGoal(this, Math.max(0.6D, spec.speed() * 1.25D), true));
            targetSelector.addGoal(1, new HurtByTargetGoal(this));
        }
        goalSelector.addGoal(5, new PanicGoal(this, 1.3D));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, Math.max(0.5D, spec.speed())));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    public static AttributeSupplier.Builder createAttributes(BHGeneratedCatalog.EntitySpec spec) {
        return net.minecraft.world.entity.Mob
                .createMobAttributes()
                .add(Attributes.MAX_HEALTH, Math.max(1.0F, spec.health()))
                .add(Attributes.MOVEMENT_SPEED, Math.max(0.01F, spec.speed()))
                .add(Attributes.ATTACK_DAMAGE, Math.max(1.0F, spec.damage()))
                .add(Attributes.FOLLOW_RANGE, 32.0D);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        BHGeneratedCatalog.ItemSpec spec = BHGeneratedCatalog.item(id);
        return spec != null && spec.nutrition() > 0;
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        @SuppressWarnings("unchecked")
        EntityType<? extends BHCreatureEntity> type = (EntityType<? extends BHCreatureEntity>) getType();
        return new BHCreatureEntity(type, level);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, 5, state -> {
            BHGeneratedCatalog.ModelSpec model = BHGeneratedCatalog.model(getSpeciesId());
            String animation = state.isMoving() ? model.walkAnimation() : model.idleAnimation();
            if (animation == null || animation.isBlank()) {
                return PlayState.STOP;
            }
            return state.setAndContinue(RawAnimation.begin().thenLoop(animation));
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animationCache;
    }
}
