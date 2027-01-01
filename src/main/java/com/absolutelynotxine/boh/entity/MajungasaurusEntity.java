package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

import java.util.Set;
import java.util.UUID;

public final class MajungasaurusEntity extends GroundCreatureEntity {
    private static final EntityDataAccessor<Integer> MARK_VARIANT =
            SynchedEntityData.defineId(MajungasaurusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COLOR_VARIANT =
            SynchedEntityData.defineId(MajungasaurusEntity.class, EntityDataSerializers.INT);

    private static final int STATE_NORMAL = 0;
    private static final int STATE_ROARING = 1;
    private static final int STATE_STALKING = 2;
    private static final int STATE_SLEEPING = 3;
    private static final int STATE_EATING = 4;
    private static final int STATE_WAKING = 6;

    private static final int ROAR_DURATION_TICKS = 68;
    private static final int WAKE_DURATION_TICKS = 40;
    private static final int EAT_DURATION_TICKS = 76;
    private static final Set<String> MEAT_ITEM_IDS = Set.of(
            "boh:raw_big_beast_meat",
            "boh:cooked_big_beast_meat",
            "boh:raw_medium_beast_meat",
            "boh:cooked_medium_beast_meat",
            "boh:raw_small_beast_meat",
            "boh:cooked_small_beast_meat",
            "boh:raw_lambeosaurus_meat",
            "boh:cooked_lambeosaurus_meat",
            "boh:raw_baluar_thigh",
            "boh:cooked_baluar_thigh",
            "minecraft:beef",
            "minecraft:cooked_beef",
            "minecraft:porkchop",
            "minecraft:cooked_porkchop",
            "minecraft:mutton",
            "minecraft:cooked_mutton",
            "minecraft:chicken",
            "minecraft:cooked_chicken",
            "minecraft:rabbit",
            "minecraft:cooked_rabbit",
            "minecraft:rotten_flesh"
    );

    private int wakingTicks;
    private int roaringTicks;
    private int eatingTicks;
    private int nextFoodSearchTick;
    private UUID engagedTarget;

    public MajungasaurusEntity(EntityType<? extends MajungasaurusEntity> type, Level level) {
        super(type, level);
        if (!level.isClientSide) {
            this.setColorVariant(this.random.nextInt(2));
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(MARK_VARIANT, STATE_NORMAL);
        this.entityData.define(COLOR_VARIANT, 0);
    }

    public int getMarkVariant() {
        return this.entityData.get(MARK_VARIANT);
    }

    public int getColorVariant() {
        return this.entityData.get(COLOR_VARIANT);
    }

    private void setColorVariant(int variant) {
        this.entityData.set(COLOR_VARIANT, Math.floorMod(variant, 2));
    }

    private void setMarkVariant(int state) {
        this.entityData.set(MARK_VARIANT, state);
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement == null) {
            return;
        }
        double speed = switch (state) {
            case STATE_ROARING, STATE_SLEEPING, STATE_EATING, STATE_WAKING -> 0.0D;
            case STATE_STALKING -> 0.12D;
            default -> 0.22D;
        };
        movement.setBaseValue(speed);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 90.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.22D)
                .add(Attributes.ATTACK_DAMAGE, 16.0D)
                .add(Attributes.FOLLOW_RANGE, 48.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.5D, true));
        this.goalSelector.addGoal(5, new RandomStrollGoal(this, 1.0D) {
            @Override
            public boolean canUse() {
                return MajungasaurusEntity.this.getMarkVariant() != STATE_SLEEPING
                        && MajungasaurusEntity.this.getMarkVariant() != STATE_ROARING
                        && MajungasaurusEntity.this.getMarkVariant() != STATE_WAKING
                        && MajungasaurusEntity.this.getMarkVariant() != STATE_EATING
                        && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return MajungasaurusEntity.this.getMarkVariant() != STATE_SLEEPING
                        && MajungasaurusEntity.this.getMarkVariant() != STATE_ROARING
                        && MajungasaurusEntity.this.getMarkVariant() != STATE_WAKING
                        && MajungasaurusEntity.this.getMarkVariant() != STATE_EATING
                        && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(9, new RandomLookAroundGoal(this));

        this.targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                LivingEntity attacker = MajungasaurusEntity.this.getLastHurtByMob();
                return MajungasaurusEntity.this.isGroundTarget(attacker) && super.canUse();
            }
        });
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(
                this,
                LivingEntity.class,
                10,
                true,
                false,
                this::canHunt
        ));
    }

    @Override
    public SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            MobSpawnType reason,
            SpawnGroupData spawnData,
            CompoundTag dataTag
    ) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, spawnData, dataTag);
        this.setColorVariant(this.random.nextInt(2));
        this.setMarkVariant(this.isDaytime() ? STATE_SLEEPING : STATE_NORMAL);
        return result;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return EntityDimensions.scalable(1.6F, 3.0F);
    }

    @Override
    public boolean causeFallDamage(float fallDistance, float multiplier, DamageSource source) {
        return false;
    }

    private boolean isDaytime() {
        return Math.floorMod(this.level().getDayTime(), 24000L) < 12000L;
    }

    private boolean isGroundTarget(LivingEntity target) {
        return target != null
                && target.isAlive()
                && target != this
                && target.onGround()
                && !target.isInWater();
    }

    private boolean canHunt(LivingEntity target) {
        if (!this.isGroundTarget(target)) {
            return false;
        }
        double distance = this.distanceToSqr(target);
        if (this.getMarkVariant() == STATE_SLEEPING) {
            return target instanceof Player && distance <= 36.0D;
        }
        double range = this.isDaytime() ? 12.0D : 48.0D;
        return distance <= range * range;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        boolean day = this.isDaytime();
        if (!day && this.getMarkVariant() == STATE_SLEEPING) {
            this.setMarkVariant(STATE_NORMAL);
        }

        LivingEntity target = this.getTarget();
        if (target != null && target.isAlive()) {
            UUID targetId = target.getUUID();
            if (!targetId.equals(this.engagedTarget)) {
                this.engagedTarget = targetId;
                if (this.getMarkVariant() == STATE_SLEEPING) {
                    this.beginWake();
                } else if (this.getMarkVariant() == STATE_NORMAL) {
                    this.beginEngagement(day);
                }
            }
        } else {
            this.engagedTarget = null;
            if (this.getMarkVariant() == STATE_STALKING) {
                this.setMarkVariant(STATE_NORMAL);
            }
        }

        if (this.wakingTicks > 0) {
            this.wakingTicks--;
            this.getNavigation().stop();
            if (this.wakingTicks == 0) {
                this.startRoar();
            }
            return;
        }
        if (this.roaringTicks > 0) {
            this.roaringTicks--;
            this.getNavigation().stop();
            if (this.roaringTicks == 0) {
                this.setMarkVariant(STATE_NORMAL);
            }
            return;
        }
        if (this.eatingTicks > 0) {
            this.eatingTicks--;
            this.getNavigation().stop();
            if (this.eatingTicks == 0) {
                this.setMarkVariant(STATE_NORMAL);
            }
            return;
        }

        if (day && this.getTarget() == null && this.onGround() && !this.isInWater()
                && this.getMarkVariant() == STATE_NORMAL) {
            this.setMarkVariant(STATE_SLEEPING);
            this.getNavigation().stop();
            return;
        }

        if (this.getTarget() == null && this.getMarkVariant() != STATE_SLEEPING
                && this.getMarkVariant() != STATE_STALKING) {
            this.tickMeatPickup();
        }
    }

    private void beginEngagement(boolean day) {
        if (day || this.random.nextFloat() >= 0.75F) {
            this.startRoar();
        } else {
            this.setMarkVariant(STATE_STALKING);
        }
    }

    private void beginWake() {
        this.setMarkVariant(STATE_WAKING);
        this.wakingTicks = WAKE_DURATION_TICKS;
        this.getNavigation().stop();
    }

    private void startRoar() {
        this.setMarkVariant(STATE_ROARING);
        this.roaringTicks = ROAR_DURATION_TICKS;
        this.getNavigation().stop();
        this.playSound(SoundEvents.RAVAGER_ROAR, 1.0F, 0.85F);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (!hurt || this.level().isClientSide) {
            return hurt;
        }
        if (this.getMarkVariant() == STATE_SLEEPING) {
            this.beginWake();
        } else if (this.getMarkVariant() == STATE_STALKING) {
            this.setMarkVariant(STATE_NORMAL);
        }
        return true;
    }

    @Override
    public boolean doHurtTarget(net.minecraft.world.entity.Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit) {
            if (target instanceof LivingEntity living && living.isAlive()) {
                living.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 200, 0));
            }
            this.engagedTarget = null;
            this.setMarkVariant(STATE_NORMAL);
        }
        return hit;
    }

    private void tickMeatPickup() {
        if (this.isInWater() || !this.onGround() || this.tickCount < this.nextFoodSearchTick) {
            return;
        }
        this.nextFoodSearchTick = this.tickCount + 20;
        ItemEntity food = this.level().getEntitiesOfClass(
                ItemEntity.class,
                this.getBoundingBox().inflate(10.0D),
                item -> this.isMeat(item.getItem())
        ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
        if (food == null) {
            return;
        }

        if (this.distanceToSqr(food) > 4.0D) {
            this.getNavigation().moveTo(food, 1.3D);
            return;
        }

        ItemStack stack = food.getItem();
        if (stack.getCount() > 1) {
            stack.shrink(1);
            food.setItem(stack);
        } else {
            food.discard();
        }
        this.heal(6.0F);
        this.getNavigation().stop();
        this.setMarkVariant(STATE_EATING);
        this.eatingTicks = EAT_DURATION_TICKS;
    }

    private boolean isMeat(ItemStack stack) {
        return MEAT_ITEM_IDS.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
    }

    @Override
    protected Item[] getTamingItems() {
        return new Item[0];
    }

    @Override
    protected Item[] getTemptItems() {
        return new Item[0];
    }

    @Override
    protected Item[] getBreedingItems() {
        return new Item[0];
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("MarkVariant", this.getMarkVariant());
        tag.putInt("ColorVariant", this.getColorVariant());
        tag.putInt("WakingTicks", this.wakingTicks);
        tag.putInt("RoaringTicks", this.roaringTicks);
        tag.putInt("EatingTicks", this.eatingTicks);
        tag.putInt("NextFoodSearchDelay", Math.max(0, this.nextFoodSearchTick - this.tickCount));
        if (this.engagedTarget != null) {
            tag.putUUID("EngagedTarget", this.engagedTarget);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setColorVariant(tag.getInt("ColorVariant"));
        this.setMarkVariant(Math.max(STATE_NORMAL, Math.min(STATE_WAKING, tag.getInt("MarkVariant"))));
        this.wakingTicks = Math.max(0, tag.getInt("WakingTicks"));
        this.roaringTicks = Math.max(0, tag.getInt("RoaringTicks"));
        this.eatingTicks = Math.max(0, tag.getInt("EatingTicks"));
        this.nextFoodSearchTick = this.tickCount + Math.max(0, tag.getInt("NextFoodSearchDelay"));
        this.engagedTarget = tag.hasUUID("EngagedTarget") ? tag.getUUID("EngagedTarget") : null;
    }
}
