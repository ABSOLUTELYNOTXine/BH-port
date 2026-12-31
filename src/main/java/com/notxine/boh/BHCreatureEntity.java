package com.notxine.boh;

import com.notxine.boh.generated.BHGeneratedCatalog;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.entity.TamableAnimal;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.util.GeckoLibUtil;

public class BHCreatureEntity extends TamableAnimal implements GeoEntity {
    private static final EntityDataAccessor<Integer> DATA_VARIANT =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_THORA_BASE =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_THORA_EYES =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_THORA_FINS =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_THORA_TAIL =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_THORA_SIZE =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PEBA_SHELL =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_PEBA_CLIMBING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_GALLI_WET =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_GALLI_FLAPPING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_GALLI_ACTION =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_GALLI_BURY =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ANURO_SLEEPING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ANURO_HANGING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ANURO_AIR =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ANURO_CLIMBING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ANURO_EATING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_MICRO_GLIDING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_DODO_WET =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_DODO_ACTION =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ALCA_WET =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ALCA_JUMP =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ALCA_DIVE =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ALCA_SLIDE =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ALCA_SLEEP =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ALCA_EATING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ALCA_ROAR =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ALCA_SIT =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ALCA_FLEE =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_ARA_ARMOR =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ARA_MISSILE =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_BALUAR_GLIDING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_BALUAR_EATING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_BALUAR_FLEEING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_HUTARAPTOR_GLIDING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_HUEHUE_MARK =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HUEHUE_DASH =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_HUEHUE_SPITTING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_THYLA_ROARING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_POSTO_SLEEP =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_POSTO_ROAR =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_POSTO_SHAKE =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_POSTO_WATER =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RIDER_ATTACKING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_RIDER_ROARING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_LAMBE_GRAZING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_CAN_DANCE =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_ICHTY_STATE =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ICHTY_EATING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ICHTY_CALLING =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ICHTY_ATTACK =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_ICHTY_AIR =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_MAIP_ROAR_CD =
            SynchedEntityData.defineId(BHCreatureEntity.class, EntityDataSerializers.BOOLEAN);
    private final AnimatableInstanceCache animationCache = GeckoLibUtil.createInstanceCache(this);
    private boolean bhSaddled;

    public BHCreatureEntity(EntityType<? extends BHCreatureEntity> type, Level level) {
        super(type, level);
        if (getSpec().canFly()) {
            this.moveControl = new FlyingMoveControl(this, 10, false);
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DATA_VARIANT, 0);
        entityData.define(DATA_THORA_BASE, 0);
        entityData.define(DATA_THORA_EYES, 0);
        entityData.define(DATA_THORA_FINS, 0);
        entityData.define(DATA_THORA_TAIL, 0);
        entityData.define(DATA_THORA_SIZE, 1);
        entityData.define(DATA_PEBA_SHELL, 0);
        entityData.define(DATA_PEBA_CLIMBING, false);
        entityData.define(DATA_GALLI_WET, false);
        entityData.define(DATA_GALLI_FLAPPING, false);
        entityData.define(DATA_GALLI_ACTION, 0);
        entityData.define(DATA_GALLI_BURY, 0);
        entityData.define(DATA_ANURO_SLEEPING, false);
        entityData.define(DATA_ANURO_HANGING, false);
        entityData.define(DATA_ANURO_AIR, false);
        entityData.define(DATA_ANURO_CLIMBING, false);
        entityData.define(DATA_ANURO_EATING, false);
        entityData.define(DATA_MICRO_GLIDING, false);
        entityData.define(DATA_DODO_WET, false);
        entityData.define(DATA_DODO_ACTION, 0);
        entityData.define(DATA_ALCA_WET, false);
        entityData.define(DATA_ALCA_JUMP, false);
        entityData.define(DATA_ALCA_DIVE, false);
        entityData.define(DATA_ALCA_SLIDE, false);
        entityData.define(DATA_ALCA_SLEEP, false);
        entityData.define(DATA_ALCA_EATING, false);
        entityData.define(DATA_ALCA_ROAR, false);
        entityData.define(DATA_ALCA_SIT, false);
        entityData.define(DATA_ALCA_FLEE, false);
        entityData.define(DATA_ARA_ARMOR, 0);
        entityData.define(DATA_ARA_MISSILE, false);
        entityData.define(DATA_BALUAR_GLIDING, false);
        entityData.define(DATA_BALUAR_EATING, false);
        entityData.define(DATA_BALUAR_FLEEING, false);
        entityData.define(DATA_HUTARAPTOR_GLIDING, false);
        entityData.define(DATA_HUEHUE_MARK, 0);
        entityData.define(DATA_HUEHUE_DASH, false);
        entityData.define(DATA_HUEHUE_SPITTING, false);
        entityData.define(DATA_THYLA_ROARING, false);
        entityData.define(DATA_POSTO_SLEEP, false);
        entityData.define(DATA_POSTO_ROAR, false);
        entityData.define(DATA_POSTO_SHAKE, false);
        entityData.define(DATA_POSTO_WATER, false);
        entityData.define(DATA_RIDER_ATTACKING, false);
        entityData.define(DATA_RIDER_ROARING, false);
        entityData.define(DATA_LAMBE_GRAZING, false);
        entityData.define(DATA_CAN_DANCE, false);
        entityData.define(DATA_ICHTY_STATE, 0);
        entityData.define(DATA_ICHTY_EATING, false);
        entityData.define(DATA_ICHTY_CALLING, false);
        entityData.define(DATA_ICHTY_ATTACK, false);
        entityData.define(DATA_ICHTY_AIR, false);
        entityData.define(DATA_MAIP_ROAR_CD, false);
    }

    public int getVariant() {
        return entityData.get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        entityData.set(DATA_VARIANT, Math.max(0, variant));
    }

    public int getThoracopterusBase() { return entityData.get(DATA_THORA_BASE); }
    public int getThoracopterusEyes() { return entityData.get(DATA_THORA_EYES); }
    public int getThoracopterusFins() { return entityData.get(DATA_THORA_FINS); }
    public int getThoracopterusTail() { return entityData.get(DATA_THORA_TAIL); }
    public int getThoracopterusSize() { return entityData.get(DATA_THORA_SIZE); }

    public void setThoracopterusBase(int value) { entityData.set(DATA_THORA_BASE, Math.floorMod(value, 11)); }
    public void setThoracopterusEyes(int value) { entityData.set(DATA_THORA_EYES, Math.floorMod(value, 6)); }
    public void setThoracopterusFins(int value) { entityData.set(DATA_THORA_FINS, Math.floorMod(value, 10)); }
    public void setThoracopterusTail(int value) { entityData.set(DATA_THORA_TAIL, Math.floorMod(value, 10)); }
    public void setThoracopterusSize(int value) { entityData.set(DATA_THORA_SIZE, Math.max(0, Math.min(2, value))); }

    public int getPebasiconchaShellState() { return entityData.get(DATA_PEBA_SHELL); }
    public void setPebasiconchaShellState(int value) { entityData.set(DATA_PEBA_SHELL, Math.max(0, Math.min(3, value))); }
    public boolean isPebasiconchaClimbing() { return entityData.get(DATA_PEBA_CLIMBING); }
    public void setPebasiconchaClimbing(boolean value) { entityData.set(DATA_PEBA_CLIMBING, value); }

    public boolean isGallimimusWet() { return entityData.get(DATA_GALLI_WET); }
    public void setGallimimusWet(boolean value) { entityData.set(DATA_GALLI_WET, value); }
    public boolean isGallimimusFlapping() { return entityData.get(DATA_GALLI_FLAPPING); }
    public void setGallimimusFlapping(boolean value) { entityData.set(DATA_GALLI_FLAPPING, value); }
    public int getGallimimusAction() { return entityData.get(DATA_GALLI_ACTION); }
    public void setGallimimusAction(int value) { entityData.set(DATA_GALLI_ACTION, Math.max(0, Math.min(3, value))); }
    public int getGallimimusBuryState() { return entityData.get(DATA_GALLI_BURY); }
    public void setGallimimusBuryState(int value) { entityData.set(DATA_GALLI_BURY, Math.max(0, Math.min(4, value))); }

    public boolean isAnuroSleeping() { return entityData.get(DATA_ANURO_SLEEPING); }
    public boolean isAnuroHanging() { return entityData.get(DATA_ANURO_HANGING); }
    public boolean isAnuroAir() { return entityData.get(DATA_ANURO_AIR); }
    public boolean isAnuroClimbing() { return entityData.get(DATA_ANURO_CLIMBING); }
    public boolean isAnuroEating() { return entityData.get(DATA_ANURO_EATING); }
    public void setAnuroSleeping(boolean value) { entityData.set(DATA_ANURO_SLEEPING, value); }
    public void setAnuroHanging(boolean value) { entityData.set(DATA_ANURO_HANGING, value); }
    public void setAnuroAir(boolean value) { entityData.set(DATA_ANURO_AIR, value); }
    public void setAnuroClimbing(boolean value) { entityData.set(DATA_ANURO_CLIMBING, value); }
    public void setAnuroEating(boolean value) { entityData.set(DATA_ANURO_EATING, value); }
    public boolean isMicroraptorGliding() { return entityData.get(DATA_MICRO_GLIDING); }
    public void setMicroraptorGliding(boolean value) { entityData.set(DATA_MICRO_GLIDING, value); }
    public boolean isDodoWet() { return entityData.get(DATA_DODO_WET); }
    public void setDodoWet(boolean value) { entityData.set(DATA_DODO_WET, value); }
    public int getDodoAction() { return entityData.get(DATA_DODO_ACTION); }
    public void setDodoAction(int value) { entityData.set(DATA_DODO_ACTION, Math.max(0, Math.min(2, value))); }

    public boolean isAlcaWet() { return entityData.get(DATA_ALCA_WET); }
    public void setAlcaWet(boolean value) { entityData.set(DATA_ALCA_WET, value); }
    public boolean isAlcaJumping() { return entityData.get(DATA_ALCA_JUMP); }
    public void setAlcaJumping(boolean value) { entityData.set(DATA_ALCA_JUMP, value); }
    public boolean isAlcaDiving() { return entityData.get(DATA_ALCA_DIVE); }
    public void setAlcaDiving(boolean value) { entityData.set(DATA_ALCA_DIVE, value); }
    public boolean isAlcaSliding() { return entityData.get(DATA_ALCA_SLIDE); }
    public void setAlcaSliding(boolean value) { entityData.set(DATA_ALCA_SLIDE, value); }
    public boolean isAlcaSleeping() { return entityData.get(DATA_ALCA_SLEEP); }
    public void setAlcaSleeping(boolean value) { entityData.set(DATA_ALCA_SLEEP, value); }
    public boolean isAlcaEating() { return entityData.get(DATA_ALCA_EATING); }
    public void setAlcaEating(boolean value) { entityData.set(DATA_ALCA_EATING, value); }
    public boolean isAlcaRoaring() { return entityData.get(DATA_ALCA_ROAR); }
    public void setAlcaRoaring(boolean value) { entityData.set(DATA_ALCA_ROAR, value); }
    public boolean isAlcaSitting() { return entityData.get(DATA_ALCA_SIT); }
    public void setAlcaSitting(boolean value) { entityData.set(DATA_ALCA_SIT, value); }
    public boolean isAlcaFleeing() { return entityData.get(DATA_ALCA_FLEE); }
    public void setAlcaFleeing(boolean value) { entityData.set(DATA_ALCA_FLEE, value); }
    public int getAraArmor() { return entityData.get(DATA_ARA_ARMOR); }
    public void setAraArmor(int value) { entityData.set(DATA_ARA_ARMOR, Math.max(0, Math.min(5, value))); }
    public boolean isAraMissile() { return entityData.get(DATA_ARA_MISSILE); }
    public void setAraMissile(boolean value) { entityData.set(DATA_ARA_MISSILE, value); }
    public boolean isBaluarGliding() { return entityData.get(DATA_BALUAR_GLIDING); }
    public void setBaluarGliding(boolean value) { entityData.set(DATA_BALUAR_GLIDING, value); }
    public boolean isBaluarEating() { return entityData.get(DATA_BALUAR_EATING); }
    public void setBaluarEating(boolean value) { entityData.set(DATA_BALUAR_EATING, value); }
    public boolean isBaluarFleeing() { return entityData.get(DATA_BALUAR_FLEEING); }
    public void setBaluarFleeing(boolean value) { entityData.set(DATA_BALUAR_FLEEING, value); }
    public boolean isHutaraptorGliding() { return entityData.get(DATA_HUTARAPTOR_GLIDING); }
    public void setHutaraptorGliding(boolean value) { entityData.set(DATA_HUTARAPTOR_GLIDING, value); }
    public int getHuehueMark() { return entityData.get(DATA_HUEHUE_MARK); }
    public void setHuehueMark(int value) { entityData.set(DATA_HUEHUE_MARK, Math.max(0, Math.min(3, value))); }
    public boolean isHuehueDashing() { return entityData.get(DATA_HUEHUE_DASH); }
    public void setHuehueDashing(boolean value) { entityData.set(DATA_HUEHUE_DASH, value); }
    public boolean isHuehueSpitting() { return entityData.get(DATA_HUEHUE_SPITTING); }
    public void setHuehueSpitting(boolean value) { entityData.set(DATA_HUEHUE_SPITTING, value); }
    public boolean isThylacineRoaring() { return entityData.get(DATA_THYLA_ROARING); }
    public void setThylacineRoaring(boolean value) { entityData.set(DATA_THYLA_ROARING, value); }
    public boolean isPostoSleeping() { return entityData.get(DATA_POSTO_SLEEP); }
    public void setPostoSleeping(boolean value) { entityData.set(DATA_POSTO_SLEEP, value); }
    public boolean isPostoRoaring() { return entityData.get(DATA_POSTO_ROAR); }
    public void setPostoRoaring(boolean value) { entityData.set(DATA_POSTO_ROAR, value); }
    public boolean isPostoShaking() { return entityData.get(DATA_POSTO_SHAKE); }
    public void setPostoShaking(boolean value) { entityData.set(DATA_POSTO_SHAKE, value); }
    public boolean isPostoWaterRunning() { return entityData.get(DATA_POSTO_WATER); }
    public void setPostoWaterRunning(boolean value) { entityData.set(DATA_POSTO_WATER, value); }
    public boolean isRiderAttacking() { return entityData.get(DATA_RIDER_ATTACKING); }
    public void setRiderAttacking(boolean value) { entityData.set(DATA_RIDER_ATTACKING, value); }
    public boolean isRiderRoaring() { return entityData.get(DATA_RIDER_ROARING); }
    public void setRiderRoaring(boolean value) { entityData.set(DATA_RIDER_ROARING, value); }
    public boolean isLambeGrazing() { return entityData.get(DATA_LAMBE_GRAZING); }
    public void setLambeGrazing(boolean value) { entityData.set(DATA_LAMBE_GRAZING, value); }
    public boolean canDance() { return entityData.get(DATA_CAN_DANCE); }
    public void setCanDance(boolean value) { entityData.set(DATA_CAN_DANCE, value); }
    public int getIchtState() { return entityData.get(DATA_ICHTY_STATE); }
    public void setIchtState(int value) { entityData.set(DATA_ICHTY_STATE, Math.max(0, Math.min(2, value))); }
    public boolean isIchtEating() { return entityData.get(DATA_ICHTY_EATING); }
    public void setIchtEating(boolean value) { entityData.set(DATA_ICHTY_EATING, value); }
    public boolean isIchtCalling() { return entityData.get(DATA_ICHTY_CALLING); }
    public void setIchtCalling(boolean value) { entityData.set(DATA_ICHTY_CALLING, value); }
    public boolean isIchtAttacking() { return entityData.get(DATA_ICHTY_ATTACK); }
    public void setIchtAttacking(boolean value) { entityData.set(DATA_ICHTY_ATTACK, value); }
    public boolean isIchtAir() { return entityData.get(DATA_ICHTY_AIR); }
    public void setIchtAir(boolean value) { entityData.set(DATA_ICHTY_AIR, value); }
    public boolean isMaipRoarCooldown() { return entityData.get(DATA_MAIP_ROAR_CD); }
    public void setMaipRoarCooldown(boolean value) { entityData.set(DATA_MAIP_ROAR_CD, value); }

    public float getThoracopterusSizeScale() {
        return switch (getThoracopterusSize()) {
            case 0 -> 0.7F;
            case 2 -> 1.35F;
            default -> 1.0F;
        };
    }

    public String getSpeciesId() {
        return net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath();
    }

    public BHGeneratedCatalog.EntitySpec getSpec() {
        BHGeneratedCatalog.EntitySpec spec = BHGeneratedCatalog.entity(getSpeciesId());
        return spec == null
                ? new BHGeneratedCatalog.EntitySpec(getSpeciesId(), "CREATURE",
                        0.9F, 1.2F, 20.0F, 0.22F, 0.0F,
                        false, false, 1.0F, new String[0], false, false,
                        0, 0.5F, 0.45F, 0.6F, new String[0], false, "", new String[0],
                        false, false, false, true,
                        false, 1, 0.0F, 1.0F, 0.0F, false,
                        false, 0.0F, "", 0, 0, 0, 0, "",
                        false, 0, 0, 0, 0, "")
                : spec;
    }

    @Override
    public void setBaby(boolean baby) {
        super.setBaby(baby);
        int duration = Math.max(1, getSpec().ageDurationTicks());
        setAge(baby ? -duration : 0);
    }

    @Override
    public float getScale() {
        if (isBaby()) {
            return Math.max(0.05F, getSpec().babyScale());
        }
        return "thoracopterus".equals(getSpeciesId()) ? getThoracopterusSizeScale() : 1.0F;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        if (isBaby()) {
            BHGeneratedCatalog.EntitySpec spec = getSpec();
            if (spec.babyWidth() > 0.0F && spec.babyHeight() > 0.0F) {
                return EntityDimensions.scalable(spec.babyWidth(), spec.babyHeight());
            }
        }
        return super.getDimensions(pose);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        SpawnGroupData spawnData, CompoundTag dataTag) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, spawnData, dataTag);
        BHGeneratedCatalog.ModelSpec model = BHGeneratedCatalog.model(getSpeciesId());
        String[] variants = isBaby() ? model.babyTextures() : model.textures();
        if (variants != null && variants.length > 1) {
            entityData.set(DATA_VARIANT, random.nextInt(variants.length));
        }
        if ("thoracopterus".equals(getSpeciesId())) {
            setThoracopterusBase(random.nextInt(11));
            setThoracopterusEyes(random.nextInt(6));
            setThoracopterusFins(random.nextInt(10));
            setThoracopterusTail(random.nextInt(10));
            int sizeRoll = random.nextInt(100);
            setThoracopterusSize(sizeRoll < 30 ? 0 : sizeRoll < 80 ? 1 : 2);
        }
        if ("maip".equals(getSpeciesId()) && reason == MobSpawnType.NATURAL) {
            addTag("maip_natural");
        }
        if ("anurognathus".equals(getSpeciesId()) && !isBaby()) {
            setAnuroAir(true);
            setNoAi(true);
            setNoGravity(true);
        }
        return result;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("BHVariant", getVariant());
        tag.putInt("BHThoraBase", getThoracopterusBase());
        tag.putInt("BHThoraEyes", getThoracopterusEyes());
        tag.putInt("BHThoraFins", getThoracopterusFins());
        tag.putInt("BHThoraTail", getThoracopterusTail());
        tag.putInt("BHThoraSize", getThoracopterusSize());
        tag.putInt("BHAraArmor", getAraArmor());
        tag.putInt("BHHuehueMark", getHuehueMark());
        tag.putBoolean("BHAnuroSleeping", isAnuroSleeping());
        tag.putBoolean("BHAnuroHanging", isAnuroHanging());
        tag.putBoolean("BHAnuroAir", isAnuroAir());
        tag.putBoolean("BHAnuroClimbing", isAnuroClimbing());
        tag.putBoolean("BHAnuroEating", isAnuroEating());
        tag.putInt("BHPebaShell", getPebasiconchaShellState());
        tag.putBoolean("BHPebaClimbing", isPebasiconchaClimbing());
        tag.putBoolean("BHSaddled", bhSaddled);
        tag.putInt("BHIchtState", getIchtState());
        tag.putBoolean("BHIchtAir", isIchtAir());
        tag.putBoolean("BHIchtEating", isIchtEating());
        tag.putBoolean("BHMaipRoarCooldown", isMaipRoarCooldown());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("BHVariant")) {
            entityData.set(DATA_VARIANT, tag.getInt("BHVariant"));
        }
        setThoracopterusBase(tag.getInt("BHThoraBase"));
        setThoracopterusEyes(tag.getInt("BHThoraEyes"));
        setThoracopterusFins(tag.getInt("BHThoraFins"));
        setThoracopterusTail(tag.getInt("BHThoraTail"));
        setThoracopterusSize(tag.contains("BHThoraSize") ? tag.getInt("BHThoraSize") : 1);
        setAraArmor(tag.getInt("BHAraArmor"));
        setHuehueMark(tag.getInt("BHHuehueMark"));
        setAnuroSleeping(tag.getBoolean("BHAnuroSleeping"));
        setAnuroHanging(tag.getBoolean("BHAnuroHanging"));
        setAnuroAir(tag.getBoolean("BHAnuroAir"));
        setAnuroClimbing(tag.getBoolean("BHAnuroClimbing"));
        setAnuroEating(tag.getBoolean("BHAnuroEating"));
        setPebasiconchaShellState(tag.getInt("BHPebaShell"));
        setPebasiconchaClimbing(tag.getBoolean("BHPebaClimbing"));
        bhSaddled = tag.getBoolean("BHSaddled");
        setIchtState(tag.getInt("BHIchtState"));
        setIchtAir(tag.getBoolean("BHIchtAir"));
        setIchtEating(tag.getBoolean("BHIchtEating"));
        setMaipRoarCooldown(tag.getBoolean("BHMaipRoarCooldown"));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || isBaby() || isTame()) {
            if (isTame() && getTags().contains("knocked_out")) {
                removeTag("knocked_out");
                setNoAi(false);
            }
            return;
        }

        if ("maip".equals(getSpeciesId()) && !getTags().contains("knocked_out")) {
            var health = getHealth();
            if (health <= 30.0F) {
                addTag("knocked_out");
                setNoAi(true);
            }
        }
    }

    @Override
    public double getPassengersRidingOffset() {
        BHGeneratedCatalog.EntitySpec spec = getSpec();
        if (spec.rideable()) {
            return spec.rideSeatY();
        }
        return super.getPassengersRidingOffset();
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        int seats = getSpec().rideable() ? Math.max(1, getSpec().rideSeatCount()) : 0;
        return getSpec().rideable() && getPassengers().size() < seats && super.canAddPassenger(passenger);
    }

    private boolean isAquaticSpecies() {
        String category = getSpec().category();
        return getSpec().breathesWater()
                || "WATER_CREATURE".equals(category)
                || "WATER_AMBIENT".equals(category);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        if (getSpec().canFly()) {
            return new FlyingPathNavigation(this, level);
        }
        if (isAquaticSpecies()) {
            return new WaterBoundPathNavigation(this, level);
        }
        return super.createNavigation(level);
    }

    @Override
    public boolean canBreatheUnderwater() {
        return getSpec().breathesWater() || isAquaticSpecies() || super.canBreatheUnderwater();
    }

    @Override
    public boolean onClimbable() {
        return getSpec().canClimb() && horizontalCollision;
    }

    @Override
    protected void registerGoals() {
        BHGeneratedCatalog.EntitySpec spec = getSpec();
        goalSelector.addGoal(0, new FloatGoal(this));

        if ("dodo".equals(getSpeciesId())) {
            goalSelector.addGoal(4, new RandomSwimmingGoal(this, Math.max(0.5D, spec.speed()), 100));
        }

        if ("pebasiconcha".equals(getSpeciesId())) {
            goalSelector.addGoal(3, new net.minecraft.world.entity.ai.goal.BreedGoal(this, 1.0D));
            goalSelector.addGoal(4, new net.minecraft.world.entity.ai.goal.TemptGoal(
                    this, 1.0D,
                    net.minecraft.world.item.crafting.Ingredient.of(
                            Items.DANDELION, Items.POPPY, Items.BLUE_ORCHID, Items.ALLIUM,
                            Items.AZURE_BLUET, Items.RED_TULIP, Items.ORANGE_TULIP,
                            Items.WHITE_TULIP, Items.PINK_TULIP, Items.OXEYE_DAISY,
                            Items.CORNFLOWER, Items.LILY_OF_THE_VALLEY, Items.WITHER_ROSE,
                            Items.SUNFLOWER, Items.LILAC, Items.ROSE_BUSH, Items.PEONY,
                            Items.TORCHFLOWER, Items.PITCHER_PLANT), false));
            goalSelector.addGoal(6, new WaterAvoidingRandomStrollGoal(this, Math.max(0.5D, spec.speed())));
            goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 6.0F));
            goalSelector.addGoal(8, new RandomLookAroundGoal(this));
            return;
        }

        if (spec.tameable()) {
            goalSelector.addGoal(1, new SitWhenOrderedToGoal(this));
            goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.0D, 10.0F, 2.0F, false));
            targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
            targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
        }

        if ("thylacine".equals(getSpeciesId())) {
            targetSelector.addGoal(0, new net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<>(
                    this, net.minecraft.world.entity.LivingEntity.class, 10, true, false,
                    target -> target != this && (target.getTags().contains("colera_tilacino")
                            || target.getTags().contains("presa_tilacino") && isThylacineHerbivore(target))));
        }

        if (spec.damage() > 0.0F) {
            goalSelector.addGoal(2, new MeleeAttackGoal(this, Math.max(0.6D, spec.speed() * 1.25D), true));
            targetSelector.addGoal(3, new HurtByTargetGoal(this));
        }

        if (isAquaticSpecies()) {
            goalSelector.addGoal(4, new RandomSwimmingGoal(this, Math.max(0.5D, spec.speed()), 40));
        } else if (spec.canFly()) {
            goalSelector.addGoal(5, new RandomStrollGoal(this, Math.max(0.5D, spec.speed()), 40));
        } else {
            goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, Math.max(0.5D, spec.speed())));
        }

        if (!isAquaticSpecies() && !spec.canFly()) {
            goalSelector.addGoal(6, new PanicGoal(this, 1.3D));
        }
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    private boolean isThylacineHerbivore(net.minecraft.world.entity.LivingEntity target) {
        if (target instanceof net.minecraft.world.entity.player.Player) {
            return false;
        }
        if (target instanceof BHCreatureEntity creature) {
            return java.util.Arrays.asList(creature.getSpec().families()).contains("herbivore")
                    || java.util.Arrays.asList(creature.getSpec().families()).contains("sheep")
                    || java.util.Arrays.asList(creature.getSpec().families()).contains("rabbit")
                    || java.util.Arrays.asList(creature.getSpec().families()).contains("chicken");
        }
        return target instanceof net.minecraft.world.entity.animal.Sheep
                || target instanceof net.minecraft.world.entity.animal.Rabbit
                || target instanceof net.minecraft.world.entity.animal.Chicken
                || target instanceof net.minecraft.world.entity.animal.Cow
                || target instanceof net.minecraft.world.entity.animal.Pig
                || target instanceof net.minecraft.world.entity.animal.goat.Goat;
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
        if ("pebasiconcha".equals(getSpeciesId()) && getPebasiconchaShellState() != 0) {
            return false;
        }
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        for (String breedItem : getSpec().breedItems()) {
            if (breedItem.equals(id)) {
                return true;
            }
        }
        return false;
    }

    private boolean isDunkleoTameFood(String itemId) {
        return switch (itemId) {
            case "raw_fish_skewers_with_cod", "cooked_fish_skewers_with_cod",
                    "raw_fish_skewers_with_tropical_fish", "cooked_fish_skewers_with_tropical_fish",
                    "cod", "salmon", "tropical_fish", "pufferfish", "bone" -> true;
            default -> false;
        };
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        BHGeneratedCatalog.EntitySpec spec = getSpec();
        if (player.getVehicle() == this && switch (getSpeciesId()) {
            case "gallimimus", "huehuecanauhtlus", "lambeosaurus", "maip", "hutaraptor" -> true;
            default -> false;
        }) {
            if (!level().isClientSide) {
                addTag("boh_rider_roar");
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if ("huehuecanauhtlus".equals(getSpeciesId()) && isTame() && !isBaby()
                && stack.is(Items.WATER_BUCKET) && getHuehueMark() == 0) {
            if (!level().isClientSide) {
                setHuehueMark(3);
                if (!player.getAbilities().instabuild) {
                    if (stack.getCount() == 1) {
                        player.setItemInHand(hand, Items.BUCKET.getDefaultInstance());
                    } else {
                        stack.shrink(1);
                        ItemStack emptyBucket = Items.BUCKET.getDefaultInstance();
                        if (!player.getInventory().add(emptyBucket)) {
                            player.drop(emptyBucket, false);
                        }
                    }
                }
                level().playSound(null, blockPosition(), SoundEvents.BUCKET_EMPTY,
                        SoundSource.NEUTRAL, 0.8F, 1.0F);
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if ("ara_erythrocephala".equals(getSpeciesId()) && isTame() && !isBaby()) {
            int armorLevel = araHelmetLevel(stack);
            if (armorLevel > 0 && getAraArmor() == 0) {
                if (!level().isClientSide) {
                    setAraArmor(armorLevel);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                }
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
            if (stack.is(Items.SHEARS) && getAraArmor() > 0) {
                if (!level().isClientSide) {
                    dropAraHelmet();
                    setAraArmor(0);
                }
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
        }
        if ("dodo".equals(getSpeciesId()) && isTame() && !isBaby()
                && BHGameplayEvents.startDodoFlowerDig(this, player, stack)) {
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (!isTame() && spec.tameable() && !stack.isEmpty()
                && (!spec.tameRequiresBaby() || isBaby())
                && (!spec.tameRequiresKnockout() || getTags().contains("knocked_out"))) {
            String heldId = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
            boolean dunkleoBabyFood = "dunkleosteus".equals(getSpeciesId()) && isBaby() && isDunkleoTameFood(heldId);
            boolean matches = dunkleoBabyFood;
            if (!matches) {
                for (String tameItem : spec.tameItems()) {
                    if (tameItem.equals(heldId)) {
                        matches = true;
                        break;
                    }
                }
            }
            if (matches) {
                if (!level().isClientSide) {
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                    float tameChance = "dodo".equals(getSpeciesId()) && isBaby() ? 0.3F : spec.tameChance();
                    if (random.nextFloat() < Math.max(0.0F, Math.min(1.0F, tameChance))) {
                        tame(player);
                        removeTag("knocked_out");
                        setNoAi(false);
                        navigation.stop();
                        setTarget(null);
                        level().broadcastEntityEvent(this, (byte) 7);
                    } else {
                        level().broadcastEntityEvent(this, (byte) 6);
                    }
                }
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
        }

        if (spec.rideable() && !player.isPassenger()) {
            if (stack.is(Items.SADDLE) && !bhSaddled && spec.rideRequiresSaddle()) {
                if (!level().isClientSide) {
                    bhSaddled = true;
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                }
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
            if (!spec.rideRequiresSaddle() || bhSaddled) {
                if (!level().isClientSide) {
                    player.startRiding(this);
                }
                return InteractionResult.sidedSuccess(level().isClientSide);
            }
        }

        if (isTame() && isOwnedBy(player) && player.isShiftKeyDown()) {
            if (!level().isClientSide) {
                setOrderedToSit(!isOrderedToSit());
                navigation.stop();
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    private static int araHelmetLevel(ItemStack stack) {
        String id = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        return switch (id) {
            case "copper_ara_erythrocephala_helmet" -> 1;
            case "gold_ara_erythrocephala_helmet" -> 2;
            case "iron_ara_erythrocephala_helmet" -> 3;
            case "diamond_ara_erythrocephala_helmet" -> 4;
            case "netherite_ara_erythrocephala_helmet" -> 5;
            default -> 0;
        };
    }

    private void dropAraHelmet() {
        String id = switch (getAraArmor()) {
            case 1 -> "copper_ara_erythrocephala_helmet";
            case 2 -> "gold_ara_erythrocephala_helmet";
            case 3 -> "iron_ara_erythrocephala_helmet";
            case 4 -> "diamond_ara_erythrocephala_helmet";
            case 5 -> "netherite_ara_erythrocephala_helmet";
            default -> null;
        };
        if (id == null) {
            return;
        }
        var item = BHRegistries.REGISTERED_ITEMS.get(id);
        if (item != null) {
            net.minecraft.world.entity.item.ItemEntity dropped =
                    new net.minecraft.world.entity.item.ItemEntity(level(), getX(), getY() + 0.6D, getZ(),
                            new ItemStack(item.get()));
            dropped.setDefaultPickUpDelay();
            level().addFreshEntity(dropped);
        }
    }

    @Override
    public boolean canMate(Animal otherAnimal) {
        if (!(otherAnimal instanceof BHCreatureEntity other) || !getSpeciesId().equals(other.getSpeciesId())) {
            return false;
        }
        if (getSpec().breedRequiresTame() && (!isTame() || !other.isTame())) {
            return false;
        }
        return super.canMate(otherAnimal);
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        String babyType = getSpec().breedBabyType();
        if (!babyType.isEmpty()) {
            var eggType = BHRegistries.INCUBATING_EGGS.get(babyType);
            if (eggType != null) {
                return eggType.get().create(level);
            }
            var offspringType = BHRegistries.ENTITIES.get(babyType);
            if (offspringType != null) {
                return offspringType.get().create(level);
            }
        }
        @SuppressWarnings("unchecked")
        EntityType<? extends BHCreatureEntity> sameType = (EntityType<? extends BHCreatureEntity>) getType();
        return new BHCreatureEntity(sameType, level);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, 5, state -> {
            if ("lambeosaurus".equals(getSpeciesId()) && isLambeGrazing()) {
                return state.setAndContinue(RawAnimation.begin().thenPlay(isBaby()
                        ? "animation.lambeosaurus.baby.grazing" : "animation.lambeosaurus.grazing"));
            }
            if (isRiderAttacking()) {
                String attack = switch (getSpeciesId()) {
                    case "gallimimus" -> "animation.gallimimus.attack";
                    case "huehuecanauhtlus" -> "animation.huehuecanauhtlus.attack";
                    case "lambeosaurus" -> "animation.lambeosaurus.attack1";
                    case "maip" -> "animation.maip.attack";
                    case "hutaraptor" -> "animation.hutaraptor.attack";
                    default -> null;
                };
                if (attack != null) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay(attack));
                }
            }
            if (isRiderRoaring()) {
                String roar = switch (getSpeciesId()) {
                    case "gallimimus" -> "animation.gallimimus.scream";
                    case "huehuecanauhtlus" -> "animation.huehuecanauhtlus.roar";
                    case "lambeosaurus" -> "animation.lambeosaurus.scream";
                    case "maip" -> "animation.maip.roar";
                    case "hutaraptor" -> "animation.hutaraptor.roar";
                    default -> null;
                };
                if (roar != null) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay(roar));
                }
            }
            if ("postosuchus".equals(getSpeciesId())) {
                if (isPostoRoaring()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay(isBaby()
                            ? "animation.postosuchus.baby.roar" : "animation.postosuchus.roar"));
                }
                if (isPostoSleeping() || isSleeping()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.postosuchus.baby.sleep" : "animation.postosuchus.sleep"));
                }
                if (isPostoShaking()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay(isBaby()
                            ? "animation.postosuchus.baby.shake" : "animation.postosuchus.shake"));
                }
                if (isPostoWaterRunning()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.postosuchus.baby.run" : "animation.postosuchus.run"));
                }
                if (isInWater()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.postosuchus.baby.swim" : "animation.postosuchus.swim"));
                }
                String animation = isSprinting() ? "animation.postosuchus.run"
                        : state.isMoving() ? "animation.postosuchus.walk" : "animation.postosuchus.idle";
                if (isBaby()) {
                    animation = isSprinting() ? "animation.postosuchus.baby.run"
                            : state.isMoving() ? "animation.postosuchus.baby.walk" : "animation.postosuchus.baby.idle";
                }
                return state.setAndContinue(RawAnimation.begin().thenLoop(animation));
            }

            if ("thylacine".equals(getSpeciesId())) {
                if (isThylacineRoaring()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay(isBaby()
                            ? "animation.thylacine.baby.roar" : "animation.thylacine.roar"));
                }
                if (isSleeping()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.thylacine.baby.sleep" : "animation.thylacine.sleep"));
                }
                if (isSprinting() || getTarget() != null) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.thylacine.baby.run" : "animation.thylacine.run"));
                }
                if (state.isMoving()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.thylacine.baby.walk" : "animation.thylacine.walk"));
                }
                return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                        ? "animation.thylacine.baby.idle" : "animation.thylacine.idle"));
            }

            if ("huehuecanauhtlus".equals(getSpeciesId())) {
                if (isHuehueDashing()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.huehuecanauhtlus.lunge"));
                }
                if (isHuehueSpitting()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay("animation.huehuecanauhtlus.split"));
                }
                if (getHuehueMark() == 2) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.huehuecanauhtlus.irrigating"));
                }
                if (getHuehueMark() == 1) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay("animation.huehuecanauhtlus.roar"));
                }
                if (isSleeping()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.huehuecanauhtlus.baby.sleep" : "animation.huehuecanauhtlus.sleep"));
                }
                if (isOrderedToSit() || isPassenger()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.huehuecanauhtlus.baby.sit" : "animation.huehuecanauhtlus.sit"));
                }
                if (isSprinting() || getTarget() != null) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.huehuecanauhtlus.baby.run" : "animation.huehuecanauhtlus.run"));
                }
                if (isInWater()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.huehuecanauhtlus.baby.swim" : "animation.huehuecanauhtlus.swim"));
                }
                if (state.isMoving()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.huehuecanauhtlus.baby.walk" : "animation.huehuecanauhtlus.walk"));
                }
                return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                        ? "animation.huehuecanauhtlus.baby.idle" : "animation.huehuecanauhtlus.idle"));
            }

            if ("hutaraptor".equals(getSpeciesId())) {
                if (canDance() && !isBaby() && onGround() && !state.isMoving()
                        && !isPassenger() && !isOrderedToSit() && getTarget() == null
                        && !isSleeping() && !isInWater()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.hutaraptor.dance"));
                }
                if (isHutaraptorGliding()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.hutaraptor.pounce"));
                }
                if (isSprinting() || getTarget() != null) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.hutaraptor.run"));
                }
                if (isInWater()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.hutaraptor.swim"));
                }
                if (state.isMoving()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.hutaraptor.walk"));
                }
                return state.setAndContinue(RawAnimation.begin().thenLoop("animation.hutaraptor.idle"));
            }

            if ("ichtyornis".equals(getSpeciesId())) {
                if (isIchtEating()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay(isBaby()
                            ? "animation.ichtyornis.baby.eat" : "animation.ichtyornis.eat"));
                }
                if (isBaby() && isIchtCalling()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay("animation.ichtyornis.baby.extra"));
                }
                if (!isBaby() && isIchtAttacking()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay("animation.ichtyornis.attack"));
                }
                if (isPassenger()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.ichtyornis.idle"));
                }
                if (getIchtState() == 2) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.ichtyornis.dive"));
                }
                if (getIchtState() == 1) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.ichtyornis.glide"));
                }
                if (isInWater()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.ichtyornis.baby.swim" : "animation.ichtyornis.swim"));
                }
                if (isIchtAir() || !onGround()) {
                    String flight = state.isMoving() ? "animation.ichtyornis.fly" : "animation.ichtyornis.fly_idle";
                    return state.setAndContinue(RawAnimation.begin().thenLoop(flight));
                }
                if (state.isMoving()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.ichtyornis.baby.walk" : "animation.ichtyornis.walk"));
                }
                return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                        ? "animation.ichtyornis.baby.idle" : "animation.ichtyornis.idle"));
            }

            if ("baluar".equals(getSpeciesId())) {
                if (isBaluarEating()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay(isBaby()
                            ? "animation.baluar.baby.eat" : "animation.baluar.eat"));
                }
                if (isBaluarGliding() || isPassenger() && !onGround()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.baluar.baby.fly" : "animation.baluar.fly"));
                }
                if (isBaluarFleeing() || isSprinting()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.baluar.baby.run" : "animation.baluar.run"));
                }
                if (isOrderedToSit()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.baluar.baby.sit" : "animation.baluar.sit"));
                }
                if (isSleeping()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.baluar.baby.sleep" : "animation.baluar.sleep"));
                }
                if (isInWater()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.baluar.baby.swim" : "animation.baluar.swim"));
                }
                if (onClimbable()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.baluar.baby.climb" : "animation.baluar.climb"));
                }
                if (state.isMoving()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.baluar.baby.walk" : "animation.baluar.walk"));
                }
                return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                        ? "animation.baluar.baby.idle" : "animation.baluar.idle"));
            }

            if ("ara_erythrocephala".equals(getSpeciesId())) {
                if (isAraMissile()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay("animation.ara_erythrocephala.shooted"));
                }
                if (isPassenger() || isOrderedToSit()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.ara_erythrocephala.baby.sit" : "animation.ara_erythrocephala.sit"));
                }
                if (isInWater()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.ara_erythrocephala.baby.swim" : "animation.ara_erythrocephala.swim"));
                }
                if (isSleeping()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.ara_erythrocephala.baby.sleep" : "animation.ara_erythrocephala.sleep"));
                }
                if (getSpec().canFly() && !onGround()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.ara_erythrocephala.baby.fly" : "animation.ara_erythrocephala.fly"));
                }
                if (state.isMoving()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.ara_erythrocephala.baby.move" : "animation.ara_erythrocephala.move"));
                }
                return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                        ? "animation.ara_erythrocephala.baby.idle" : "animation.ara_erythrocephala.idle"));
            }

            if ("gran_alca".equals(getSpeciesId())) {
                if (isAlcaSleeping()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.gran_alca.baby_sleep" : "animation.gran_alca.sleep"));
                }
                if (isAlcaSitting()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.gran_alca.baby_sit" : "animation.gran_alca.sit"));
                }
                if (isAlcaRoaring()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay("animation.gran_alca.roar"));
                }
                if (isAlcaJumping()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay("animation.gran_alca.jump"));
                }
                if (isAlcaDiving()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay("animation.gran_alca.dive"));
                }
                if (isAlcaSliding()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.gran_alca.baby_slide" : "animation.gran_alca.slide"));
                }
                if (isAlcaWet() || isInWater()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.gran_alca.baby_swim" : "animation.gran_alca.swim"));
                }
                if (isAlcaEating()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay(isBaby()
                            ? "animation.gran_alca.baby_eat" : "animation.gran_alca.eat"));
                }
                if (state.isMoving()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.gran_alca.baby_walk" : "animation.gran_alca.walk"));
                }
                return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                        ? "animation.gran_alca.baby_idle" : "animation.gran_alca.idle"));
            }

            if ("dodo".equals(getSpeciesId())) {
                if (canDance() && !isBaby() && onGround() && !state.isMoving()
                        && !isPassenger() && !isOrderedToSit() && getTarget() == null
                        && !isSleeping() && !isInWater()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.dodo.dance"));
                }
                if (getDodoAction() == 1 && !isDodoWet() && !isBaby()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay("animation.dodo.escarbar"));
                }
                if (getDodoAction() == 2 && !isDodoWet() && !isBaby()) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay("animation.dodo.eat"));
                }
                if (isDodoWet() || isInWater()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.dodo.baby.swim" : "animation.dodo.swim"));
                }
                if (isSleeping()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.dodo.baby.sleep" : "animation.dodo.asslep"));
                }
                if (isOrderedToSit() || isPassenger()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.dodo.baby.sit" : "animation.dodo.sit"));
                }
                if (isSprinting()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.dodo.baby.run" : "animation.dodo.run"));
                }
                if (state.isMoving()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.dodo.baby.walk" : "animation.dodo.walk"));
                }
                return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                        ? "animation.dodo.baby.idle" : "animation.dodo.idle"));
            }

            if ("microraptor".equals(getSpeciesId())) {
                if (isTame() && isOrderedToSit()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.microraptor.baby.sit" : "animation.microraptor.sit"));
                }
                if (isInWater()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.microraptor.baby.swim" : "animation.microraptor.swim"));
                }
                if (!isBaby() && isMicroraptorGliding()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.microraptor.fall"));
                }
                if (!isBaby() && onClimbable()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.microraptor.climb"));
                }
                if (isSprinting()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.microraptor.baby.run" : "animation.microraptor.run"));
                }
                if (state.isMoving()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                            ? "animation.microraptor.baby.walk" : "animation.microraptor.walk"));
                }
                return state.setAndContinue(RawAnimation.begin().thenLoop(isBaby()
                        ? "animation.microraptor.baby.idle" : "animation.microraptor.idle"));
            }

            if ("anurognathus".equals(getSpeciesId())) {
                if (isAnuroSleeping()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.anurognathus.sleep"));
                }
                if (isAnuroHanging()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.anurognathus.hang"));
                }
                if (isAnuroEating()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.anurognathus.eat"));
                }
                if (isAnuroClimbing()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.anurognathus.climb"));
                }
                if (isAnuroAir() || !onGround()) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.anurognathus.fly"));
                }
                String anuroMovement = isSprinting() ? "animation.anurognathus.run"
                        : state.isMoving() ? "animation.anurognathus.walk" : "animation.anurognathus.idle";
                return state.setAndContinue(RawAnimation.begin().thenLoop(anuroMovement));
            }

            if ("gallimimus".equals(getSpeciesId())) {
                if (getGallimimusBuryState() == 1) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay("animation.gallimimus.abajo"));
                }
                if (getGallimimusBuryState() == 2) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.gallimimus.abajo_idel"));
                }
                if (getGallimimusBuryState() == 3) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay("animation.gallimimus.arriba"));
                }
                if (getGallimimusBuryState() == 4) {
                    return state.setAndContinue(RawAnimation.begin().thenLoop("animation.gallimimus.run"));
                }
                if (getGallimimusAction() == 1) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay("animation.gallimimus.shake_once"));
                }
                if (getGallimimusAction() == 2) {
                    return state.setAndContinue(RawAnimation.begin().thenPlay("animation.gallimimus.scream"));
                }
                if (isGallimimusFlapping() && !onGround() && !isInWater()) {
                    String fallAnimation = isBaby()
                            ? "animation.gallimimus.baby.caer"
                            : "animation.gallimimus.jump";
                    return state.setAndContinue(RawAnimation.begin().thenLoop(fallAnimation));
                }
                if (isGallimimusWet()) {
                    String swimAnimation = isBaby()
                            ? "animation.gallimimus.baby.run"
                            : "animation.gallimimus.swim";
                    return state.setAndContinue(RawAnimation.begin().thenLoop(swimAnimation));
                }
                String galliMovement;
                if (isBaby()) {
                    galliMovement = isSprinting()
                            ? "animation.gallimimus.baby.run"
                            : state.isMoving() ? "animation.gallimimus.baby.walk" : "animation.gallimimus.baby.idle";
                } else {
                    galliMovement = isSprinting() ? "animation.gallimimus.run"
                            : state.isMoving() ? "animation.gallimimus.walk_2" : "animation.gallimimus.idle";
                }
                return state.setAndContinue(RawAnimation.begin().thenLoop(galliMovement));
            }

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
