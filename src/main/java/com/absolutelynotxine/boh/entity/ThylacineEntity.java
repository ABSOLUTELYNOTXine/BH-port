package com.absolutelynotxine.boh.entity;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "boh")
public final class ThylacineEntity extends GroundCreatureEntity {
    private static final EntityDataAccessor<Integer> ACTION_STATE =
            SynchedEntityData.defineId(ThylacineEntity.class, EntityDataSerializers.INT);
    private int actionTicks;
    private int nextShakeTick;
    private boolean noAiBeforeAction;
    private static final String ANGER_TAG = "boh_thylacine_anger";
    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(ACTION_STATE, 0);
    }

    public int getActionState() {
        return this.entityData.get(ACTION_STATE);
    }

    private void setActionState(int state) {
        this.entityData.set(ACTION_STATE, state);
    }

    private void beginAction(int state, int duration) {
        this.noAiBeforeAction = this.isNoAi();
        this.setNoAi(true);
        this.getNavigation().stop();
        this.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        this.setActionState(state);
        this.actionTicks = duration;
    }

    private void finishAction() {
        int state = this.getActionState();
        this.actionTicks = 0;
        if (state == 1) {
            this.setNoAi(this.noAiBeforeAction);
            this.setActionState(2);
            this.actionTicks = 160;
            return;
        }
        this.setNoAi(this.noAiBeforeAction);
        this.setActionState(0);
        if (state == 6) {
            this.nextShakeTick = this.tickCount + 800 + this.random.nextInt(201);
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) {
            return;
        }

        if (this.getActionState() != 0) {
            if (this.actionTicks > 0) {
                this.actionTicks--;
            }
            if (this.actionTicks == 0) {
                this.finishAction();
            }
            return;
        }

        if (this.nextShakeTick == 0) {
            this.nextShakeTick = this.tickCount + 800 + this.random.nextInt(201);
        }
        if (!this.isInWater() && !this.isOrderedToSit()
                && this.tickCount >= this.nextShakeTick) {
            this.beginAction(6, 45);
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack trickTreat = ModItems.CONTENT_ITEMS.get("thyla_treat").get().getDefaultInstance();
        if (this.isTame() && held.is(trickTreat.getItem())) {
            if (!this.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
                int roll = this.random.nextInt(100);
                this.beginAction(roll < 33 ? 3 : roll < 66 ? 4 : 5,
                        roll < 33 ? 50 : roll < 66 ? 45 : 41);
                this.playSound(SoundEvents.GENERIC_EAT, 0.8F, 1.0F);
            }
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
        return super.mobInteract(player, hand);
    }

    public ThylacineEntity(EntityType<? extends ThylacineEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 3.4D, true));
        this.targetSelector.addGoal(0, new NearestAttackableTargetGoal<>(
                this,
                LivingEntity.class,
                10,
                false,
                false,
                this::isAngryTarget
        ));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(
                this,
                LivingEntity.class,
                10,
                true,
                true,
                this::isSmallPrey
        ));
    }

    private boolean isSmallPrey(LivingEntity target) {
        if (!target.isAlive()
                || target == this
                || target.getType() == this.getType()
                || target instanceof Player) {
            return false;
        }

        String id = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).getPath();
        boolean baby = target instanceof AgeableMob ageable && ageable.isBaby();

        return switch (id) {
            case "ara", "dodo", "ichtyornis", "microraptor", "palaeoniscum", "slovenicus", "thylacine",
                    "thoracopterus", "chicken", "rabbit", "cat", "ocelot", "fox", "wolf",
                    "parrot", "bat", "bee", "frog", "tadpole", "cod", "salmon",
                    "tropical_fish", "pufferfish", "silverfish", "endermite", "cave_spider",
                    "axolotl", "allay", "armadillo" -> true;
            case "archelon", "baluar", "crab", "diplocaulus", "gallimimus",
                    "lambeosaurus", "maip", "hutaraptor",
                    "postosuchus", "sabertooth_salmon", "stenonichus",
                    "sheep", "pig", "cow", "mooshroom", "goat", "panda",
                    "llama", "trader_llama", "turtle", "donkey", "mule", "horse" -> baby;
            default -> false;
        };
    }

    private boolean isAngryTarget(LivingEntity target) {
        return !this.isTame()
                && target != this
                && target.isAlive()
                && target.getTags().contains(ANGER_TAG);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean damaged = super.hurt(source, amount);
        if (damaged && !this.level().isClientSide
                && source.getEntity() instanceof LivingEntity attacker
                && attacker != this
                && !(attacker instanceof ThylacineEntity)
                && !(this.isTame() && attacker instanceof Player)) {
            attacker.addTag(ANGER_TAG);
        }
        if (damaged && !this.level().isClientSide && this.isAlive()
                && !this.isTame() && !this.isInWater()
                && this.getActionState() == 0) {
            this.beginAction(1, 45);
            this.playSound(SoundEvents.WOLF_GROWL, 1.3F, 0.9F + this.random.nextFloat() * 0.2F);
        }
        return damaged;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ThylacineActionState", this.getActionState());
        tag.putInt("ThylacineActionTicks", this.actionTicks);
        tag.putInt("ThylacineNextShakeTick", this.nextShakeTick);
        tag.putBoolean("ThylacineNoAiBeforeAction", this.noAiBeforeAction);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.setActionState(tag.getInt("ThylacineActionState"));
        this.actionTicks = tag.getInt("ThylacineActionTicks");
        this.nextShakeTick = tag.getInt("ThylacineNextShakeTick");
        this.noAiBeforeAction = tag.getBoolean("ThylacineNoAiBeforeAction");
        if (this.getActionState() == 1 || this.getActionState() == 3
                || this.getActionState() == 4 || this.getActionState() == 5
                || this.getActionState() == 6) {
            this.setNoAi(true);
        }
    }

    @SubscribeEvent
    public static void clearAngerTagOnDeath(LivingDeathEvent event) {
        event.getEntity().removeTag(ANGER_TAG);
    }

    @Override
    protected Item[] getTamingItems() {
        return new Item[]{
                ModItems.CONTENT_ITEMS.get("raw_big_beast_meat").get(),
                ModItems.CONTENT_ITEMS.get("raw_medium_beast_meat").get(),
                ModItems.CONTENT_ITEMS.get("raw_small_beast_meat").get(),
                Items.BEEF, Items.COOKED_BEEF,
                Items.PORKCHOP, Items.COOKED_PORKCHOP,
                Items.MUTTON, Items.COOKED_MUTTON,
                Items.CHICKEN, Items.COOKED_CHICKEN,
                Items.RABBIT, Items.COOKED_RABBIT
        };
    }

    @Override
    protected Item[] getTemptItems() {
        return new Item[]{
                ModItems.CONTENT_ITEMS.get("raw_big_beast_meat").get(),
                ModItems.CONTENT_ITEMS.get("raw_medium_beast_meat").get(),
                ModItems.CONTENT_ITEMS.get("raw_small_beast_meat").get(),
                Items.BEEF, Items.COOKED_BEEF,
                Items.PORKCHOP, Items.COOKED_PORKCHOP,
                Items.MUTTON, Items.COOKED_MUTTON,
                Items.CHICKEN, Items.COOKED_CHICKEN,
                Items.RABBIT, Items.COOKED_RABBIT,
                Items.ROTTEN_FLESH,
                Items.BONE,
                ModItems.CONTENT_ITEMS.get("thyla_treat").get()
        };
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return this.isBaby()
                ? EntityDimensions.scalable(0.4F, 0.6F)
                : EntityDimensions.scalable(0.7F, 0.9F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 14.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.1D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.FOLLOW_RANGE, 30.0D);
    }
}
