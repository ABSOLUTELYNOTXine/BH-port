package com.absolutelynotxine.boh.client.bedrock;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.molang.MolangParser;
import software.bernie.geckolib.model.GeoModel;

import java.lang.reflect.Method;
import java.util.UUID;

public final class SourceBedrockGeoModel extends GeoModel<SourceBedrockAnimatable> {
    private final String species;

    public SourceBedrockGeoModel(String species) {
        this.species = species;
    }

    @Override
    public ResourceLocation getModelResource(SourceBedrockAnimatable animatable) {
        Entity entity = animatable.getCurrentEntity();
        if (entity == null) {
            throw new IllegalStateException("A source Bedrock model was requested before its entity was assigned: " + this.species);
        }
        return BedrockAssetCatalog.model(this.species, entity);
    }

    @Override
    public ResourceLocation getTextureResource(SourceBedrockAnimatable animatable) {
        Entity entity = animatable.getCurrentEntity();
        if (entity == null) {
            throw new IllegalStateException("A source Bedrock texture was requested before its entity was assigned: " + this.species);
        }
        return BedrockAssetCatalog.texture(this.species, entity);
    }

    @Override
    public RenderType getRenderType(SourceBedrockAnimatable animatable, ResourceLocation texture) {
        Entity entity = animatable.getCurrentEntity();
        if (entity != null && BedrockAssetCatalog.primaryTextureIsEmissive(this.species, entity)) {
            return RenderType.eyes(texture);
        }
        return RenderType.entityCutoutNoCull(texture);
    }

    @Override
    public void applyMolangQueries(SourceBedrockAnimatable animatable, double animTime) {
        super.applyMolangQueries(animatable, animTime);
        Entity entity = animatable.getCurrentEntity();
        if (entity == null) {
            return;
        }

        MolangParser parser = MolangParser.INSTANCE;
        parser.setValue("query.life_time", () -> entity.tickCount / 20.0D);
        parser.setValue("query.delta_time", () -> animatable.frameDeltaSeconds(entity));
        parser.setValue("query.distance_from_camera", () ->
                Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(entity.position()));
        parser.setValue("query.modified_distance_moved", () -> readFieldNumber(entity, "walkDist"));
        parser.setValue("query.body_y_rotation", () -> bodyYaw(entity));
        parser.setValue("query.target_x_rotation", () -> lookRotation(entity).x);
        parser.setValue("query.target_y_rotation", () -> lookRotation(entity).y);
        parser.setValue("query.rotation_to_camera", () ->
                rotationTo(entity, Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()).y);
        parser.setValue("query.health", () -> entity instanceof LivingEntity living ? living.getHealth() : 0.0D);
        parser.setValue("query.max_health", () -> entity instanceof LivingEntity living ? living.getMaxHealth() : 0.0D);
        parser.setValue("query.is_on_fire", () -> bool(entity.isOnFire()));
        parser.setValue("query.yaw_speed", () -> turnDelta(entity));
        parser.setValue("query.ground_speed", () -> entity.getDeltaMovement().horizontalDistance() * 20.0D);
        parser.setValue("query.modified_move_speed", () -> entity.getDeltaMovement().horizontalDistance());
        parser.setValue("query.vertical_speed", () -> entity.getDeltaMovement().y * 20.0D);
        parser.setValue("query.is_baby", () -> bool(entity instanceof LivingEntity living && living.isBaby()));
        parser.setValue("query.is_on_ground", () -> bool(entity.onGround()));
        parser.setValue("query.is_in_water", () -> bool(entity.isInWater()));
        parser.setValue("query.is_in_water_or_rain", () -> bool(entity.isInWaterOrRain()));
        parser.setValue("query.is_moving", () -> bool(entity.getDeltaMovement().horizontalDistanceSqr() > 0.0001D));
        parser.setValue("query.is_riding", () -> bool(entity.isPassenger()));
        parser.setValue("query.has_rider", () -> bool(!entity.getPassengers().isEmpty()));
        parser.setValue("query.has_target", () -> bool(entity instanceof Mob mob && mob.getTarget() != null));
        parser.setValue("query.is_sitting", () -> bool(
                entity.isPassenger()
                        || entity instanceof TamableAnimal tamable && tamable.isOrderedToSit()
                        || flag(entity, "isSitting")
        ));
        parser.setValue("query.is_sleeping", () -> bool(
                entity instanceof LivingEntity living && living.isSleeping() || flag(entity, "isSleeping")
        ));
        parser.setValue("query.is_resting", () -> bool(flag(entity, "isResting", "isSleeping", "isHanging")));
        parser.setValue("query.is_eating", () -> bool(flag(entity, "isEating", "isEatingFish")));
        parser.setValue("query.is_charged", () -> bool(flag(entity, "isCharged")));
        parser.setValue("query.is_stunned", () -> bool(flag(entity, "isStunned")));
        parser.setValue("query.is_sheared", () -> bool(flag(entity, "isSheared")));
        parser.setValue("query.is_digging", () -> bool(flag(entity, "isDigging", "isBuried", "isBurrowed")));
        parser.setValue("query.is_avoiding_mobs", () -> bool(flag(entity, "isAvoidingMobs", "isFleeing")));
        parser.setValue("query.is_delayed_attacking", () -> bool(flag(entity, "isDelayedAttacking")));
        parser.setValue("query.is_wall_climbing", () -> bool(flag(entity, "isWallClimbing", "isClimbing", "isAttached")));
        parser.setValue("query.is_grazing", () -> bool(flag(entity, "isGrazing")));
        parser.setValue("query.is_stalking", () -> bool(flag(entity, "isStalking")));
        parser.setValue("query.is_interested", () -> bool(flag(entity, "isInterested")));
        parser.setValue("query.is_using_item", () -> bool(entity instanceof LivingEntity living && living.isUsingItem()));
        parser.setValue("query.item_remaining_use_duration", () -> entity instanceof LivingEntity living
                ? readNumber(living, "getUseItemRemainingTicks", "getTicksUsingItem") : 0.0D);
        parser.setValue("query.variant", () -> readNumber(entity, "getVariant", "getColorVariant", "getBedrockSkinVariant"));
        parser.setValue("query.mark_variant", () -> readNumber(entity, "getMarkVariant", "getBedrockSkinVariant"));
        parser.setValue("query.skin_id", () -> readNumber(entity, "getSkinId", "getSkinID", "getVariant", "getBedrockSkinVariant"));
        parser.setValue("query.ticks_since_last_kinetic_weapon_hit", () ->
                readNumber(entity, "getTicksSinceLastKineticWeaponHit", "getTicksSinceLastHit"));

        setFallbackMolangVariable(animatable, entity, parser, "rot_v", () -> animatable.molangVariable(entity.getUUID(), "rot_v", 0.0D));
        setFallbackMolangVariable(animatable, entity, parser, "attack_time", () -> readNumber(entity, "getBedrockAttackTime", "getAttackTime", "getAttackTicks", "getAttackTimer"));
        setFallbackMolangVariable(animatable, entity, parser, "special_idle_cooldown", () -> readNumber(entity, "getSpecialIdleCooldown", "getBedrockSpecialIdleCooldown"));
        setFallbackMolangVariable(animatable, entity, parser, "mj_e1", () -> BedrockMolangEvaluator.majungasaurusHeadOffset(entity));
        setFallbackMolangVariable(animatable, entity, parser, "mj_move", () -> majungasaurusMovement(entity));
        setFallbackMolangVariable(animatable, entity, parser, "mj_spd", () -> entity.getDeltaMovement().horizontalDistance() * 20.0D);
        setFallbackMolangVariable(animatable, entity, parser, "gp_root", () -> turnDelta(entity));
        setFallbackMolangVariable(animatable, entity, parser, "gp_t1", () -> turnDelta(entity) * 0.72D);
        setFallbackMolangVariable(animatable, entity, parser, "gp_t2", () -> turnDelta(entity) * 0.52D);
        setFallbackMolangVariable(animatable, entity, parser, "gp_t3", () -> turnDelta(entity) * 0.36D);
        setFallbackMolangVariable(animatable, entity, parser, "anuro_pitch", () -> flightPitch(entity));
        setFallbackMolangVariable(animatable, entity, parser, "anuro_roll", () -> -turnDelta(entity) * 0.5D);
        setFallbackMolangVariable(animatable, entity, parser, "alca_pitch", () -> flightPitch(entity));
        setFallbackMolangVariable(animatable, entity, parser, "alca_tilt", () -> -turnDelta(entity) * 0.5D);
        setFallbackMolangVariable(animatable, entity, parser, "ichty_pitch", () -> flightPitch(entity));
        setFallbackMolangVariable(animatable, entity, parser, "ichty_roll", () -> -turnDelta(entity) * 0.5D);
        setFallbackMolangVariable(animatable, entity, parser, "micro_roll", () -> -turnDelta(entity) * 0.5D);
        setFallbackMolangVariable(animatable, entity, parser, "dl_lean", () -> turnDelta(entity) * 0.5D);
        setFallbackMolangVariable(animatable, entity, parser, "th_pitch", () -> flightPitch(entity));
        setFallbackMolangVariable(animatable, entity, parser, "th_ec", () -> turnDelta(entity) * 0.35D);
        setFallbackMolangVariable(animatable, entity, parser, "th_ed", () -> turnDelta(entity) * 0.2D);
        setFallbackMolangVariable(animatable, entity, parser, "alca_wet", () -> bool(entity.isInWaterOrRain() || flag(entity, "isWet")));
        setFallbackMolangVariable(animatable, entity, parser, "ar_next", () -> readNumber(entity, "getArNext", "getAraNext"));
        setFallbackMolangVariable(animatable, entity, parser, "ar_spd", () -> readNumber(entity, "getArSpd", "getAraSpeed", "getBedrockAraSpeed"));
        setFallbackMolangVariable(animatable, entity, parser, "ar_w", () -> readNumber(entity, "getArW", "getAraW"));
        setFallbackMolangVariable(animatable, entity, parser, "dl_err", () -> readNumber(entity, "getDlErr", "getDiplocaulusError"));
        setFallbackMolangVariable(animatable, entity, parser, "ichty_look_t", () -> lookPhase(entity.getUUID()));

        animatable.applySourceMolangScripts(entity);
    }

    @Override
    public void setCustomAnimations(
            SourceBedrockAnimatable animatable,
            long instanceId,
            AnimationState<SourceBedrockAnimatable> animationState
    ) {
        super.setCustomAnimations(animatable, instanceId, animationState);
        Entity entity = animatable.getCurrentEntity();
        if (entity == null) {
            return;
        }
        BakedGeoModel bakedModel = getBakedModel(getModelResource(animatable));
        SourceBedrockVisibility.apply(
                bakedModel,
                BedrockAssetCatalog.primaryTexturePass(this.species, entity)
        );
    }

    @Override
    public ResourceLocation getAnimationResource(SourceBedrockAnimatable animatable) {
        return BedrockAssetCatalog.animationResource();
    }

    private static Vec3 lookRotation(Entity entity) {
        Entity target = entity instanceof Mob mob ? mob.getTarget() : null;
        if (target == null) {
            var player = Minecraft.getInstance().player;
            if (player != null && player != entity && player.distanceToSqr(entity) <= 256.0D) {
                target = player;
            }
        }
        if (target == null) {
            double headYaw = readNumber(entity, "getYHeadRot");
            return new Vec3(entity.getXRot(), wrapDegrees(headYaw - bodyYaw(entity)), 0.0D);
        }
        return rotationTo(entity, new Vec3(target.getX(), target.getEyeY(), target.getZ()));
    }

    private static Vec3 rotationTo(Entity entity, Vec3 target) {
        double dx = target.x - entity.getX();
        double dy = target.y - entity.getEyeY();
        double dz = target.z - entity.getZ();
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        double yaw = Math.toDegrees(Math.atan2(dz, dx)) - 90.0D;
        double pitch = -Math.toDegrees(Math.atan2(dy, Math.max(1.0E-6D, horizontal)));
        return new Vec3(pitch, wrapDegrees(yaw - bodyYaw(entity)), 0.0D);
    }

    private static double wrapDegrees(double value) {
        value %= 360.0D;
        if (value >= 180.0D) value -= 360.0D;
        if (value < -180.0D) value += 360.0D;
        return value;
    }

    private static double turnDelta(Entity entity) {
        double current = bodyYaw(entity);
        double previous = entity instanceof LivingEntity living ? living.yBodyRotO : entity.yRotO;
        return wrapDegrees(current - previous);
    }

    private static double flightPitch(Entity entity) {
        Vec3 velocity = entity.getDeltaMovement();
        double horizontal = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        if (velocity.lengthSqr() < 1.0E-5D) return entity.getXRot();
        return -Math.toDegrees(Math.atan2(velocity.y, Math.max(1.0E-6D, horizontal)));
    }

    private static double readFieldNumber(Entity entity, String name) {
        for (Class<?> type = entity.getClass(); type != null; type = type.getSuperclass()) {
            try {
                java.lang.reflect.Field field = type.getDeclaredField(name);
                field.setAccessible(true);
                Object value = field.get(entity);
                if (value instanceof Number number) return number.doubleValue();
            } catch (ReflectiveOperationException | RuntimeException ignored) {
            }
        }
        return 0.0D;
    }

    private void setFallbackMolangVariable(
            SourceBedrockAnimatable animatable,
            Entity entity,
            MolangParser parser,
            String name,
            java.util.function.DoubleSupplier supplier
    ) {
        if (!BedrockAssetCatalog.sourceScriptAssigns(this.species, name)) {
            parser.setValue("variable." + name, supplier);
        }
    }

    private static double bodyYaw(Entity entity) {
        return entity instanceof LivingEntity living ? living.yBodyRot : entity.getYRot();
    }

    private static double majungasaurusMovement(Entity entity) {
        double speed = entity.getDeltaMovement().horizontalDistance() * 20.0D;
        if (speed > 3.0D) {
            return 2.0D;
        }
        return speed > 0.1D ? 1.0D : 0.0D;
    }

    private static double lookPhase(UUID uuid) {
        long mixed = uuid.getMostSignificantBits() ^ Long.rotateLeft(uuid.getLeastSignificantBits(), 23);
        return Math.floorMod(mixed, 11_000L) / 1_000.0D;
    }

    private static double bool(boolean value) {
        return value ? 1.0D : 0.0D;
    }

    private static boolean flag(Entity entity, String... methods) {
        for (String name : methods) {
            Object value = readValue(entity, name);
            if (value instanceof Boolean result && result) {
                return true;
            }
        }
        return false;
    }

    private static double readNumber(Entity entity, String... methods) {
        for (String name : methods) {
            Object value = readValue(entity, name);
            if (value instanceof Number number) {
                return number.doubleValue();
            }
        }
        return 0.0D;
    }

    private static Object readValue(Entity entity, String methodName) {
        for (String candidate : new String[]{methodName, "is" + capitalize(methodName)}) {
            try {
                Method method = entity.getClass().getMethod(candidate);
                return method.invoke(entity);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    private static String capitalize(String value) {
        if (value.isEmpty()) {
            return value;
        }
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }
}
