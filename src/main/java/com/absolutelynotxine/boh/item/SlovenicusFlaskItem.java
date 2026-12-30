package com.absolutelynotxine.boh.item;

import com.absolutelynotxine.boh.entity.SlovenicusEntity;
import com.absolutelynotxine.boh.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

public final class SlovenicusFlaskItem extends Item {
    public SlovenicusFlaskItem(Properties properties) {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        BlockPos clicked = context.getClickedPos();
        Direction face = context.getClickedFace();

        double x = clicked.getX() + 0.5D;
        double y = face == Direction.DOWN ? clicked.getY() - 0.9D : clicked.getY() + 1.1D;
        double z = clicked.getZ() + 0.5D;

        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        SlovenicusEntity slovenicus = ModEntityTypes.SLOVENICUS.get().create(level);
        if (slovenicus == null) {
            return InteractionResult.FAIL;
        }

        CompoundTag data = stack.getTag();
        int variant = data == null ? 0 : data.getInt("Variant");
        float health = data == null ? 6.0F : data.getFloat("Health");
        boolean baby = data != null && data.getBoolean("Baby");

        slovenicus.moveTo(x, y, z, player == null ? 0.0F : player.getYRot(), 0.0F);
        slovenicus.setVariant(variant);
        slovenicus.setBabyForm(baby);
        slovenicus.setHealth(Math.max(1.0F, Math.min(health, slovenicus.getMaxHealth())));

        if (!level.addFreshEntity(slovenicus)) {
            return InteractionResult.FAIL;
        }

        level.playSound(
                null,
                BlockPos.containing(x, y, z),
                SoundEvents.BUCKET_EMPTY_FISH,
                SoundSource.PLAYERS,
                0.8F,
                1.0F
        );

        if (player == null || !player.getAbilities().instabuild) {
            stack.shrink(1);
            ItemStack emptyBottle = new ItemStack(Items.GLASS_BOTTLE);
            if (player == null || !player.getInventory().add(emptyBottle)) {
                level.addFreshEntity(new ItemEntity(level, x, y, z, emptyBottle));
            }
        }

        return InteractionResult.sidedSuccess(false);
    }
}
