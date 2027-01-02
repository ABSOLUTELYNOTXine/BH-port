package com.absolutelynotxine.boh.client.bedrock;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import software.bernie.geckolib.animatable.GeoReplacedEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;
import software.bernie.geckolib.core.molang.MolangParser;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import java.util.UUID;
import java.util.HashSet;
import java.util.Set;

public final class SourceBedrockAnimatable implements GeoReplacedEntity {
    private final EntityType<?> replacingType;
    private final String species;
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Map<String, RawAnimation> animationCache = new HashMap<>();
    private final Map<String, Map<Integer, ControllerMemory>> controllerStates = new HashMap<>();
    private final Map<UUID, Map<String, Double>> molangVariables = new HashMap<>();
    private final Map<UUID, Long> lastRenderNanos = new HashMap<>();
    private final Map<UUID, Double> frameDeltaSeconds = new HashMap<>();
    private final Set<UUID> initializedMolangEntities = new HashSet<>();
    private Entity currentEntity;

    public SourceBedrockAnimatable(EntityType<?> replacingType, String species) {
        this.replacingType = replacingType;
        this.species = species;
    }

    @Override
    public EntityType<?> getReplacingEntityType() {
        return this.replacingType;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        if (!BedrockAnimationRuntime.register(this, controllers)) {
            controllers.add(new AnimationController<>(this, "bedrock_source_fallback", 4, this::selectAnimation));
        }
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    public Entity getCurrentEntity() {
        return this.currentEntity;
    }

    public String getSpecies() {
        return this.species;
    }

    public double molangVariable(UUID entityId, String name, double defaultValue) {
        return this.molangVariables
                .getOrDefault(entityId, Map.of())
                .getOrDefault(name, defaultValue);
    }

    public void setMolangVariable(UUID entityId, String name, double value) {
        this.molangVariables
                .computeIfAbsent(entityId, ignored -> new HashMap<>())
                .put(name, value);
        if (this.molangVariables.size() > 2048) {
            UUID oldest = this.molangVariables.keySet().iterator().next();
            if (!oldest.equals(entityId)) {
                this.molangVariables.remove(oldest);
            }
        }
    }

    public void loadMolangVariables(Entity entity) {
        UUID entityId = entity.getUUID();
        Map<String, Double> values = this.molangVariables.getOrDefault(entityId, Map.of());
        MolangParser parser = MolangParser.INSTANCE;
        for (String name : BedrockAssetCatalog.molangVariableNames()) {
            double value = values.getOrDefault(name, 0.0D);
            parser.setValue("variable." + name, () -> value);
        }

        long now = System.nanoTime();
        Long previous = this.lastRenderNanos.put(entityId, now);
        double delta = previous == null ? 1.0D / 60.0D : (now - previous) / 1_000_000_000.0D;
        this.frameDeltaSeconds.put(entityId, Math.max(0.0D, Math.min(0.1D, delta)));
    }

    public void saveMolangVariables(Entity entity) {
        UUID entityId = entity.getUUID();
        Map<String, Double> values = this.molangVariables.computeIfAbsent(
                entityId, ignored -> new HashMap<>()
        );
        MolangParser parser = MolangParser.INSTANCE;
        for (String name : BedrockAssetCatalog.molangVariableNames()) {
            values.put(name, parser.getVariable("variable." + name).get());
        }
    }

    public double frameDeltaSeconds(Entity entity) {
        return this.frameDeltaSeconds.getOrDefault(entity.getUUID(), 1.0D / 60.0D);
    }

    public void applySourceMolangScripts(Entity entity) {
        UUID entityId = entity.getUUID();
        if (!this.initializedMolangEntities.contains(entityId)) {
            runScripts(entity, "initialize");
            this.initializedMolangEntities.add(entityId);
        }
        runScripts(entity, "pre_animation");
    }

    private void runScripts(Entity entity, String scriptName) {
        for (String source : BedrockAssetCatalog.sourceScripts(this.species, scriptName)) {
            String prepared = prepareSourceScript(entity, scriptName, source);
            if (prepared == null || prepared.isBlank()) continue;
            try {
                MolangParser.parseExpression(prepared).get();
            } catch (Exception exception) {
                throw new IllegalStateException(
                        "Failed to execute original Bedrock " + scriptName + " script for "
                                + this.species + " (" + entity.getUUID() + "): " + prepared,
                        exception
                );
            }
        }
    }

    private String prepareSourceScript(Entity entity, String scriptName, String source) {
        if (this.species.equals("thoracopterus") && scriptName.equals("pre_animation")) {
            if (source.startsWith("v.th_base =")) {
                return "v.th_base = " + readEntityNumber(entity, "getBedrockBaseVariant") + ";";
            }
            if (source.startsWith("v.th_eyes =")) {
                return "v.th_eyes = " + readEntityNumber(entity, "getBedrockEyeVariant") + ";";
            }
            if (source.startsWith("v.th_fins =")) {
                return "v.th_fins = " + readEntityNumber(entity, "getBedrockFinVariant") + ";";
            }
            if (source.startsWith("v.th_tail =")) {
                return "v.th_tail = " + readEntityNumber(entity, "getBedrockTailVariant") + ";";
            }
        }

        if (this.species.equals("majungasaurus") && scriptName.equals("pre_animation")) {
            double deltaX = entity.getX() - entity.xo;
            double deltaZ = entity.getZ() - entity.zo;
            source = source.replace("q.position_delta(0)", Double.toString(deltaX))
                    .replace("query.position_delta(0)", Double.toString(deltaX))
                    .replace("q.position_delta(2)", Double.toString(deltaZ))
                    .replace("query.position_delta(2)", Double.toString(deltaZ));
        }
        return source;
    }

    private static double readEntityNumber(Entity entity, String methodName) {
        try {
            Object result = entity.getClass().getMethod(methodName).invoke(entity);
            return result instanceof Number number ? number.doubleValue() : 0.0D;
        } catch (ReflectiveOperationException ignored) {
            return 0.0D;
        }
    }

    public RawAnimation animation(String cacheKey, Supplier<RawAnimation> factory) {
        return this.animationCache.computeIfAbsent(cacheKey, ignored -> factory.get());
    }

    public ControllerMemory controllerMemory(String controllerAlias, int entityId) {
        return this.controllerStates
                .computeIfAbsent(controllerAlias, ignored -> new HashMap<>())
                .computeIfAbsent(entityId, ignored -> new ControllerMemory());
    }

    public static final class ControllerMemory {
        private String stateName;
        private int enteredTick;
        private int lastEvaluatedTick = Integer.MIN_VALUE;

        public String stateName() { return this.stateName; }
        public int enteredTick() { return this.enteredTick; }
        public int lastEvaluatedTick() { return this.lastEvaluatedTick; }
        public void setLastEvaluatedTick(int tick) { this.lastEvaluatedTick = tick; }

        public void enter(String state, int tick) {
            this.stateName = state;
            this.enteredTick = tick;
            this.lastEvaluatedTick = tick;
        }
    }

    public void setCurrentEntity(Entity entity) {
        this.currentEntity = entity;
    }

    private PlayState selectAnimation(AnimationState<SourceBedrockAnimatable> state) {
        Entity entity = this.currentEntity;
        if (!(entity instanceof LivingEntity living) || !entity.isAlive()) {
            return PlayState.STOP;
        }

        String animationId = null;

        if (living.isSleeping() || flag(entity, "isSleeping", "isNapping")) {
            animationId = animation(entity, "sleep", "rest", "idle");
        } else if (flag(entity, "isRoaring")) {
            animationId = animation(entity, "roar", "scream", "attack");
        } else if (flag(entity, "isHiding")) {
            animationId = animation(entity, "hide", "hiding", "curl", "idle");
        } else if (flag(entity, "isStalking")) {
            animationId = animation(entity, "stalk", "sneak", "walk", "idle");
        } else if (flag(entity, "isEating")) {
            animationId = animation(entity, "eat", "feeding", "idle");
        } else if (flag(entity, "isBuried", "isBurrowed", "isDigging")) {
            animationId = animation(entity, "buried_idle", "burrow_idle", "burrow", "dig");
        } else if (flag(entity, "isPeeking")) {
            animationId = animation(entity, "peek", "look", "idle");
        } else if (flag(entity, "isShelled")) {
            animationId = animation(entity, "shell_inside", "shell", "idle");
        } else if (flag(entity, "isDiving")) {
            animationId = animation(entity, "dive", "swim", "glide");
        } else if (flag(entity, "isSliding")) {
            animationId = animation(entity, "slide", "land", "run");
        } else if (flag(entity, "isGliding")) {
            animationId = animation(entity, "glide", "fly", "fall");
        } else if (flag(entity, "isDashing")) {
            animationId = animation(entity, "lunge", "dash", "run", "attack");
        } else if (flag(entity, "isAttackAnimating")) {
            animationId = animation(entity, "attack", "bite", "charge");
        } else if (flag(entity, "isSpecialIdling")) {
            animationId = animation(entity, "special_idle", "idle", "rest");
        } else if (flag(entity, "isAttached", "isClimbing")) {
            animationId = animation(entity, "climb", "hang", "attached", "idle");
        } else if (flag(entity, "isShaking")) {
            animationId = animation(entity, "shake", "roar", "idle");
        } else if (flag(entity, "isRunningOnWater")) {
            animationId = animation(entity, "run_water", "run", "walk");
        } else if (entity.isPassenger() || entity instanceof TamableAnimal tamable && tamable.isOrderedToSit()) {
            animationId = animation(entity, "sit", "ride", "idle");
        } else if (entity instanceof Mob mob && mob.getTarget() != null) {
            animationId = animation(entity, "attack", "run", "walk", "move", "swim");
        } else if (living.isInWater()) {
            boolean moving = entity.getDeltaMovement().horizontalDistanceSqr() > 0.0008;
            animationId = moving
                    ? animation(entity, "swim", "move", "glide")
                    : animation(entity, "idle_swim", "swim_idle", "idle", "rest");
        } else if (!entity.onGround() && hasAnimation(entity, "fly", "glide", "fall")) {
            animationId = animation(entity, "fly", "glide", "fall");
        } else if (entity.getDeltaMovement().horizontalDistanceSqr() > 0.0008) {
            boolean running = entity.isSprinting()
                    || entity.getDeltaMovement().horizontalDistanceSqr() > 0.035;
            animationId = running
                    ? animation(entity, "run", "sprint", "walk", "move")
                    : animation(entity, "walk", "move", "run", "sprint");
        } else {
            animationId = animation(entity, "idle", "special_idle", "rest", "idle_swim", "swim_idle", "move", "walk");
        }

        if (animationId == null) {
            return PlayState.STOP;
        }

        RawAnimation animation = this.animationCache.computeIfAbsent(
                animationId,
                id -> RawAnimation.begin().thenLoop(id)
        );
        return state.setAndContinue(animation);
    }

    private String animation(Entity entity, String... aliases) {
        if (entity instanceof LivingEntity living && living.isBaby()) {
            for (String alias : aliases) {
                String animation = BedrockAssetCatalog.animation(
                        this.species,
                        alias + "_baby",
                        "baby_" + alias
                );
                if (animation != null) {
                    return animation;
                }
            }
        }
        return BedrockAssetCatalog.animation(this.species, aliases);
    }

    private boolean hasAnimation(Entity entity, String... aliases) {
        return animation(entity, aliases) != null;
    }

    private static boolean flag(Entity entity, String... methods) {
        for (String methodName : methods) {
            try {
                Method method = entity.getClass().getMethod(methodName);
                if (Boolean.TRUE.equals(method.invoke(entity))) {
                    return true;
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return false;
    }
}
