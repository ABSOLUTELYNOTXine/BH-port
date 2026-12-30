package com.absolutelynotxine.boh.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class HuehuecanauhtlusEntity extends FlyingCreatureEntity {
    private static final EntityDataAccessor<Integer> MARK_VARIANT =
            SynchedEntityData.defineId(HuehuecanauhtlusEntity.class, EntityDataSerializers.INT);

    private BlockPos cropTarget;
    private int nextCropSearch;
    private int irrigationTicks;
    private int nextCropGrowth;

    public HuehuecanauhtlusEntity(EntityType<? extends HuehuecanauhtlusEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(MARK_VARIANT, 0);
    }

    public int getMarkVariant() {
        return this.entityData.get(MARK_VARIANT);
    }

    private void setMarkVariant(int value) {
        this.entityData.set(MARK_VARIANT, value);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide || this.isBaby() || this.isPassenger()) {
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
            this.irrigationTicks = 58;
            this.nextCropGrowth = 0;
            return;
        }

        this.getNavigation().moveTo(x, y, z, 1.0D);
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

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!this.isBaby() && this.getMarkVariant() == 0 && stack.is(Items.WATER_BUCKET)) {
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

        return super.mobInteract(player, hand);
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("MarkVariant", this.getMarkVariant());
        tag.putInt("IrrigationTicks", this.irrigationTicks);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setMarkVariant(tag.getInt("MarkVariant"));
        this.irrigationTicks = tag.getInt("IrrigationTicks");
    }

    public static AttributeSupplier.Builder createAttributes() {
        return FlyingCreatureEntity.createAttributes(50.0D);
    }
}
