package com.notxine.boh;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = BHMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class BHCaptureEvents {
    private BHCaptureEvents() {
    }

    @SubscribeEvent
    public static void captureAquaticCreature(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide) {
            return;
        }
        Player player = event.getEntity();
        Entity target = event.getTarget();
        ItemStack held = event.getItemStack();
        if (!(target instanceof BHCreatureEntity creature) || !held.is(Items.WATER_BUCKET)) {
            return;
        }

        String bucketId = BHCreatureBucketItem.getBucketItemId(creature.getSpeciesId());
        if (bucketId.isEmpty()) {
            return;
        }
        var item = BHRegistries.REGISTERED_ITEMS.get(bucketId);
        if (item == null) {
            return;
        }
        boolean onlyBaby = "dunkleosteus".equals(creature.getSpeciesId());
        if (onlyBaby && !creature.isBaby()) {
            return;
        }

        ItemStack filled = new ItemStack(item.get());
        filled.getOrCreateTag().put("BHStoredCreature", BHCreatureBucketItem.createData(creature));
        player.setItemInHand(event.getHand(), filled);
        creature.level().playSound(null, creature.blockPosition(), net.minecraft.sounds.SoundEvents.BUCKET_FILL_FISH,
                net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
        creature.discard();
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void captureSlovenicus(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide) {
            return;
        }
        Player player = event.getEntity();
        Entity target = event.getTarget();
        ItemStack held = event.getItemStack();
        if (!(target instanceof BHCreatureEntity creature)
                || !"slovenicus".equals(creature.getSpeciesId())
                || !held.is(Items.POTION)
                || PotionUtils.getPotion(held) != Potions.WATER) {
            return;
        }

        var flaskItem = BHRegistries.REGISTERED_ITEMS.get("slovenicus_frask");
        if (flaskItem == null) {
            return;
        }

        ItemStack flask = new ItemStack(flaskItem.get());
        CompoundTag data = flask.getOrCreateTag();
        data.putInt("BHVariant", creature.getVariant());
        data.putFloat("BHHealth", creature.getHealth());
        data.putBoolean("BHBaby", creature.isBaby());

        if (held.getCount() > 1) {
            held.shrink(1);
            player.getInventory().add(flask);
        } else {
            player.setItemInHand(event.getHand(), flask);
        }

        creature.level().playSound(null, creature.blockPosition(), net.minecraft.sounds.SoundEvents.BOTTLE_FILL,
                net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
        creature.discard();
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }
}
