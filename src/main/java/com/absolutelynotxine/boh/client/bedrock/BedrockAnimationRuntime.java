package com.absolutelynotxine.boh.client.bedrock;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.object.PlayState;

import java.util.Locale;
import java.util.Map;

public final class BedrockAnimationRuntime {
    private BedrockAnimationRuntime() {
    }

    public static boolean register(SourceBedrockAnimatable animatable, AnimatableManager.ControllerRegistrar registrar) {
        Map<String, JsonObject> definitions = BedrockAssetCatalog.animationControllers(animatable.getSpecies());
        if (definitions.isEmpty()) return false;

        for (Map.Entry<String, JsonObject> entry : definitions.entrySet()) {
            String alias = entry.getKey();
            JsonObject definition = entry.getValue();
            int tracks = BedrockAssetCatalog.animationTrackCount(definition);
            for (int track = 0; track < tracks; track++) {
                int animationTrack = track;
                String name = "bedrock_" + normalize(alias) + "_" + track;
                registrar.add(new AnimationController<>(
                        animatable,
                        name,
                        4,
                        state -> select(animatable, alias, definition, animationTrack, state)
                ));
            }
        }
        return true;
    }

    private static PlayState select(
            SourceBedrockAnimatable animatable,
            String controllerAlias,
            JsonObject definition,
            int track,
            AnimationState<SourceBedrockAnimatable> animationState
    ) {
        Entity entity = animatable.getCurrentEntity();
        if (!(entity instanceof LivingEntity) || !entity.isAlive()) return PlayState.STOP;
        JsonObject states = objectOrEmpty(definition, "states");
        if (states.size() == 0) return PlayState.STOP;

        SourceBedrockAnimatable.ControllerMemory memory =
                animatable.controllerMemory(controllerAlias, entity.getId());
        if (memory.stateName() == null) {
            String initial = stringValue(definition.get("initial_state"));
            if (initial == null || !states.has(initial)) initial = states.keySet().iterator().next();
            memory.enter(initial, entity.tickCount);
        }
        if (memory.lastEvaluatedTick() != entity.tickCount) {
            updateState(animatable.getSpecies(), states, entity, memory);
            memory.setLastEvaluatedTick(entity.tickCount);
        }

        JsonObject active = states.getAsJsonObject(memory.stateName());
        if (active == null) return PlayState.STOP;
        String alias = animationAtTrack(animatable.getSpecies(), active, track, entity, memory);
        if (alias == null) return PlayState.STOP;
        String animationId = BedrockAssetCatalog.animationId(animatable.getSpecies(), alias);
        if (animationId == null) return PlayState.STOP;

        int loop = BedrockAssetCatalog.animationLoopMode(animatable.getSpecies(), alias);
        String key = animationId + "#" + loop;
        RawAnimation raw = animatable.animation(key, () -> switch (loop) {
            case 1 -> RawAnimation.begin().thenLoop(animationId);
            case 2 -> RawAnimation.begin().thenPlayAndHold(animationId);
            default -> RawAnimation.begin().thenPlay(animationId);
        });
        return animationState.setAndContinue(raw);
    }

    private static void updateState(
            String species,
            JsonObject states,
            Entity entity,
            SourceBedrockAnimatable.ControllerMemory memory
    ) {
        JsonObject current = states.getAsJsonObject(memory.stateName());
        if (current == null) {
            memory.enter(states.keySet().iterator().next(), entity.tickCount);
            return;
        }

        double stateTime = Math.max(0.0D, (entity.tickCount - memory.enteredTick()) / 20.0D);
        boolean finished = allFinished(species, current, entity, memory);
        JsonArray transitions = current.getAsJsonArray("transitions");
        if (transitions == null) return;

        for (JsonElement element : transitions) {
            if (!element.isJsonObject()) continue;
            for (Map.Entry<String, JsonElement> rule : element.getAsJsonObject().entrySet()) {
                if (!states.has(rule.getKey())) continue;
                if (BedrockMolangEvaluator.evaluate(stringValue(rule.getValue()), entity, stateTime, finished)) {
                    memory.enter(rule.getKey(), entity.tickCount);
                    return;
                }
            }
        }
    }

    private static String animationAtTrack(
            String species,
            JsonObject state,
            int track,
            Entity entity,
            SourceBedrockAnimatable.ControllerMemory memory
    ) {
        JsonArray animations = state.getAsJsonArray("animations");
        if (animations == null || track >= animations.size()) return null;
        JsonElement entry = animations.get(track);
        if (entry.isJsonPrimitive() && entry.getAsJsonPrimitive().isString()) return entry.getAsString();
        if (!entry.isJsonObject()) return null;

        double stateTime = Math.max(0.0D, (entity.tickCount - memory.enteredTick()) / 20.0D);
        for (Map.Entry<String, JsonElement> option : entry.getAsJsonObject().entrySet()) {
            String condition = stringValue(option.getValue());
            if (condition == null || BedrockMolangEvaluator.evaluate(condition, entity, stateTime, false)) {
                return option.getKey();
            }
        }
        return null;
    }

    private static boolean allFinished(
            String species,
            JsonObject state,
            Entity entity,
            SourceBedrockAnimatable.ControllerMemory memory
    ) {
        JsonArray animations = state.getAsJsonArray("animations");
        if (animations == null || animations.size() == 0) return true;
        double duration = 0.0D;
        boolean hasAnimation = false;
        for (int i = 0; i < animations.size(); i++) {
            String alias = animationAtTrack(species, state, i, entity, memory);
            if (alias == null) continue;
            hasAnimation = true;
            if (BedrockAssetCatalog.animationLoopMode(species, alias) == 1) return false;
            duration = Math.max(duration, BedrockAssetCatalog.animationLength(species, alias));
        }
        double stateTime = Math.max(0.0D, (entity.tickCount - memory.enteredTick()) / 20.0D);
        return !hasAnimation || stateTime >= duration;
    }

    private static JsonObject objectOrEmpty(JsonObject object, String key) {
        JsonElement element = object.get(key);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
    }

    private static String stringValue(JsonElement element) {
        return element == null || element.isJsonNull() ? null : element.getAsString();
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "_");
    }
}
