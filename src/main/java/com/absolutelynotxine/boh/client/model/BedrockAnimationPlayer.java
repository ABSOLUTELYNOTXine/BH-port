package com.absolutelynotxine.boh.client.model;

import com.absolutelynotxine.boh.entity.SabertoothSalmonEntity;
import com.absolutelynotxine.boh.entity.PortedFishEntity;
import com.absolutelynotxine.boh.entity.StenonichusEntity;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import com.absolutelynotxine.boh.registry.ModSounds;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class BedrockAnimationPlayer {
    private final String species;
    private final Map<String, AnimationClip> animations = new HashMap<>();
    private final Map<UUID, AnimationClock> clocks = new HashMap<>();
    private final Map<UUID, TurnSmoothing> turnStates = new HashMap<>();
    private final Map<String, String> adultBoneParents;
    private final Map<String, String> babyBoneParents;

    BedrockAnimationPlayer(String species) {
        this.species = species;
        this.adultBoneParents = loadBoneHierarchy(
                "assets/boh/bedrock/geo/" + species + ".geo.json"
        );
        if (species.equals("stenonichus") || species.equals("sabertooth_salmon")) {
            this.babyBoneParents = loadBoneHierarchy(
                    "assets/boh/bedrock/geo/baby_" + species + ".geo.json"
            );
            load("assets/boh/bedrock/animations/baby_" + species + ".animation.json");
        } else {
            this.babyBoneParents = Map.of();
        }
        load("assets/boh/bedrock/animations/" + species + ".animation.json");
        if (species.equals("stenonichus")) {
            load("assets/boh/bedrock/animations/zzz.animation.json");
        }
    }

    boolean hasAnimation(String name) {
        return this.animations.containsKey(name);
    }

    boolean isAnimationFinished(Mob entity, String name, float partialTick) {
        AnimationClip clip = this.animations.get(name);
        if (clip == null) {
            return true;
        }
        if (clip.looping || clip.length <= 0.0F) {
            return false;
        }
        AnimationClock clock = this.clocks.get(entity.getUUID());
        if (clock == null) {
            return false;
        }
        Integer startTick = clock.startTicks.get(name);
        return startTick != null
                && (entity.tickCount - startTick + partialTick) / 20.0F >= clip.length;
    }

    void apply(ModelPart root, Mob entity, String mainAnimation,
               List<String> additiveAnimations, float partialTick) {
        root.y = 24.0F;
        TurnOffsets turnOffsets = this.updateTurnSmoothing(entity, partialTick);
        boolean baby = mainAnimation.contains(".baby.") && !this.babyBoneParents.isEmpty();
        Map<String, ModelPart> parts = resolveParts(
                root,
                baby ? this.babyBoneParents : this.adultBoneParents
        );
        AnimationClock clock = this.clocks.computeIfAbsent(entity.getUUID(), ignored -> new AnimationClock());
        String animationKey = mainAnimation + "|" + String.join("|", additiveAnimations);
        if (!animationKey.equals(clock.activeAnimationKey)) {
            boolean geometryChanged = clock.activeBaby != baby;
            clock.transitionFrom = geometryChanged ? null : clock.lastRenderedPose;
            clock.transitionStartTick = entity.tickCount;
            clock.transitionDuration = geometryChanged
                    ? 0.0F
                    : this.transitionDuration(clock, mainAnimation, additiveAnimations);
            clock.activeAnimationKey = animationKey;
            clock.activeMainAnimation = mainAnimation;
            clock.activeAdditiveAnimations = List.copyOf(additiveAnimations);
            clock.activeBaby = baby;
        }

        for (ModelPart part : parts.values()) {
            part.resetPose();
        }
        java.util.Set<String> activeAnimations = new java.util.HashSet<>();
        activeAnimations.add(mainAnimation);
        activeAnimations.addAll(additiveAnimations);
        clock.startTicks.keySet().retainAll(activeAnimations);
        clock.lastSoundTimes.keySet().retainAll(activeAnimations);

        float mainTime = this.animationTime(entity, mainAnimation, partialTick);
        Map<String, Double> variables = variables(entity, mainTime, partialTick, turnOffsets, clock);
        this.playSoundEffects(entity, mainAnimation, mainTime, clock);
        applyAnimation(this.animations.get(mainAnimation), mainTime, parts, variables);
        for (String name : additiveAnimations) {
            AnimationClip clip = this.animations.get(name);
            if (clip != null) {
                float time = this.animationTime(entity, name, partialTick);
                this.playSoundEffects(entity, name, time, clock);
                applyAnimation(clip, time, parts, variables);
            }
        }

        this.blendFromPreviousPose(parts, clock, entity.tickCount, partialTick);
        clock.lastRenderedPose = capturePose(parts);
        clock.rotV = variables.getOrDefault("variable.rot_v", clock.rotV);
    }

    private void playSoundEffects(Mob entity, String animationName, float time, AnimationClock clock) {
        if (!entity.level().isClientSide) {
            return;
        }
        AnimationClip clip = this.animations.get(animationName);
        if (clip == null || clip.soundEffects.isEmpty()) {
            return;
        }

        double currentTime = Math.max(0.0D, time);
        double previousTime = clock.lastSoundTimes.getOrDefault(animationName, -0.0001D);
        if (currentTime < previousTime) {
            previousTime = -0.0001D;
        }
        if (currentTime - previousTime > 0.25D) {
            previousTime = currentTime - 0.25D;
        }

        if (clip.looping && clip.length > 0.0F) {
            long firstCycle = (long) Math.floor(Math.max(0.0D, previousTime) / clip.length);
            long lastCycle = (long) Math.floor(currentTime / clip.length);
            for (long cycle = firstCycle; cycle <= lastCycle; cycle++) {
                double cycleStart = cycle * clip.length;
                for (SoundEffectKeyframe keyframe : clip.soundEffects) {
                    double eventTime = cycleStart + keyframe.time;
                    if (eventTime > previousTime && eventTime <= currentTime) {
                        this.playSoundEffect(entity, keyframe.effect);
                    }
                }
            }
        } else {
            for (SoundEffectKeyframe keyframe : clip.soundEffects) {
                if (keyframe.time > previousTime && keyframe.time <= currentTime) {
                    this.playSoundEffect(entity, keyframe.effect);
                }
            }
        }
        clock.lastSoundTimes.put(animationName, currentTime);
    }

    private void playSoundEffect(Mob entity, String effect) {
        SoundEvent sound;
        float volume = 1.0F;
        float pitchRange = 0.1F;
        switch (this.species) {
            case "stenonichus" -> {
                switch (effect) {
                    case "step" -> {
                        sound = ModSounds.STENONICHUS_STEP.get();
                        volume = 0.15F;
                    }
                    case "step_-6dB" -> {
                        sound = ModSounds.STENONICHUS_STEP.get();
                        volume = 0.075F;
                    }
                    case "attack" -> sound = ModSounds.STENONICHUS_ATTACK.get();
                    case "roar" -> sound = ModSounds.STENONICHUS_ROAR.get();
                    default -> {
                        return;
                    }
                }
            }
            case "sabertooth_salmon" -> {
                if (!effect.equals("attack")) {
                    return;
                }
                sound = ModSounds.SABERTOOTH_SALMON_ATTACK.get();
                pitchRange = 0.2F;
            }
            default -> {
                return;
            }
        }

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.level != entity.level()) {
            return;
        }
        float pitch = (1.0F - pitchRange) + entity.getRandom().nextFloat() * pitchRange * 2.0F;
        minecraft.level.playLocalSound(
                entity.getX(),
                entity.getY(),
                entity.getZ(),
                sound,
                SoundSource.HOSTILE,
                volume,
                pitch,
                false
        );
    }

    private float transitionDuration(
            AnimationClock clock,
            String nextMainAnimation,
            List<String> nextAdditiveAnimations
    ) {
        java.util.Set<String> oldOverlays = new java.util.HashSet<>(clock.activeAdditiveAnimations);
        java.util.Set<String> newOverlays = new java.util.HashSet<>(nextAdditiveAnimations);
        java.util.Set<String> changedOverlays = new java.util.HashSet<>(oldOverlays);
        changedOverlays.addAll(newOverlays);
        changedOverlays.removeIf(name -> oldOverlays.contains(name) == newOverlays.contains(name));

        for (String overlay : changedOverlays) {
            if (overlay.endsWith(".eat") || overlay.endsWith(".roar")) {
                return 0.2F;
            }
            if (overlay.endsWith(".attack") && this.species.equals("sabertooth_salmon")) {
                return 0.05F;
            }
        }

        String previous = clock.activeMainAnimation;
        if (previous.equals(nextMainAnimation)) {
            return 0.0F;
        }

        if (this.species.equals("stenonichus")) {
            if (previous.endsWith(".run") || previous.endsWith(".swim")) {
                return 0.65F;
            }
            if (previous.endsWith(".fall")) {
                return 0.2F;
            }
            return 0.5F;
        }
        if (this.species.equals("diplocaulus")) {
            if (previous.endsWith(".rest") || previous.endsWith(".resting") || previous.endsWith(".wake")) {
                return 0.2F;
            }
            return 0.5F;
        }
        return 0.5F;
    }

    private void blendFromPreviousPose(
            Map<String, ModelPart> parts,
            AnimationClock clock,
            int tickCount,
            float partialTick
    ) {
        if (clock.transitionFrom == null || clock.transitionDuration <= 0.0F) {
            return;
        }

        float elapsed = Math.max(0.0F,
                (tickCount - clock.transitionStartTick + partialTick) / 20.0F);
        float progress = Mth.clamp(elapsed / clock.transitionDuration, 0.0F, 1.0F);
        float amount = this.species.equals("diplocaulus")
                ? progress * progress * (3.0F - 2.0F * progress)
                : progress;

        for (Map.Entry<String, ModelPart> entry : parts.entrySet()) {
            PartPoseSnapshot previous = clock.transitionFrom.get(entry.getKey());
            if (previous == null) {
                continue;
            }
            ModelPart part = entry.getValue();
            part.x = Mth.lerp(amount, previous.x, part.x);
            part.y = Mth.lerp(amount, previous.y, part.y);
            part.z = Mth.lerp(amount, previous.z, part.z);
            part.xRot = lerpRadians(amount, previous.xRot, part.xRot);
            part.yRot = lerpRadians(amount, previous.yRot, part.yRot);
            part.zRot = lerpRadians(amount, previous.zRot, part.zRot);
            part.xScale = Mth.lerp(amount, previous.xScale, part.xScale);
            part.yScale = Mth.lerp(amount, previous.yScale, part.yScale);
            part.zScale = Mth.lerp(amount, previous.zScale, part.zScale);
        }

        if (progress >= 1.0F) {
            clock.transitionFrom = null;
        }
    }

    private static float lerpRadians(float amount, float from, float to) {
        float twoPi = (float) (Math.PI * 2.0D);
        float pi = (float) Math.PI;
        float difference = (to - from) % twoPi;
        if (difference > pi) {
            difference -= twoPi;
        } else if (difference < -pi) {
            difference += twoPi;
        }
        return from + amount * difference;
    }

    private static Map<String, PartPoseSnapshot> capturePose(Map<String, ModelPart> parts) {
        Map<String, PartPoseSnapshot> pose = new LinkedHashMap<>();
        for (Map.Entry<String, ModelPart> entry : parts.entrySet()) {
            ModelPart part = entry.getValue();
            pose.put(entry.getKey(), new PartPoseSnapshot(
                    part.x, part.y, part.z,
                    part.xRot, part.yRot, part.zRot,
                    part.xScale, part.yScale, part.zScale
            ));
        }
        return pose;
    }

    private float animationTime(Mob entity, String name, float partialTick) {
        AnimationClock clock = this.clocks.computeIfAbsent(entity.getUUID(), ignored -> new AnimationClock());
        int startTick = clock.startTicks.computeIfAbsent(name, ignored -> entity.tickCount);
        return Math.max(0.0F, (entity.tickCount - startTick + partialTick) / 20.0F);
    }

    private void load(String path) {
        try (InputStream stream = BedrockAnimationPlayer.class.getClassLoader().getResourceAsStream(path)) {
            if (stream == null) {
                return;
            }
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                JsonObject sourceAnimations = root.getAsJsonObject("animations");
                if (sourceAnimations == null) {
                    return;
                }
                for (Map.Entry<String, JsonElement> entry : sourceAnimations.entrySet()) {
                    JsonObject source = entry.getValue().getAsJsonObject();
                    float length = source.has("animation_length")
                            ? source.get("animation_length").getAsFloat()
                            : 0.0F;
                    boolean looping = source.has("loop")
                            && source.get("loop").isJsonPrimitive()
                            && source.get("loop").getAsJsonPrimitive().isBoolean()
                            && source.get("loop").getAsBoolean();
                    List<SoundEffectKeyframe> soundEffects = new ArrayList<>();
                    JsonObject sourceSounds = source.has("sound_effects")
                            ? source.getAsJsonObject("sound_effects")
                            : new JsonObject();
                    for (Map.Entry<String, JsonElement> soundEntry : sourceSounds.entrySet()) {
                        try {
                            float time = Float.parseFloat(soundEntry.getKey());
                            JsonElement event = soundEntry.getValue();
                            String effect = event.isJsonObject() && event.getAsJsonObject().has("effect")
                                    ? event.getAsJsonObject().get("effect").getAsString()
                                    : "";
                            if (!effect.isEmpty()) {
                                soundEffects.add(new SoundEffectKeyframe(time, effect));
                            }
                        } catch (NumberFormatException ignored) {
                        }
                    }
                    soundEffects.sort(Comparator.comparingDouble(SoundEffectKeyframe::time));

                    Map<String, BoneAnimation> bones = new LinkedHashMap<>();
                    JsonObject sourceBones = source.has("bones")
                            ? source.getAsJsonObject("bones")
                            : new JsonObject();
                    for (Map.Entry<String, JsonElement> boneEntry : sourceBones.entrySet()) {
                        JsonObject channels = boneEntry.getValue().getAsJsonObject();
                        BoneAnimation animation = new BoneAnimation();
                        if (channels.has("rotation")) {
                            animation.rotation = Channel.read(channels.get("rotation"));
                        }
                        if (channels.has("position")) {
                            animation.position = Channel.read(channels.get("position"));
                        }
                        if (channels.has("scale")) {
                            animation.scale = Channel.read(channels.get("scale"));
                        }
                        bones.put(boneEntry.getKey(), animation);
                    }
                    this.animations.put(
                            entry.getKey(),
                            new AnimationClip(length, looping, bones, soundEffects)
                    );
                }
            }
        } catch (IOException | RuntimeException exception) {
            throw new IllegalStateException("Unable to load Bedrock animation " + path, exception);
        }
    }

    private static Map<String, String> loadBoneHierarchy(String path) {
        try (InputStream stream = BedrockAnimationPlayer.class.getClassLoader().getResourceAsStream(path)) {
            if (stream == null) {
                throw new IllegalStateException("Missing Bedrock geometry resource " + path);
            }
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                JsonObject document = JsonParser.parseReader(reader).getAsJsonObject();
                JsonArray geometries = document.getAsJsonArray("minecraft:geometry");
                if (geometries == null || geometries.isEmpty()) {
                    throw new IllegalStateException("No geometry data in " + path);
                }
                JsonArray bones = geometries.get(0).getAsJsonObject().getAsJsonArray("bones");
                Map<String, String> hierarchy = new LinkedHashMap<>();
                for (JsonElement element : bones) {
                    JsonObject bone = element.getAsJsonObject();
                    String name = bone.get("name").getAsString();
                    String parent = bone.has("parent") ? bone.get("parent").getAsString() : null;
                    hierarchy.put(name, parent);
                }
                return hierarchy;
            }
        } catch (IOException | RuntimeException exception) {
            throw new IllegalStateException("Unable to read Bedrock bone hierarchy " + path, exception);
        }
    }

    private static Map<String, ModelPart> resolveParts(
            ModelPart root,
            Map<String, String> hierarchy
    ) {
        Map<String, ModelPart> parts = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : hierarchy.entrySet()) {
            ModelPart parent = entry.getValue() == null
                    ? root
                    : parts.get(entry.getValue());
            if (parent == null) {
                throw new IllegalStateException("Missing parent model part " + entry.getValue());
            }
            parts.put(entry.getKey(), parent.getChild(entry.getKey()));
        }
        return parts;
    }

    private static void applyAnimation(AnimationClip clip, float time,
                                       Map<String, ModelPart> parts, Map<String, Double> variables) {
        if (clip == null) {
            return;
        }
        float animationTime = time;
        if (clip.length > 0.0F) {
            animationTime = clip.looping
                    ? animationTime % clip.length
                    : Math.min(animationTime, clip.length);
        }
        put(variables, "query.anim_time", animationTime);
        for (Map.Entry<String, BoneAnimation> entry : clip.bones.entrySet()) {
            ModelPart part = parts.get(entry.getKey());
            if (part == null) {
                continue;
            }
            BoneAnimation bone = entry.getValue();
            if (bone.rotation != null) {
                float[] value = bone.rotation.sample(animationTime, variables);
                part.xRot += Mth.DEG_TO_RAD * -value[0];
                part.yRot += Mth.DEG_TO_RAD * value[1];
                part.zRot += Mth.DEG_TO_RAD * -value[2];
            }
            if (bone.position != null) {
                float[] value = bone.position.sample(animationTime, variables);
                part.x += value[0];
                part.y -= value[1];
                part.z += value[2];
            }
            if (bone.scale != null) {
                float[] value = bone.scale.sample(animationTime, variables);
                part.xScale *= value[0];
                part.yScale *= value[1];
                part.zScale *= value[2];
            }
        }
    }

    private static Map<String, Double> variables(Mob entity, float animationTime, float partialTick,
                                                 TurnOffsets turnOffsets, AnimationClock clock) {
        Map<String, Double> values = new HashMap<>();
        double horizontalSpeed = entity.getDeltaMovement().horizontalDistance();
        LivingEntity target = entity.getTarget();
        boolean baby = entity instanceof PortedFishEntity fish
                ? fish.isBaby()
                : entity instanceof AgeableMob ageable && ageable.isBaby();
        double inWater = entity.isInWater() ? 1.0D : 0.0D;
        double onGround = entity.onGround() ? 1.0D : 0.0D;
        double moving = horizontalSpeed > 0.01D ? 1.0D : 0.0D;
        double targetPitch = target == null ? 0.0D : target.getXRot();
        double targetYaw = target == null ? 0.0D : Mth.wrapDegrees(target.getYRot() - entity.getYRot());

        put(values, "query.anim_time", animationTime);
        put(values, "query.life_time", (entity.tickCount + partialTick) / 20.0D);
        put(values, "query.delta_time", turnOffsets.deltaTime);
        put(values, "query.vertical_speed", entity.getDeltaMovement().y);
        put(values, "query.modified_move_speed", horizontalSpeed * 20.0D);
        put(values, "query.ground_speed", horizontalSpeed * 20.0D);
        put(values, "query.target_x_rotation", targetPitch);
        put(values, "query.target_y_rotation", targetYaw);
        put(values, "query.body_y_rotation", entity.yBodyRot);
        put(values, "query.is_in_water", inWater);
        put(values, "query.is_on_ground", onGround);
        put(values, "query.is_baby", baby ? 1.0D : 0.0D);
        put(values, "query.is_moving", moving);
        put(values, "query.is_sprinting", entity.isSprinting() ? 1.0D : 0.0D);
        put(values, "query.has_target", target == null ? 0.0D : 1.0D);
        put(values, "query.is_alive", entity.isAlive() ? 1.0D : 0.0D);
        put(values, "query.is_sleeping",
                entity instanceof StenonichusEntity steno && steno.isSleeping() ? 1.0D : 0.0D);
        put(values, "query.is_sitting",
                entity instanceof StenonichusEntity steno && steno.isOrderedToSit() ? 1.0D : 0.0D);
        put(values, "query.is_charged",
                entity instanceof SabertoothSalmonEntity salmon && salmon.isCharged() ? 1.0D : 0.0D);
        put(values, "query.is_stunned",
                entity instanceof SabertoothSalmonEntity salmon && salmon.isCharged() ? 1.0D : 0.0D);
        put(values, "query.is_delayed_attacking", entity.getAttackAnim(partialTick) > 0.01F ? 1.0D : 0.0D);
        put(values, "query.is_eating",
                entity instanceof StenonichusEntity steno && steno.isEating() ? 1.0D : 0.0D);
        put(values, "query.is_item_equipped", 0.0D);
        put(values, "variable.rot_v", clock.rotV);
        put(values, "v.gp_root", turnOffsets.root);
        put(values, "v.gp_t1", turnOffsets.tailOne);
        put(values, "v.gp_t2", turnOffsets.tailTwo);
        return values;
    }

    private static void put(Map<String, Double> values, String key, double value) {
        values.put(key, value);
        if (key.startsWith("query.")) {
            values.put("q." + key.substring(6), value);
        }
    }

    private static final class AnimationClock {
        private final Map<String, Integer> startTicks = new HashMap<>();
        private final Map<String, Double> lastSoundTimes = new HashMap<>();
        private double rotV;
        private String activeAnimationKey = "";
        private String activeMainAnimation = "";
        private List<String> activeAdditiveAnimations = List.of();
        private boolean activeBaby;
        private int transitionStartTick;
        private float transitionDuration;
        private Map<String, PartPoseSnapshot> transitionFrom;
        private Map<String, PartPoseSnapshot> lastRenderedPose;
    }

    private record PartPoseSnapshot(
            float x, float y, float z,
            float xRot, float yRot, float zRot,
            float xScale, float yScale, float zScale
    ) {
    }

    private TurnOffsets updateTurnSmoothing(Mob entity, float partialTick) {
        TurnSmoothing state = this.turnStates.computeIfAbsent(
                entity.getUUID(), ignored -> new TurnSmoothing());
        double frameTime = (entity.tickCount + partialTick) / 20.0D;
        double deltaTime = Double.isNaN(state.lastFrameTime)
                ? 0.05D
                : Math.max(0.0D, Math.min(0.1D, frameTime - state.lastFrameTime));
        state.lastFrameTime = frameTime;

        double bodyYaw = entity.yBodyRot;
        if (!state.initialized) {
            state.angle0 = bodyYaw;
            state.angle1 = bodyYaw;
            state.angle2 = bodyYaw;
            state.initialized = true;
        }

        double leadingRate = entity instanceof SabertoothSalmonEntity ? 14.0D : 9.0D;
        state.angle0 += wrapDegrees(bodyYaw - state.angle0)
                * (1.0D - Math.exp(-leadingRate * deltaTime));
        state.angle1 += wrapDegrees(state.angle0 - state.angle1)
                * (1.0D - Math.exp(-6.0D * deltaTime));
        state.angle2 += wrapDegrees(state.angle1 - state.angle2)
                * (1.0D - Math.exp(-6.0D * deltaTime));

        return new TurnOffsets(
                deltaTime,
                wrapDegrees(state.angle0 - bodyYaw),
                -wrapDegrees(state.angle0 - state.angle1),
                -1.2D * wrapDegrees(state.angle1 - state.angle2)
        );
    }

    private static double wrapDegrees(double value) {
        return Mth.wrapDegrees((float) value);
    }

    private static final class TurnSmoothing {
        private boolean initialized;
        private double angle0;
        private double angle1;
        private double angle2;
        private double lastFrameTime = Double.NaN;
    }

    private record TurnOffsets(double deltaTime, double root, double tailOne, double tailTwo) {
    }

    private static final class AnimationClip {
        private final float length;
        private final boolean looping;
        private final Map<String, BoneAnimation> bones;
        private final List<SoundEffectKeyframe> soundEffects;

        private AnimationClip(
                float length,
                boolean looping,
                Map<String, BoneAnimation> bones,
                List<SoundEffectKeyframe> soundEffects
        ) {
            this.length = length;
            this.looping = looping;
            this.bones = bones;
            this.soundEffects = List.copyOf(soundEffects);
        }
    }

    private record SoundEffectKeyframe(float time, String effect) {
    }

    private static final class BoneAnimation {
        private Channel rotation;
        private Channel position;
        private Channel scale;
    }

    private static final class Channel {
        private final JsonElement staticVector;
        private final List<Keyframe> keyframes;

        private Channel(JsonElement staticVector, List<Keyframe> keyframes) {
            this.staticVector = staticVector;
            this.keyframes = keyframes;
        }

        private static Channel read(JsonElement source) {
            if (source.isJsonArray()) {
                return new Channel(source, List.of());
            }
            if (!source.isJsonObject()) {
                return new Channel(null, List.of());
            }
            JsonObject object = source.getAsJsonObject();
            if (object.has("pre") || object.has("post")) {
                return new Channel(null, List.of(Keyframe.read(0.0F, object)));
            }
            List<Keyframe> frames = new ArrayList<>();
            for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
                try {
                    float time = Float.parseFloat(entry.getKey());
                    frames.add(Keyframe.read(time, entry.getValue()));
                } catch (NumberFormatException ignored) {
                    return new Channel(source, List.of());
                }
            }
            frames.sort(Comparator.comparingDouble(frame -> frame.time));
            return new Channel(null, frames);
        }

        private float[] sample(float time, Map<String, Double> variables) {
            if (this.staticVector != null) {
                return vector(this.staticVector, variables);
            }
            if (this.keyframes.isEmpty()) {
                return new float[]{0.0F, 0.0F, 0.0F};
            }
            if (time <= this.keyframes.get(0).time) {
                return vector(this.keyframes.get(0).preOrPost(), variables);
            }
            Keyframe last = this.keyframes.get(this.keyframes.size() - 1);
            if (time >= last.time) {
                return vector(last.postOrPre(), variables);
            }
            for (int i = 0; i < this.keyframes.size() - 1; i++) {
                Keyframe left = this.keyframes.get(i);
                Keyframe right = this.keyframes.get(i + 1);
                if (time >= left.time && time <= right.time) {
                    float span = right.time - left.time;
                    float amount = span <= 0.0F ? 1.0F : (time - left.time) / span;
                    float[] start = vector(left.postOrPre(), variables);
                    float[] end = vector(right.preOrPost(), variables);
                    if ("step".equals(right.mode)) {
                        return start;
                    }
                    if ("catmullrom".equals(right.mode)) {
                        float[] before = i > 0
                                ? vector(this.keyframes.get(i - 1).postOrPre(), variables)
                                : start;
                        float[] after = i + 2 < this.keyframes.size()
                                ? vector(this.keyframes.get(i + 2).preOrPost(), variables)
                                : end;
                        return catmull(before, start, end, after, amount);
                    }
                    return lerp(start, end, amount);
                }
            }
            return vector(last.postOrPre(), variables);
        }

        private static float[] vector(JsonElement element, Map<String, Double> variables) {
            float[] result = new float[]{0.0F, 0.0F, 0.0F};
            if (element == null || !element.isJsonArray()) {
                return result;
            }
            JsonArray array = element.getAsJsonArray();
            for (int i = 0; i < Math.min(3, array.size()); i++) {
                JsonElement component = array.get(i);
                result[i] = component.isJsonPrimitive() && component.getAsJsonPrimitive().isNumber()
                        ? component.getAsFloat()
                        : (float) new Molang(component.getAsString(), variables).evaluate();
            }
            return result;
        }

        private static float[] lerp(float[] from, float[] to, float amount) {
            return new float[]{
                    Mth.lerp(amount, from[0], to[0]),
                    Mth.lerp(amount, from[1], to[1]),
                    Mth.lerp(amount, from[2], to[2])
            };
        }

        private static float[] catmull(float[] p0, float[] p1, float[] p2, float[] p3, float t) {
            float t2 = t * t;
            float t3 = t2 * t;
            float[] result = new float[3];
            for (int i = 0; i < 3; i++) {
                result[i] = 0.5F * (
                        2.0F * p1[i]
                                + (-p0[i] + p2[i]) * t
                                + (2.0F * p0[i] - 5.0F * p1[i] + 4.0F * p2[i] - p3[i]) * t2
                                + (-p0[i] + 3.0F * p1[i] - 3.0F * p2[i] + p3[i]) * t3
                );
            }
            return result;
        }
    }

    private static final class Keyframe {
        private final float time;
        private final JsonElement pre;
        private final JsonElement post;
        private final String mode;

        private Keyframe(float time, JsonElement pre, JsonElement post, String mode) {
            this.time = time;
            this.pre = pre;
            this.post = post;
            this.mode = mode;
        }

        private static Keyframe read(float time, JsonElement source) {
            if (source.isJsonObject()) {
                JsonObject object = source.getAsJsonObject();
                JsonElement pre = object.get("pre");
                JsonElement post = object.get("post");
                String mode = object.has("lerp_mode") ? object.get("lerp_mode").getAsString() : "linear";
                return new Keyframe(time, pre, post, mode);
            }
            return new Keyframe(time, source, source, "linear");
        }

        private JsonElement preOrPost() {
            return this.pre != null ? this.pre : this.post;
        }

        private JsonElement postOrPre() {
            return this.post != null ? this.post : this.pre;
        }
    }

    private static final class Molang {
        private final String source;
        private final Map<String, Double> variables;
        private int cursor;

        private Molang(String source, Map<String, Double> variables) {
            this.source = source;
            this.variables = variables;
        }

        private double evaluate() {
            try {
                double result = 0.0D;
                for (String rawStatement : this.source.split(";")) {
                    String statement = rawStatement.trim();
                    if (statement.isEmpty()) {
                        continue;
                    }
                    if (statement.startsWith("return ")) {
                        return finite(new Molang(
                                statement.substring("return ".length()),
                                this.variables
                        ).expression());
                    }
                    int assignment = assignmentIndex(statement);
                    if (assignment > 0) {
                        String name = statement.substring(0, assignment).trim()
                                .toLowerCase(java.util.Locale.ROOT);
                        result = new Molang(statement.substring(assignment + 1), this.variables).expression();
                        this.variables.put(name, result);
                    } else {
                        result = new Molang(statement, this.variables).expression();
                    }
                }
                return finite(result);
            } catch (RuntimeException exception) {
                return 0.0D;
            }
        }

        private double expression() {
            this.cursor = 0;
            return conditional();
        }

        private static int assignmentIndex(String statement) {
            for (int i = 0; i < statement.length(); i++) {
                if (statement.charAt(i) != '=') {
                    continue;
                }
                char previous = i > 0 ? statement.charAt(i - 1) : '\0';
                char next = i + 1 < statement.length() ? statement.charAt(i + 1) : '\0';
                if (previous != '=' && previous != '!' && previous != '<' && previous != '>'
                        && next != '=') {
                    return i;
                }
            }
            return -1;
        }

        private static double finite(double value) {
            return Double.isFinite(value) ? value : 0.0D;
        }

        private double conditional() {
            double condition = or();
            if (eat("?")) {
                double whenTrue = conditional();
                eat(":");
                double whenFalse = conditional();
                return truthy(condition) ? whenTrue : whenFalse;
            }
            return condition;
        }

        private double or() {
            double value = and();
            while (eat("||")) {
                double right = and();
                value = truthy(value) || truthy(right) ? 1.0D : 0.0D;
            }
            return value;
        }

        private double and() {
            double value = comparison();
            while (eat("&&")) {
                double right = comparison();
                value = truthy(value) && truthy(right) ? 1.0D : 0.0D;
            }
            return value;
        }

        private double comparison() {
            double value = additive();
            while (true) {
                if (eat("==")) {
                    value = Math.abs(value - additive()) < 0.000001D ? 1.0D : 0.0D;
                } else if (eat("!=")) {
                    value = Math.abs(value - additive()) >= 0.000001D ? 1.0D : 0.0D;
                } else if (eat(">=")) {
                    value = value >= additive() ? 1.0D : 0.0D;
                } else if (eat("<=")) {
                    value = value <= additive() ? 1.0D : 0.0D;
                } else if (eat(">")) {
                    value = value > additive() ? 1.0D : 0.0D;
                } else if (eat("<")) {
                    value = value < additive() ? 1.0D : 0.0D;
                } else {
                    return value;
                }
            }
        }

        private double additive() {
            double value = multiplicative();
            while (true) {
                if (eat("+")) {
                    value += multiplicative();
                } else if (eat("-")) {
                    value -= multiplicative();
                } else {
                    return value;
                }
            }
        }

        private double multiplicative() {
            double value = unary();
            while (true) {
                if (eat("*")) {
                    value *= unary();
                } else if (eat("/")) {
                    double divisor = unary();
                    value = divisor == 0.0D ? 0.0D : value / divisor;
                } else if (eat("%")) {
                    double divisor = unary();
                    value = divisor == 0.0D ? 0.0D : value % divisor;
                } else {
                    return value;
                }
            }
        }

        private double unary() {
            if (eat("!")) {
                return truthy(unary()) ? 0.0D : 1.0D;
            }
            if (eat("-")) {
                return -unary();
            }
            if (eat("+")) {
                return unary();
            }
            return primary();
        }

        private double primary() {
            skipWhitespace();
            if (eat("(")) {
                double value = conditional();
                eat(")");
                return value;
            }
            skipWhitespace();
            if (this.cursor < this.source.length()
                    && (Character.isDigit(this.source.charAt(this.cursor))
                    || this.source.charAt(this.cursor) == '.')) {
                return number();
            }
            String identifier = identifier();
            if (identifier.isEmpty()) {
                return 0.0D;
            }
            if (identifier.equalsIgnoreCase("true")) {
                return 1.0D;
            }
            if (identifier.equalsIgnoreCase("false")) {
                return 0.0D;
            }
            if (eat("(")) {
                List<Double> arguments = new ArrayList<>();
                if (!eat(")")) {
                    do {
                        arguments.add(conditional());
                    } while (eat(","));
                    eat(")");
                }
                return function(identifier, arguments);
            }
            return this.variables.getOrDefault(identifier.toLowerCase(java.util.Locale.ROOT), 0.0D);
        }

        private double number() {
            skipWhitespace();
            int start = this.cursor;
            while (this.cursor < this.source.length()) {
                char c = this.source.charAt(this.cursor);
                if (Character.isDigit(c) || c == '.' || c == 'e' || c == 'E') {
                    this.cursor++;
                } else if ((c == '+' || c == '-') && this.cursor > start
                        && (this.source.charAt(this.cursor - 1) == 'e'
                        || this.source.charAt(this.cursor - 1) == 'E')) {
                    this.cursor++;
                } else {
                    break;
                }
            }
            return Double.parseDouble(this.source.substring(start, this.cursor));
        }

        private String identifier() {
            skipWhitespace();
            int start = this.cursor;
            while (this.cursor < this.source.length()) {
                char c = this.source.charAt(this.cursor);
                if (Character.isLetterOrDigit(c) || c == '_' || c == '.' || c == ':') {
                    this.cursor++;
                } else {
                    break;
                }
            }
            return this.source.substring(start, this.cursor);
        }

        private double function(String name, List<Double> args) {
            String function = name.toLowerCase(java.util.Locale.ROOT);
            if (function.startsWith("math.")) {
                function = function.substring(5);
            }
            double a = args.size() > 0 ? args.get(0) : 0.0D;
            double b = args.size() > 1 ? args.get(1) : 0.0D;
            double c = args.size() > 2 ? args.get(2) : 0.0D;
            return switch (function) {
                case "sin" -> Math.sin(Math.toRadians(a));
                case "cos" -> Math.cos(Math.toRadians(a));
                case "tan" -> Math.tan(Math.toRadians(a));
                case "abs" -> Math.abs(a);
                case "floor" -> Math.floor(a);
                case "ceil" -> Math.ceil(a);
                case "round" -> Math.floor(a + 0.5D);
                case "sqrt" -> Math.sqrt(Math.max(0.0D, a));
                case "min" -> Math.min(a, b);
                case "max" -> Math.max(a, b);
                case "clamp" -> Math.max(b, Math.min(c, a));
                case "lerp" -> a + (b - a) * c;
                case "pow" -> Math.pow(a, b);
                case "atan2" -> Math.toDegrees(Math.atan2(a, b));
                case "exp" -> Math.exp(a);
                default -> 0.0D;
            };
        }

        private boolean eat(String token) {
            skipWhitespace();
            if (this.source.startsWith(token, this.cursor)) {
                this.cursor += token.length();
                return true;
            }
            return false;
        }

        private void skipWhitespace() {
            while (this.cursor < this.source.length()
                    && Character.isWhitespace(this.source.charAt(this.cursor))) {
                this.cursor++;
            }
        }

        private static boolean truthy(double value) {
            return Math.abs(value) > 0.000001D;
        }
    }
}