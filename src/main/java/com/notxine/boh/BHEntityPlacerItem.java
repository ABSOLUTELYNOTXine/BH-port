package com.notxine.boh;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

public final class BHEntityPlacerItem extends Item {
    private final String entityId;

    public BHEntityPlacerItem(Properties properties, String entityId) {
        super(properties);
        this.entityId = entityId;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        BlockPos placePos = context.getClickedPos().relative(context.getClickedFace());
        var eggType = BHRegistries.INCUBATING_EGGS.get(entityId);
        Entity placed = null;
        if (eggType != null) {
            placed = eggType.get().create(level);
        } else {
            var creatureType = BHRegistries.ENTITIES.get(entityId);
            if (creatureType != null) {
                placed = creatureType.get().create(level);
            }
        }

        if (placed == null) {
            return InteractionResult.FAIL;
        }

        placed.moveTo(
                placePos.getX() + 0.5D,
                placePos.getY(),
                placePos.getZ() + 0.5D,
                context.getPlayer() == null ? 0.0F : context.getPlayer().getYRot(),
                0.0F
        );
        if (!level.addFreshEntity(placed)) {
            return InteractionResult.FAIL;
        }

        if (context.getPlayer() == null || !context.getPlayer().getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
        }
        return InteractionResult.CONSUME;
    }
}
