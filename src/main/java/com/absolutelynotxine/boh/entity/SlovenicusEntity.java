package com.absolutelynotxine.boh.entity;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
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
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;import net.minecraft.world.entity.ai.navigation.PathNavigation;


import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class SlovenicusEntity extends AquaticCreatureEntity {
    private static final int BABY_GROWTH_DURATION_TICKS = 24_000;
    private static final EntityDataAccessor<Integer> COLOR_VARIANT =
            SynchedEntityData.defineId(SlovenicusEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> BABY_FORM =
            SynchedEntityData.defineId(SlovenicusEntity.class, EntityDataSerializers.BOOLEAN);
    private BlockPos diggingTarget;
    private int diggingTicks;
    private int diggingCooldown;
    private int nextSearch;
    private int nextParentSearch;
    private int babyAgeTicks;

    public SlovenicusEntity(EntityType<? extends SlovenicusEntity> type, Level level) {
        super(type, level);
        if (!level.isClientSide) {
            int roll = this.random.nextInt(100);
            this.setVariant(roll < 15 ? 0
                    : roll < 30 ? 1
                    : roll < 45 ? 2
                    : roll < 59 ? 3
                    : roll < 72 ? 4
                    : roll < 86 ? 5 : 6);
            this.setBabyForm(this.random.nextInt(10) == 0);
        }
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(COLOR_VARIANT, 0);
        this.entityData.define(BABY_FORM, false);
    }

    public int getVariant() {
        return this.entityData.get(COLOR_VARIANT);
    }

    public void setVariant(int variant) {
        this.entityData.set(COLOR_VARIANT, Math.max(0, Math.min(6, variant)));
    }

    public boolean isBabyForm() {
        return this.entityData.get(BABY_FORM);
    }

    public void setBabyForm(boolean baby) {
        this.entityData.set(BABY_FORM, baby);
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(Items.POTION) && PotionUtils.getPotion(stack) == Potions.WATER) {
            if (!this.level().isClientSide) {
                ItemStack flask = new ItemStack(ModItems.CONTENT_ITEMS.get("slovenicus_frask").get());
                CompoundTag tag = flask.getOrCreateTag();
                tag.putInt("Variant", this.getVariant());
                tag.putFloat("Health", this.getHealth());
                tag.putBoolean("Baby", this.isBabyForm());

                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }
                if (!player.getInventory().add(flask)) {
                    player.drop(flask, false);
                }

                this.level().playSound(
                        null,
                        this.blockPosition(),
                        SoundEvents.BUCKET_FILL_FISH,
                        SoundSource.PLAYERS,
                        0.8F,
                        1.0F
                );
                this.discard();
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }

        return super.mobInteract(player, hand);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ColorVariant", this.getVariant());
        tag.putBoolean("BabyForm", this.isBabyForm());
        tag.putInt("BabyAgeTicks", this.babyAgeTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setVariant(tag.getInt("ColorVariant"));
        this.setBabyForm(tag.getBoolean("BabyForm"));
        this.babyAgeTicks = this.isBabyForm()
                ? Math.max(0, Math.min(BABY_GROWTH_DURATION_TICKS, tag.getInt("BabyAgeTicks")))
                : 0;
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        AmphibiousPathNavigation navigation = new AmphibiousPathNavigation(this, level);
        navigation.setCanFloat(true);
        return navigation;
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Player.class, 6.0F, 1.5D, 2.0D));
        this.goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Axolotl.class, 6.0F, 1.5D, 2.0D));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.isBabyForm()) {
            this.babyAgeTicks++;
            if (this.babyAgeTicks >= BABY_GROWTH_DURATION_TICKS) {
                this.setBabyForm(false);
                this.babyAgeTicks = 0;
                this.nextParentSearch = 0;
                this.getNavigation().stop();
            } else {
                if (this.tickCount >= this.nextParentSearch) {
                    this.nextParentSearch = this.tickCount + 40;
                    SlovenicusEntity parent = this.level().getEntitiesOfClass(
                            SlovenicusEntity.class,
                            this.getBoundingBox().inflate(16.0D),
                            other -> other != this && other.isAlive() && !other.isBabyForm()
                    ).stream().min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);

                    if (parent != null && this.distanceToSqr(parent) > 4.0D) {
                        this.getNavigation().moveTo(parent, 1.1D);
                    } else {
                        this.getNavigation().stop();
                    }
                }
                return;
            }
        }

        if (this.diggingTarget != null) {
            this.updateDigging();
            return;
        }

        if (this.tickCount < this.nextSearch || this.tickCount < this.diggingCooldown) {
            return;
        }

        this.nextSearch = this.tickCount + 40;
        BlockPos target = this.findDiggingTarget();
        if (target == null) {
            return;
        }

        this.diggingTarget = target;
        this.getNavigation().moveTo(
                target.getX() + 0.5D,
                target.getY() + 1.0D,
                target.getZ() + 0.5D,
                1.0D
        );
    }

    private BlockPos findDiggingTarget() {
        BlockPos origin = this.blockPosition();
        for (int radius = 2; radius <= 10; radius += 2) {
            for (int x = -radius; x <= radius; x += 2) {
                for (int z = -radius; z <= radius; z += 2) {
                    for (int y = -3; y <= 3; y++) {
                        BlockPos pos = origin.offset(x, y, z);
                        if (!this.isDiggable(pos)) {
                            continue;
                        }
                        return pos;
                    }
                }
            }
        }
        return null;
    }

    private boolean isDiggable(BlockPos pos) {
        boolean block = this.level().getBlockState(pos).is(Blocks.SAND)
                || this.level().getBlockState(pos).is(Blocks.GRAVEL)
                || this.level().getBlockState(pos).is(Blocks.CLAY);
        var above = this.level().getBlockState(pos.above());
        return block && (above.isAir() || above.getFluidState().is(net.minecraft.tags.FluidTags.WATER));
    }

    private void updateDigging() {
        BlockPos target = this.diggingTarget;
        if (target == null || !this.isDiggable(target)) {
            this.finishDigging();
            return;
        }

        double distance = this.distanceToSqr(Vec3.atCenterOf(target.above()));
        if (distance > 9.0D) {
            this.getNavigation().moveTo(
                    target.getX() + 0.5D,
                    target.getY() + 1.0D,
                    target.getZ() + 0.5D,
                    1.0D
            );
            return;
        }

        this.getNavigation().stop();
        this.diggingTicks++;
        if (this.diggingTicks == 10) {
            ItemStack loot = new ItemStack(this.random.nextBoolean() ? Items.STICK : Items.GOLD_NUGGET);
            ItemEntity item = new ItemEntity(
                    this.level(),
                    target.getX() + 0.5D,
                    target.getY() + 1.1D,
                    target.getZ() + 0.5D,
                    loot
            );
            this.level().addFreshEntity(item);
        }

        if (this.diggingTicks >= 30) {
            this.finishDigging();
        }
    }

    private void finishDigging() {
        this.diggingTarget = null;
        this.diggingTicks = 0;
        this.diggingCooldown = this.tickCount + 200 + this.random.nextInt(201);
        this.getNavigation().stop();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 6.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.1D)
                .add(Attributes.FOLLOW_RANGE, 16.0D);
    }
}
