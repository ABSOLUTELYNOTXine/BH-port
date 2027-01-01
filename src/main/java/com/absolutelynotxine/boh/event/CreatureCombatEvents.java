package com.absolutelynotxine.boh.event;

import com.absolutelynotxine.boh.entity.HutaraptorEntity;
import com.absolutelynotxine.boh.entity.MaipEntity;
import com.absolutelynotxine.boh.entity.PostosuchusEntity;
import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.core.registries.BuiltInRegistries;

import java.util.Set;

@Mod.EventBusSubscriber(modid = "boh", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class CreatureCombatEvents {
    private static final String BLEED_REMAINING = "boh_bleed_remaining";
    private static final String BLEED_DELAY = "boh_bleed_delay";
    private static final String AXE_COMBO = "boh_lambeo_axe_combo";
    private static final Set<String> BLOODLESS_TARGETS = Set.of(
            "minecraft:skeleton", "minecraft:wither_skeleton", "minecraft:stray",
            "minecraft:bogged", "minecraft:skeleton_horse", "minecraft:iron_golem",
            "minecraft:snow_golem", "minecraft:vex", "minecraft:allay", "minecraft:breeze",
            "minecraft:guardian", "minecraft:elder_guardian", "minecraft:copper_golem",
            "minecraft:creaking"
    );

    private CreatureCombatEvents() {
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        if (attacker == null || target == attacker) {
            return;
        }

        if (attacker instanceof MaipEntity || attacker instanceof HutaraptorEntity) {
            startBleeding(target);
        } else if (attacker instanceof PostosuchusEntity && !isBloodlessTarget(target)) {
            startBleeding(target);
        }

        if (!(attacker instanceof Player player)) {
            return;
        }

        if (player.getMainHandItem().is(ModItems.CONTENT_ITEMS.get("clawed_glove").get())) {
            startBleeding(target);
        }

        if (player.getMainHandItem().is(ModItems.CONTENT_ITEMS.get("sabertooth_harpoon").get())
                && (player.isInWater() || player.level().isRainingAt(player.blockPosition()))) {
            event.setAmount(event.getAmount() + 4.0F);
        }

        if (player.getMainHandItem().is(ModItems.CONTENT_ITEMS.get("lambeosaurus_axe").get())) {
            CompoundTag data = target.getPersistentData();
            if (data.getBoolean(AXE_COMBO)) {
                data.putBoolean(AXE_COMBO, false);
                target.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0));
                target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 0));
            } else {
                data.putBoolean(AXE_COMBO, true);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingTick(LivingEvent.LivingTickEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide || !entity.isAlive()) {
            return;
        }

        CompoundTag data = entity.getPersistentData();
        int remaining = data.getInt(BLEED_REMAINING);
        if (remaining <= 0) {
            data.remove(BLEED_REMAINING);
            data.remove(BLEED_DELAY);
            return;
        }

        int delay = data.getInt(BLEED_DELAY) - 1;
        if (delay <= 0) {
            entity.hurt(entity.damageSources().magic(), 1.0F);
            delay = 20;
        }
        data.putInt(BLEED_REMAINING, remaining - 1);
        data.putInt(BLEED_DELAY, delay);
    }

    private static boolean isBloodlessTarget(LivingEntity target) {
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(target.getType()).toString();
        return BLOODLESS_TARGETS.contains(id);
    }

    private static void startBleeding(LivingEntity target) {
        CompoundTag data = target.getPersistentData();
        data.putInt(BLEED_REMAINING, 100);
        data.putInt(BLEED_DELAY, 20);
    }
}
