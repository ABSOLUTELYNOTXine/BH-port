package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

public final class MicroraptorEntity extends GroundCreatureEntity {
    private static final EntityDataAccessor<Integer> VARIANT =
            SynchedEntityData.defineId(MicroraptorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(MicroraptorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> GLIDING =
            SynchedEntityData.defineId(MicroraptorEntity.class, EntityDataSerializers.BOOLEAN);

    private static final int ACTION_NONE = 0;
    private static final int ACTION_SLEEPING = 1;
    private static final int ACTION_CHIRPING = 2;
    private static final int BABY_GROWTH_TICKS = 1_200;
    private static final int CHIRP_TICKS = 52;
    private static final int FIND_MOUNT_DELAY = 100;

    private static final Set<Item> SEEDS = Set.of(
            Items.WHEAT_SEEDS, Items.PUMPKIN_SEEDS, Items.BEETROOT_SEEDS,
            Items.MELON_SEEDS, Items.TORCHFLOWER_SEEDS, Items.PITCHER_POD
    );

    private int actionTicks;
    private int chirpCooldownTicks;
    private int mountDelayTicks;
    private int treeJumpCooldownTicks;
    private int nextNapCheckTick;
    private int nextEatTick;
    private boolean noAiBeforeAction;
    private Boolean lastBabyState;

    public MicroraptorEntity(EntityType<? extends MicroraptorEntity> type, Level level) {
        super(type, level);
        this.setCanPickUpLoot(true);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(VARIANT, 0);
        this.entityData.define(ACTION, ACTION_NONE);
        this.entityData.define(GLIDING, false);
    }

    public int getVariant() {
        return this.entityData.get(VARIANT);
    }

    private void setVariant(int variant) {
        this.entityData.set(VARIANT, Math.floorMod(variant, 4));
    }

    public void initializeHatchVariant() {
        this.setVariant(this.random.nextInt(4));
        this.lastBabyState = null;
        this.updateAgeState();
    }

    public boolean isSleeping() {
        return this.entityData.get(ACTION) == ACTION_SLEEPING;
    }

    public boolean isChirping() {
        return this.entityData.get(ACTION) == ACTION_CHIRPING;
    }

    public boolean isGliding() {
        return this.entityData.get(GLIDING);
    }

    private boolean isBusy() {
        return this.entityData.get(ACTION) != ACTION_NONE;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(
                this, Monster.class, 16.0F, 2.5D, 2.5D
        ) {
            @Override
            public boolean canUse() {
                return !MicroraptorEntity.this.isBusy() && super.canUse();
            }
        });
    }

    @Override
    protected Item[] getBreedingItems() {
        return SEEDS.toArray(Item[]::new);
    }

    @Override
    protected Item[] getTamingItems() {
        return SEEDS.toArray(Item[]::new);
    }

    @Override
    protected Item[] getTemptItems() {
        return SEEDS.toArray(Item[]::new);
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return !this.isBaby() && SEEDS.contains(stack.getItem());
    }

    @Override
    public boolean wantsToPickUp(ItemStack stack) {
        return !this.isBaby() && SEEDS.contains(stack.getItem())
                && this.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty();
    }

    @Override
    protected void pickUpItem(net.minecraft.world.entity.item.ItemEntity itemEntity) {
        if (this.wantsToPickUp(itemEntity.getItem())) {
            super.pickUpItem(itemEntity);
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (this.isTame() && this.isOwnedBy(player) && !this.isBusy()) {
            float healing = this.getHealingAmount(stack.getItem());
            if (healing > 0.0F && this.getHealth() < this.getMaxHealth()) {
                if (!this.level().isClientSide) {
                    this.heal(healing);
                    if (!player.getAbilities().instabuild) {
                        stack.shrink(1);
                    }
                }
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }
        }
        return super.mobInteract(player, hand);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }
        this.updateAgeState();
        this.updateSlowFalling();
        this.updateGlideState();
        this.updateRiderDismount();

        if (this.isBusy()) {
            if (this.isSleeping()) {
                if (!this.canNapNow()) {
                    this.finishAction();
                }
            } else {
                this.actionTicks--;
                if (this.actionTicks <= 0) {
                    this.finishAction();
                    this.chirpCooldownTicks = 300 + this.random.nextInt(601);
                }
            }
            if (this.isBusy()) {
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
                return;
            }
        }

        if (this.chirpCooldownTicks > 0) {
            this.chirpCooldownTicks--;
        } else if (this.getTarget() == null) {
            this.beginAction(ACTION_CHIRPING, CHIRP_TICKS);
        } else {
            this.chirpCooldownTicks = 100;
        }

        if (this.tryNap()) {
            return;
        }
        this.tryEatCarriedSeed();
        this.tryFindMount();
        this.tryJumpToNearbyTree();
    }

    private void updateAgeState() {
        boolean baby = this.isBaby();
        if (this.lastBabyState == null || this.lastBabyState != baby) {
            this.refreshDimensions();
            this.lastBabyState = baby;
        }
        var speed = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            double desired = baby ? 0.10D : 0.15D;
            if (Math.abs(speed.getBaseValue() - desired) > 0.0001D) {
                speed.setBaseValue(desired);
            }
        }
    }

    private void updateSlowFalling() {
        if (this.isBaby() || this.tickCount % 40 != 0) {
            return;
        }
        MobEffectInstance effect = this.getEffect(MobEffects.SLOW_FALLING);
        if (effect == null || effect.getDuration() < 200) {
            this.addEffect(new MobEffectInstance(
                    MobEffects.SLOW_FALLING, 9_999_999, 0, false, false, false
            ));
        }
    }

    private void updateGlideState() {
        boolean gliding = !this.isBaby() && !this.isPassenger()
                && !this.isInWater() && !this.isInLava()
                && !this.onGround() && this.getDeltaMovement().y < -0.01D;
        this.entityData.set(GLIDING, gliding);
        if (!gliding || this.isBusy()) {
            return;
        }
        Vec3 velocity = this.getDeltaMovement();
        double horizontalSpeed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        if (horizontalSpeed < 0.35D) {
            Vec3 look = this.getLookAngle();
            this.setDeltaMovement(velocity.add(look.x * 0.04D, 0.0D, look.z * 0.04D));
            this.hasImpulse = true;
        }
    }

    private void tryFindMount() {
        if (!this.isTame() || this.isBaby() || this.isPassenger()
                || this.isOrderedToSit() || this.isInWater() || this.isBusy()) {
            this.mountDelayTicks = 0;
            return;
        }
        if (this.mountDelayTicks < FIND_MOUNT_DELAY) {
            this.mountDelayTicks++;
            return;
        }
        if (!(this.getOwner() instanceof Player owner) || !owner.isAlive()
                || owner.isInWater() || this.distanceToSqr(owner) > 256.0D
                || !owner.getPassengers().isEmpty()) {
            return;
        }
        this.startRiding(owner, true);
        this.mountDelayTicks = 0;
    }

    private void updateRiderDismount() {
        if (!(this.getVehicle() instanceof Player owner)) {
            return;
        }
        BlockPos head = BlockPos.containing(owner.getX(), owner.getY() + 1.0D, owner.getZ());
        boolean waterAtHead = this.level().getFluidState(head).is(FluidTags.WATER);
        if (!owner.isCrouching() && !waterAtHead) {
            return;
        }
        Vec3 look = owner.getLookAngle();
        this.stopRiding();
        this.teleportTo(owner.getX() - look.x * 1.5D, owner.getY(), owner.getZ() - look.z * 1.5D);
        this.setDeltaMovement(Vec3.ZERO);
    }

    private boolean canNapNow() {
        long time = Math.floorMod(this.level().getDayTime(), 24_000L);
        return time >= 12_000L && !this.level().isThundering()
                && !this.isInWater() && this.onGround()
                && this.getTarget() == null && !this.hasNearbyLivingEntity();
    }

    private boolean tryNap() {
        if (this.tickCount < this.nextNapCheckTick || !this.canNapNow() || this.isBusy()) {
            return false;
        }
        this.nextNapCheckTick = this.tickCount + 100;
        this.beginAction(ACTION_SLEEPING, 0);
        return true;
    }

    private boolean hasNearbyLivingEntity() {
        AABB area = new AABB(this.blockPosition()).inflate(3.0D, 4.0D, 3.0D);
        return !this.level().getEntitiesOfClass(
                LivingEntity.class, area, entity -> entity != this && entity.isAlive()
        ).isEmpty();
    }

    private void tryEatCarriedSeed() {
        if (this.tickCount < this.nextEatTick || this.isBusy()) {
            return;
        }
        ItemStack held = this.getItemBySlot(EquipmentSlot.MAINHAND);
        if (held.isEmpty() || !SEEDS.contains(held.getItem())) {
            return;
        }
        Item food = held.getItem();
        held.shrink(1);
        if (held.isEmpty()) {
            this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        }
        if (this.isTame()) {
            this.heal(this.getHealingAmount(food));
        }
        this.nextEatTick = this.tickCount + 20;
    }

    private float getHealingAmount(Item item) {
        if (item == Items.PITCHER_POD || item == Items.TORCHFLOWER_SEEDS) {
            return 9.0F;
        }
        if (item == Items.BEETROOT_SEEDS || item == Items.WHEAT_SEEDS) {
            return 6.0F;
        }
        return 4.0F;
    }

    private void tryJumpToNearbyTree() {
        if (this.isBaby() || this.isPassenger() || this.isBusy() || !this.onGround()
                || this.treeJumpCooldownTicks > 0) {
            if (this.treeJumpCooldownTicks > 0) {
                this.treeJumpCooldownTicks--;
            }
            return;
        }
        this.treeJumpCooldownTicks = 100 + this.random.nextInt(101);
        if (this.random.nextFloat() > 0.5F) {
            return;
        }
        BlockPos origin = this.blockPosition();
        BlockPos target = null;
        double nearest = Double.MAX_VALUE;
        for (int dx = -8; dx <= 8; dx++) {
            for (int dz = -8; dz <= 8; dz++) {
                for (int dy = 0; dy <= 4; dy++) {
                    BlockPos pos = origin.offset(dx, dy, dz);
                    var state = this.level().getBlockState(pos);
                    if (!state.is(BlockTags.LEAVES) && !state.is(BlockTags.LOGS)) {
                        continue;
                    }
                    double distance = this.distanceToSqr(
                            pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D
                    );
                    if (distance >= 4.0D && distance < nearest) {
                        nearest = distance;
                        target = pos;
                    }
                }
            }
        }
        if (target == null || nearest > 100.0D) {
            return;
        }
        Vec3 direction = Vec3.atCenterOf(target).subtract(this.position()).normalize();
        this.setYRot((float) (Mth.atan2(-direction.x, direction.z) * (180.0D / Math.PI)));
        this.getJumpControl().jump();
        this.setDeltaMovement(direction.x * 0.25D, 0.42D, direction.z * 0.25D);
        this.hasImpulse = true;
    }

    @Override
    public boolean onClimbable() {
        return this.horizontalCollision;
    }

    @Override
    public void travel(Vec3 travelVector) {
        if (this.onClimbable()) {
            Vec3 velocity = this.getDeltaMovement();
            this.setDeltaMovement(velocity.x, Math.min(velocity.y, 0.2D), velocity.z);
        }
        super.travel(travelVector);
    }

    private void beginAction(int action, int duration) {
        if (this.isBusy()) {
            return;
        }
        this.noAiBeforeAction = this.isNoAi();
        this.entityData.set(ACTION, action);
        this.actionTicks = duration;
        this.setNoAi(true);
        this.getNavigation().stop();
        this.setDeltaMovement(Vec3.ZERO);
    }

    private void finishAction() {
        this.entityData.set(ACTION, ACTION_NONE);
        this.actionTicks = 0;
        this.setNoAi(this.noAiBeforeAction);
    }

    @Override
    public void spawnChildFromBreeding(ServerLevel level, Animal partner) {
        if (!(partner instanceof MicroraptorEntity)) {
            return;
        }
        this.setAge(6_000);
        partner.setAge(6_000);
        this.resetLove();
        partner.resetLove();
        level.broadcastEntityEvent(this, (byte) 18);
        var egg = ModItems.CONTENT_ITEMS.get("microraptor_egg");
        if (egg != null) {
            this.spawnAtLocation(egg.get());
        }
    }

    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }

    @Override
    public SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level, DifficultyInstance difficulty,
            MobSpawnType reason, SpawnGroupData spawnData, CompoundTag dataTag
    ) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, spawnData, dataTag);
        if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.SPAWN_EGG) {
            this.setAge(this.random.nextInt(100) < 8 ? -BABY_GROWTH_TICKS : 0);
            this.chirpCooldownTicks = 300 + this.random.nextInt(601);
        }
        this.initializeHatchVariant();
        return result;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.3F, 0.4F)
                : EntityDimensions.scalable(0.5F, 0.6F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 8.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.15D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("MicroraptorVariant", this.getVariant());
        tag.putInt("MicroraptorAction", this.entityData.get(ACTION));
        tag.putInt("MicroraptorActionTicks", this.actionTicks);
        tag.putInt("MicroraptorChirpCooldown", this.chirpCooldownTicks);
        tag.putInt("MicroraptorMountDelay", this.mountDelayTicks);
        tag.putBoolean("MicroraptorNoAiBeforeAction", this.noAiBeforeAction);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("MicroraptorVariant", 3)) {
            this.setVariant(tag.getInt("MicroraptorVariant"));
        }
        this.entityData.set(ACTION,
                Math.max(ACTION_NONE, Math.min(ACTION_CHIRPING, tag.getInt("MicroraptorAction"))));
        this.actionTicks = Math.max(0, tag.getInt("MicroraptorActionTicks"));
        this.chirpCooldownTicks = Math.max(0, tag.getInt("MicroraptorChirpCooldown"));
        this.mountDelayTicks = Math.max(0, tag.getInt("MicroraptorMountDelay"));
        this.noAiBeforeAction = tag.getBoolean("MicroraptorNoAiBeforeAction");
        this.lastBabyState = null;
        this.updateAgeState();
        if (this.isBusy()) {
            this.setNoAi(true);
        }
        this.setCanPickUpLoot(true);
    }
}
