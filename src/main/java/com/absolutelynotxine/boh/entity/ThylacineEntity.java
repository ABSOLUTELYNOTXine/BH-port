package com.absolutelynotxine.boh.entity;

import net.minecraft.core.registries.BuiltInRegistries;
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
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "boh")
public final class ThylacineEntity extends GroundCreatureEntity {
    private static final String ANGER_TAG = "boh_thylacine_anger";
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
        return damaged;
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
