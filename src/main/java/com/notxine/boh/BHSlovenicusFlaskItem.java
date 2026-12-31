package com.notxine.boh;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;

public final class BHSlovenicusFlaskItem extends Item {
    public BHSlovenicusFlaskItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        CompoundTag data = context.getItemInHand().getOrCreateTag();
        int variant = data.getInt("BHVariant");
        float health = data.contains("BHHealth") ? data.getFloat("BHHealth") : 6.0F;
        boolean baby = data.getBoolean("BHBaby");

        BlockPos clicked = context.getClickedPos();
        Direction face = context.getClickedFace();
        Vec3 spawnPos = new Vec3(clicked.getX() + 0.5D,
                face == Direction.DOWN ? clicked.getY() - 0.9D : clicked.getY() + 1.1D,
                clicked.getZ() + 0.5D);

        var type = BHRegistries.ENTITIES.get("slovenicus");
        if (type == null) {
            return InteractionResult.FAIL;
        }
        Entity entity = type.get().create(level);
        if (!(entity instanceof BHCreatureEntity slovenicus)) {
            return InteractionResult.FAIL;
        }

        slovenicus.moveTo(spawnPos.x, spawnPos.y, spawnPos.z, context.getPlayer() == null ? 0.0F : context.getPlayer().getYRot(), 0.0F);
        slovenicus.setVariant(variant);
        slovenicus.setBaby(baby);
        level.addFreshEntity(slovenicus);
        slovenicus.setHealth(Math.max(1.0F, Math.min(slovenicus.getMaxHealth(), health)));

        if (context.getPlayer() != null && !context.getPlayer().getAbilities().instabuild) {
            ItemStack hand = context.getItemInHand();
            hand.shrink(1);
            context.getPlayer().setItemInHand(context.getHand(), PotionUtils.setPotion(new ItemStack(Items.POTION), Potions.WATER));
        }
        level.playSound(null, clicked, SoundEvents.BOTTLE_EMPTY, SoundSource.PLAYERS, 1.0F, 1.0F);
        if (level instanceof net.minecraft.server.level.ServerLevel server) {
            server.sendParticles(ParticleTypes.BUBBLE,
                    slovenicus.getX(), slovenicus.getY() + 0.2D, slovenicus.getZ(),
                    3, 0.1D, 0.1D, 0.1D, 0.01D);
        }
        return InteractionResult.CONSUME;
    }
}
