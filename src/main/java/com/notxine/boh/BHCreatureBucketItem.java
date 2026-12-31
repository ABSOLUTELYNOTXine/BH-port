package com.notxine.boh;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.tags.FluidTags;

import java.util.UUID;

public final class BHCreatureBucketItem extends Item {
    private static final String DATA_TAG = "BHStoredCreature";
    private final String defaultEntityId;
    private final boolean onlyBaby;
    private final boolean placesWater;

    public BHCreatureBucketItem(Properties properties, String entityId, boolean onlyBaby, boolean placesWater) {
        super(properties.stacksTo(1));
        this.defaultEntityId = entityId;
        this.onlyBaby = onlyBaby;
        this.placesWater = placesWater;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        Player player = context.getPlayer();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }

        BlockPos clicked = context.getClickedPos();
        boolean clickedWater = level.getFluidState(clicked).is(FluidTags.WATER);
        BlockPos placePos = clickedWater ? clicked : clicked.relative(context.getClickedFace());
        BlockState destination = level.getBlockState(placePos);

        if (placesWater && !clickedWater && !canPlaceWater(destination)) {
            return InteractionResult.FAIL;
        }

        String entityId = defaultEntityId;
        int variant = 0;
        float health = 30.0F;
        boolean baby = onlyBaby;
        int thoraBase = 0;
        int thoraEyes = 0;
        int thoraFins = 0;
        int thoraTail = 0;
        int thoraSize = 1;
        boolean tamed = false;
        UUID ownerId = null;
        String customName = "";

        CompoundTag root = context.getItemInHand().getTag();
        if (root != null && root.contains(DATA_TAG)) {
            CompoundTag stored = root.getCompound(DATA_TAG);
            entityId = stored.getString("EntityId");
            variant = stored.getInt("Variant");
            health = stored.getFloat("Health");
            baby = stored.getBoolean("Baby");
            thoraBase = stored.getInt("ThoraBase");
            thoraEyes = stored.getInt("ThoraEyes");
            thoraFins = stored.getInt("ThoraFins");
            thoraTail = stored.getInt("ThoraTail");
            thoraSize = stored.contains("ThoraSize") ? stored.getInt("ThoraSize") : 1;
            tamed = stored.getBoolean("Tamed");
            if (stored.hasUUID("Owner")) {
                ownerId = stored.getUUID("Owner");
            }
            customName = stored.getString("Name");
        }

        var entityType = BHRegistries.ENTITIES.get(entityId);
        if (entityType == null || !entityId.equals(defaultEntityId)) {
            return InteractionResult.FAIL;
        }

        if (placesWater && !clickedWater) {
            if (destination.hasProperty(BlockStateProperties.WATERLOGGED)) {
                level.setBlock(placePos,
                        destination.setValue(BlockStateProperties.WATERLOGGED, true), 3);
            } else {
                level.setBlock(placePos, Blocks.WATER.defaultBlockState(), 3);
            }
        }

        Entity created = entityType.get().create(level);
        if (!(created instanceof BHCreatureEntity creature)) {
            return InteractionResult.FAIL;
        }

        creature.moveTo(placePos.getX() + 0.5D, placePos.getY() + 0.1D,
                placePos.getZ() + 0.5D, player == null ? 0.0F : player.getYRot(), 0.0F);
        creature.setVariant(variant);
        creature.setThoracopterusBase(thoraBase);
        creature.setThoracopterusEyes(thoraEyes);
        creature.setThoracopterusFins(thoraFins);
        creature.setThoracopterusTail(thoraTail);
        creature.setThoracopterusSize(thoraSize);
        creature.setBaby(baby);
        if (!customName.isEmpty()) {
            creature.setCustomName(net.minecraft.network.chat.Component.literal(customName));
        }
        level.addFreshEntity(creature);
        creature.setHealth(Math.max(1.0F, Math.min(creature.getMaxHealth(), health)));

        if (tamed && player != null) {
            Player owner = player;
            if (ownerId != null && level instanceof ServerLevel server) {
                Player storedOwner = server.getServer().getPlayerList().getPlayer(ownerId);
                if (storedOwner != null) {
                    owner = storedOwner;
                }
            }
            creature.tame(owner);
        }

        if (player != null && !player.getAbilities().instabuild) {
            context.getItemInHand().shrink(1);
            player.setItemInHand(context.getHand(), Items.BUCKET.getDefaultInstance());
        }

        if (placesWater) {
            level.playSound(null, placePos, SoundEvents.BUCKET_EMPTY_FISH, SoundSource.BLOCKS,
                    1.0F, 1.0F);
        }
        if (level instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.BUBBLE,
                    creature.getX(), creature.getY() + 0.25D, creature.getZ(),
                    4, 0.2D, 0.2D, 0.2D, 0.01D);
        }
        return InteractionResult.CONSUME;
    }

    private static boolean canPlaceWater(BlockState state) {
        return state.isAir()
                || state.canBeReplaced(Fluids.WATER)
                || state.hasProperty(BlockStateProperties.WATERLOGGED)
                && !state.getValue(BlockStateProperties.WATERLOGGED);
    }

    static CompoundTag createData(BHCreatureEntity creature) {
        CompoundTag data = new CompoundTag();
        data.putString("EntityId", creature.getSpeciesId());
        data.putInt("Variant", creature.getVariant());
        data.putInt("ThoraBase", creature.getThoracopterusBase());
        data.putInt("ThoraEyes", creature.getThoracopterusEyes());
        data.putInt("ThoraFins", creature.getThoracopterusFins());
        data.putInt("ThoraTail", creature.getThoracopterusTail());
        data.putInt("ThoraSize", creature.getThoracopterusSize());
        data.putFloat("Health", creature.getHealth());
        data.putBoolean("Baby", creature.isBaby());
        data.putBoolean("Tamed", creature.isTame());
        if (creature.getOwnerUUID() != null) {
            data.putUUID("Owner", creature.getOwnerUUID());
        }
        data.putString("Name", creature.hasCustomName() ? creature.getCustomName().getString() : "");
        return data;
    }

    static String getBucketItemId(String entityId) {
        return switch (entityId) {
            case "dunkleosteus" -> "dunkleosteus_bucket";
            case "diplocaulus" -> "diplocaulus_bucket";
            case "sacabambaspis" -> "sacabambaspis_bucket";
            case "palaeoniscum" -> "palaeoniscum_bucket";
            case "sabertooth_salmon" -> "sabertooth_salmon_bucket";
            case "thoracopterus" -> "thoracopterus_bucket";
            default -> "";
        };
    }
}
