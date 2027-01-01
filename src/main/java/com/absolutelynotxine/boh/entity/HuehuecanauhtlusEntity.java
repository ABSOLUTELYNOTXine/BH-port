package com.absolutelynotxine.boh.entity;

import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Mod.EventBusSubscriber(modid = "boh")
public final class HuehuecanauhtlusEntity extends GroundCreatureEntity {
    private static final EntityDataAccessor<Integer> MARK_VARIANT =
            SynchedEntityData.defineId(HuehuecanauhtlusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COLOR_VARIANT =
            SynchedEntityData.defineId(HuehuecanauhtlusEntity.class, EntityDataSerializers.INT);
    private static final int BABY_GROWTH_TICKS = 24_000;
    private static final int IRRIGATION_DURATION_TICKS = 58;
    private static final int SPIT_DURATION_TICKS = 60;
    private static final int ROAR_DURATION_TICKS = 64;
    private static final int DASH_BOOST_TICKS = 50;
    private static final int DASH_HIT_TICKS = 16;
    private static final int DASH_COOLDOWN_TICKS = 100;
    private static final double NORMAL_SPEED = 0.15D;
    private static final double RIDDEN_SPEED = 0.2D;
    private static final double DASH_SPEED = 0.35D;

    private BlockPos cropTarget;
    private int nextCropSearch;
    private int nextCropGrowth;
    private int irrigationTicks;
    private int spitTicks;
    private int roarTicks;
    private int dashBoostTicks;
    private int dashHitTicks;
    private final Set<UUID> dashHitEntities = new HashSet<>();

    public HuehuecanauhtlusEntity(EntityType<? extends HuehuecanauhtlusEntity> type, Level level) {
        super(type, level);
        if (!level.isClientSide) {
            this.setColorVariant(this.random.nextInt(4));
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(MARK_VARIANT, 0);
        this.entityData.define(COLOR_VARIANT, 0);
    }

    public int getMarkVariant() {
        return this.entityData.get(MARK_VARIANT);
    }

    private void setMarkVariant(int value) {
        this.entityData.set(MARK_VARIANT, value);
    }

    public int getColorVariant() {
        return this.entityData.get(COLOR_VARIANT);
    }

    private void setColorVariant(int value) {
        this.entityData.set(COLOR_VARIANT, Math.floorMod(value, 4));
    }

    public boolean isDashing() {
        return this.dashBoostTicks > 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 50.0D)
                .add(Attributes.MOVEMENT_SPEED, NORMAL_SPEED)
                .add(Attributes.ATTACK_DAMAGE, 20.0D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(
                this,
                Player.class,
                12.0F,
                2.5D,
                2.5D,
                player -> this.isBaby()
                        && !this.isOrderedToSit()
                        && !player.getTags().contains("safe_player")
        ));
        this.goalSelector.addGoal(4, new MeleeAttackGoal(this, 2.5D, true));
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this));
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
        if (reason == MobSpawnType.NATURAL) {
            this.setAge(this.random.nextInt(100) < 8 ? -BABY_GROWTH_TICKS : 0);
        }
        if (reason == MobSpawnType.NATURAL || reason == MobSpawnType.BREEDING) {
            this.setColorVariant(this.random.nextInt(4));
        }
        return result;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.7F, 1.2F)
                : EntityDimensions.scalable(1.5F, 2.2F);
    }

    @Override
    protected Item[] getBreedingItems() {
        return new Item[]{Items.TORCHFLOWER_SEEDS};
    }

    @Override
    protected Item[] getTamingItems() {
        return new Item[]{Items.TORCHFLOWER};
    }

    @Override
    protected Item[] getTemptItems() {
        return new Item[]{
                Items.TORCHFLOWER,
                Items.TORCHFLOWER_SEEDS,
                Items.WHEAT,
                Items.POTATO,
                Items.BEETROOT,
                Items.MELON_SLICE,
                Items.APPLE,
                Items.CARROT
        };
    }

    @Override
    protected boolean canBeTamedAtCurrentAge() {
        return this.isBaby();
    }

    @Override
    protected float getTameChance() {
        return 0.7F;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        this.tickDash();
        this.updateMovementSpeed();

        if (!this.isVehicle()) {
            this.removeTag("boh_rider_hit");
            this.removeTag("boh_rider_roar");
        } else if (this.getMarkVariant() == 2 || this.getMarkVariant() == 3) {
            this.setMarkVariant(0);
            this.irrigationTicks = 0;
            this.cropTarget = null;
        }

        if (this.roarTicks > 0) {
            this.roarTicks--;
            if (this.roarTicks == 0) {
                this.setMarkVariant(0);
            }
            this.updateMovementSpeed();
            return;
        }

        if (this.spitTicks > 0) {
            this.spitTicks--;
            this.updateMovementSpeed();
            return;
        }

        if (!this.isBaby() && !this.isPassenger()
                && this.getMarkVariant() == 3
                && this.getTarget() != null
                && this.getTarget().isAlive()) {
            this.spitAtTarget(this.getTarget());
            return;
        }

        if (this.isBaby() || this.isPassenger()) {
            return;
        }

        if (this.getMarkVariant() == 2) {
            this.tickIrrigation();
            return;
        }

        if (this.getMarkVariant() != 3 || this.isOrderedToSit()) {
            this.cropTarget = null;
            return;
        }

        if (this.cropTarget != null && !this.isCrop(this.cropTarget)) {
            this.cropTarget = null;
        }

        if (this.cropTarget == null && this.tickCount >= this.nextCropSearch) {
            this.nextCropSearch = this.tickCount + 40;
            this.cropTarget = this.findCrop();
        }

        if (this.cropTarget == null) {
            return;
        }

        double x = this.cropTarget.getX() + 0.5D;
        double y = this.cropTarget.getY();
        double z = this.cropTarget.getZ() + 0.5D;
        if (this.distanceToSqr(x, this.getY(), z) <= 2.25D) {
            this.getNavigation().stop();
            this.setMarkVariant(2);
            this.irrigationTicks = IRRIGATION_DURATION_TICKS;
            this.nextCropGrowth = this.tickCount;
            this.updateMovementSpeed();
            return;
        }

        this.getNavigation().moveTo(x, y, z, 1.0D);
    }

    private void updateMovementSpeed() {
        var movement = this.getAttribute(Attributes.MOVEMENT_SPEED);
        if (movement == null) {
            return;
        }
        double speed;
        if (this.getMarkVariant() == 2 || this.spitTicks > 0 || this.roarTicks > 0) {
            speed = 0.0D;
        } else if (this.dashBoostTicks > 0) {
            speed = DASH_SPEED;
        } else if (this.getControllingPassenger() != null) {
            speed = RIDDEN_SPEED;
        } else {
            speed = NORMAL_SPEED;
        }
        movement.setBaseValue(speed);
    }

    private void tickIrrigation() {
        this.getNavigation().stop();
        this.setDeltaMovement(this.getDeltaMovement().multiply(0.0D, 1.0D, 0.0D));
        if (this.tickCount >= this.nextCropGrowth) {
            this.nextCropGrowth = this.tickCount + 20;
            this.growNearbyCrops();
        }

        this.irrigationTicks--;
        if (this.irrigationTicks <= 0) {
            this.setMarkVariant(0);
            this.cropTarget = null;
            this.nextCropSearch = this.tickCount + 200;
            this.updateMovementSpeed();
            this.playSound(SoundEvents.BUBBLE_COLUMN_BUBBLE_POP, 0.4F, 1.0F);
        }
    }

    private void growNearbyCrops() {
        BlockPos origin = this.blockPosition();
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                BlockPos pos = origin.offset(x, 0, z);
                BlockState state = this.level().getBlockState(pos);
                if (!this.isCrop(state)) {
                    continue;
                }

                if (state.hasProperty(BlockStateProperties.AGE_7)) {
                    int age = state.getValue(BlockStateProperties.AGE_7);
                    if (age < 7) {
                        this.level().setBlock(pos, state.setValue(BlockStateProperties.AGE_7, age + 1), 3);
                        this.level().addParticle(
                                net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                                pos.getX() + 0.5D,
                                pos.getY() + 0.5D,
                                pos.getZ() + 0.5D,
                                0.0D,
                                0.02D,
                                0.0D
                        );
                    }
                } else if (state.hasProperty(BlockStateProperties.AGE_3)) {
                    int age = state.getValue(BlockStateProperties.AGE_3);
                    if (age < 3) {
                        this.level().setBlock(pos, state.setValue(BlockStateProperties.AGE_3, age + 1), 3);
                        this.level().addParticle(
                                net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER,
                                pos.getX() + 0.5D,
                                pos.getY() + 0.5D,
                                pos.getZ() + 0.5D,
                                0.0D,
                                0.02D,
                                0.0D
                        );
                    }
                }
            }
        }
    }

    private BlockPos findCrop() {
        BlockPos origin = this.blockPosition();
        BlockPos nearest = null;
        double nearestDistance = Double.MAX_VALUE;

        for (int x = -25; x <= 25; x++) {
            for (int z = -25; z <= 25; z++) {
                for (int y = -4; y <= 4; y++) {
                    BlockPos pos = origin.offset(x, y, z);
                    if (!this.isCrop(pos)) {
                        continue;
                    }

                    double distance = this.distanceToSqr(
                            pos.getX() + 0.5D,
                            pos.getY(),
                            pos.getZ() + 0.5D
                    );
                    if (distance < nearestDistance) {
                        nearestDistance = distance;
                        nearest = pos.immutable();
                    }
                }
            }
        }
        return nearest;
    }

    private boolean isCrop(BlockPos pos) {
        return this.isCrop(this.level().getBlockState(pos));
    }

    private boolean isCrop(BlockState state) {
        return state.is(Blocks.WHEAT)
                || state.is(Blocks.CARROTS)
                || state.is(Blocks.POTATOES)
                || state.is(Blocks.BEETROOTS);
    }

    private void spitAtTarget(LivingEntity target) {
        if (target.isAlive() && target.level() == this.level()) {
            target.hurt(this.damageSources().magic(), 8.0F);
            this.level().addParticle(
                    net.minecraft.core.particles.ParticleTypes.SPLASH,
                    target.getX(),
                    target.getY() + target.getBbHeight() * 0.5D,
                    target.getZ(),
                    0.0D,
                    0.04D,
                    0.0D
            );
        }
        this.setMarkVariant(0);
        this.cropTarget = null;
        this.spitTicks = SPIT_DURATION_TICKS;
        this.updateMovementSpeed();
    }

    private void startRoar() {
        if (this.roarTicks > 0) {
            return;
        }
        this.setMarkVariant(1);
        this.roarTicks = ROAR_DURATION_TICKS;
        this.cropTarget = null;
        this.playSound(SoundEvents.RAVAGER_ROAR, 1.0F, 0.9F);
        this.updateMovementSpeed();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean damaged = super.doHurtTarget(target);
        if (damaged && !target.isAlive()) {
            this.startRoar();
        }
        return damaged;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.getEntity() instanceof Player attacker
                && attacker.getTags().contains("boh_riding_dino")) {
            this.addTag("boh_rider_hit");
            return false;
        }
        return super.hurt(source, amount);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);

        if (player.getTags().contains("boh_riding_dino")) {
            if (!this.level().isClientSide) {
                this.addTag("boh_rider_roar");
                this.startRoar();
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (!this.isBaby() && this.isTame()
                && this.getMarkVariant() == 0
                && stack.is(Items.WATER_BUCKET)) {
            if (!this.level().isClientSide) {
                this.setMarkVariant(3);
                this.cropTarget = null;
                this.nextCropSearch = this.tickCount;
                this.getNavigation().stop();

                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                    ItemStack emptyBucket = new ItemStack(Items.BUCKET);
                    if (!player.getInventory().add(emptyBucket)) {
                        this.level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(
                                this.level(),
                                player.getX(),
                                player.getY() + 0.5D,
                                player.getZ(),
                                emptyBucket
                        ));
                    }
                }

                this.level().playSound(
                        null,
                        this.blockPosition(),
                        SoundEvents.BUCKET_FILL,
                        SoundSource.PLAYERS,
                        0.8F,
                        1.0F
                );
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (this.isTame() && this.feedFromHand(player, hand)) {
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        if (this.isTame() && !this.isBaby() && stack.isEmpty()) {
            if (!this.level().isClientSide) {
                if (player.isCrouching()) {
                    if (this.isVehicle()) {
                        player.stopRiding();
                    }
                    this.setOrderedToSit(!this.isOrderedToSit());
                    this.getNavigation().stop();
                } else if (!this.isVehicle()) {
                    this.setOrderedToSit(false);
                    this.setMarkVariant(0);
                    this.irrigationTicks = 0;
                    this.cropTarget = null;
                    this.getNavigation().stop();
                    player.startRiding(this);
                }
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    private boolean feedFromHand(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int heal = this.getHealAmount(stack);
        if (heal <= 0 || this.getHealth() >= this.getMaxHealth()) {
            return false;
        }

        if (!this.level().isClientSide) {
            this.heal(heal);
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            this.playSound(SoundEvents.GENERIC_EAT, 0.8F, 1.0F);
        }
        return true;
    }

    private int getHealAmount(ItemStack stack) {
        if (stack.is(Items.TORCHFLOWER)) {
            return 8;
        }
        if (stack.is(Items.TORCHFLOWER_SEEDS)) {
            return 4;
        }
        if (stack.is(Items.WHEAT)
                || stack.is(Items.POTATO)
                || stack.is(Items.BEETROOT)
                || stack.is(Items.MELON_SLICE)
                || stack.is(Items.APPLE)
                || stack.is(Items.CARROT)) {
            return 6;
        }
        return 0;
    }

    @SubscribeEvent
    public static void updateSafePlayerTag(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.level().isClientSide) {
            return;
        }
        var helmet = ModItems.CONTENT_ITEMS.get("huehue_helmet");
        if (helmet != null && event.player.getItemBySlot(EquipmentSlot.HEAD).is(helmet.get())) {
            event.player.addTag("has_huehue_helmet");
            event.player.addTag("safe_player");
        } else {
            event.player.removeTag("has_huehue_helmet");
            event.player.removeTag("safe_player");
        }
    }

    @Override
    public boolean isSaddleable() {
        return false;
    }

    @Override
    public LivingEntity getControllingPassenger() {
        return this.isTame() && !this.isBaby() && this.getFirstPassenger() instanceof Player player
                ? player
                : null;
    }

    @Override
    protected void tickRidden(Player player, Vec3 travelVector) {
        super.tickRidden(player, travelVector);
        this.setRot(player.getYRot(), player.getXRot() * 0.5F);
        this.yRotO = this.yBodyRot = this.yHeadRot = this.getYRot();
    }

    @Override
    protected Vec3 getRiddenInput(Player player, Vec3 travelVector) {
        float strafe = player.xxa * 0.5F;
        float forward = player.zza;
        if (forward <= 0.0F) {
            forward *= 0.25F;
        }
        return new Vec3(strafe, travelVector.y, forward);
    }

    @Override
    protected float getRiddenSpeed(Player player) {
        return this.dashBoostTicks > 0 ? (float) DASH_SPEED : (float) RIDDEN_SPEED;
    }

    public void startDash(Player rider) {
        if (this.level().isClientSide || this.getControllingPassenger() != rider || this.dashBoostTicks > 0) {
            return;
        }
        this.dashBoostTicks = DASH_BOOST_TICKS;
        this.dashHitTicks = DASH_HIT_TICKS;
        this.dashHitEntities.clear();
        this.updateMovementSpeed();
    }

    private void tickDash() {
        if (this.dashBoostTicks > 0) {
            this.dashBoostTicks--;
        }
        if (this.dashHitTicks > 0) {
            Player rider = this.getControllingPassenger() instanceof Player player ? player : null;
            if (rider == null) {
                this.dashHitTicks = 0;
            } else {
                Vec3 view = this.getLookAngle();
                AABB search = this.getBoundingBox().inflate(4.5D);
                for (LivingEntity target : this.level().getEntitiesOfClass(
                        LivingEntity.class,
                        search,
                        entity -> this.isDashTarget(entity, rider)
                )) {
                    if (this.dashHitEntities.contains(target.getUUID())
                            || this.distanceToSqr(target) > 20.25D) {
                        continue;
                    }
                    this.dashHitEntities.add(target.getUUID());
                    if (target.hurt(this.damageSources().mobAttack(this), 18.0F)) {
                        target.push(view.x * 2.5D, 0.4D, view.z * 2.5D);
                    }
                }
                this.dashHitTicks--;
            }
        }
        if (this.dashBoostTicks == 0 && this.dashHitTicks == 0) {
            this.dashHitEntities.clear();
        }
    }

    private boolean isDashTarget(LivingEntity target, Player rider) {
        if (!target.isAlive() || target == this || target == rider || target.getType() == this.getType()
                || target.getTags().contains("tamed")) {
            return false;
        }
        return !(target instanceof TamableAnimal tameable && tameable.isTame());
    }

    @Override
    public void spawnChildFromBreeding(ServerLevel level, Animal partner) {
        if (!(partner instanceof HuehuecanauhtlusEntity)) {
            return;
        }
        this.setAge(6000);
        partner.setAge(6000);
        this.resetLove();
        partner.resetLove();
        level.broadcastEntityEvent(this, (byte) 18);
        var egg = ModItems.CONTENT_ITEMS.get("huehuecanauhtlus_egg");
        if (egg != null) {
            this.spawnAtLocation(egg.get());
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("MarkVariant", this.getMarkVariant());
        tag.putInt("ColorVariant", this.getColorVariant());
        tag.putInt("IrrigationTicks", this.irrigationTicks);
        tag.putInt("NextCropSearchDelay", Math.max(0, this.nextCropSearch - this.tickCount));
        tag.putInt("NextCropGrowthDelay", Math.max(0, this.nextCropGrowth - this.tickCount));
        tag.putInt("SpitTicks", this.spitTicks);
        tag.putInt("RoarTicks", this.roarTicks);
        if (this.cropTarget != null) {
            tag.putLong("CropTarget", this.cropTarget.asLong());
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setMarkVariant(Math.max(0, Math.min(3, tag.getInt("MarkVariant"))));
        this.setColorVariant(tag.getInt("ColorVariant"));
        this.irrigationTicks = Math.max(0, tag.getInt("IrrigationTicks"));
        this.nextCropSearch = this.tickCount + Math.max(0, tag.getInt("NextCropSearchDelay"));
        this.nextCropGrowth = this.tickCount + Math.max(0, tag.getInt("NextCropGrowthDelay"));
        this.spitTicks = Math.max(0, tag.getInt("SpitTicks"));
        this.roarTicks = Math.max(0, tag.getInt("RoarTicks"));
        this.cropTarget = tag.contains("CropTarget")
                ? BlockPos.of(tag.getLong("CropTarget"))
                : null;
        this.updateMovementSpeed();
    }
}
