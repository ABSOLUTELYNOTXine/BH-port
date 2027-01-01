package com.absolutelynotxine.boh.client.model;

import com.absolutelynotxine.boh.entity.DiplocaulusEntity;
import com.absolutelynotxine.boh.entity.PortedFishEntity;
import com.absolutelynotxine.boh.entity.SabertoothSalmonEntity;
import com.absolutelynotxine.boh.entity.StenonichusEntity;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Mob;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public final class BedrockGeoModel<T extends Mob> extends HierarchicalModel<T> {
    private final String species;
    private final ModelPart adultRoot;
    private final ModelPart babyRoot;
    private final BedrockAnimationPlayer animationPlayer;
    private final Map<UUID, RestAnimationState> diplocaulusRestStates = new HashMap<>();
    private ModelPart activeRoot;

    public BedrockGeoModel(String species, ModelPart adultRoot, ModelPart babyRoot) {
        this.species = species;
        this.adultRoot = adultRoot;
        this.babyRoot = babyRoot;
        this.adultRoot.y = 24.0F;
        if (this.babyRoot != null) {
            this.babyRoot.y = 24.0F;
        }
        this.activeRoot = adultRoot;
        this.animationPlayer = new BedrockAnimationPlayer(species);
    }

    public static ModelLayerLocation layerLocation(String species, boolean baby) {
        String layer = "bedrock/" + species + (baby ? "_baby" : "_adult");
        return new ModelLayerLocation(
                ResourceLocation.fromNamespaceAndPath("boh", layer),
                "main"
        );
    }

    public static boolean hasBabyGeometry(String species) {
        return species.equals("stenonichus") || species.equals("sabertooth_salmon");
    }

    public static LayerDefinition createLayer(String species, boolean baby) {
        String file = geometryFile(species, baby);
        JsonObject document = readJson("/assets/boh/bedrock/geo/" + file);
        JsonArray geometries = document.getAsJsonArray("minecraft:geometry");
        if (geometries == null || geometries.size() == 0) {
            throw new IllegalStateException("No Bedrock geometry in " + file);
        }

        JsonObject geometry = geometries.get(0).getAsJsonObject();
        JsonObject description = geometry.getAsJsonObject("description");
        int textureWidth = description.get("texture_width").getAsInt();
        int textureHeight = description.get("texture_height").getAsInt();
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition modelRoot = mesh.getRoot();
        Map<String, PartDefinition> bones = new LinkedHashMap<>();
        Map<String, float[]> bonePivots = new LinkedHashMap<>();

        JsonArray sourceBones = geometry.getAsJsonArray("bones");
        for (JsonElement element : sourceBones) {
            JsonObject bone = element.getAsJsonObject();
            String name = bone.get("name").getAsString();
            float[] pivot = vector(bone.get("pivot"), new float[]{0.0F, 0.0F, 0.0F});
            float[] rotation = vector(bone.get("rotation"), new float[]{0.0F, 0.0F, 0.0F});
            String parentName = bone.has("parent") ? bone.get("parent").getAsString() : null;
            PartDefinition parent = parentName == null ? modelRoot : bones.get(parentName);
            float[] parentPivot = parentName == null
                    ? new float[]{0.0F, 0.0F, 0.0F}
                    : bonePivots.get(parentName);
            if (parent == null || parentPivot == null) {
                throw new IllegalStateException("Missing parent for Bedrock bone " + name + " in " + file);
            }

            PartDefinition part = parent.addOrReplaceChild(
                    name,
                    CubeListBuilder.create(),
                    PartPose.offsetAndRotation(
                            pivot[0] - parentPivot[0],
                            parentPivot[1] - pivot[1],
                            pivot[2] - parentPivot[2],
                            -Mth.DEG_TO_RAD * rotation[0],
                            Mth.DEG_TO_RAD * rotation[1],
                            -Mth.DEG_TO_RAD * rotation[2]
                    )
            );
            bones.put(name, part);
            bonePivots.put(name, pivot);

            JsonArray cubes = bone.has("cubes") ? bone.getAsJsonArray("cubes") : new JsonArray();
            for (int index = 0; index < cubes.size(); index++) {
                JsonObject cube = cubes.get(index).getAsJsonObject();
                float[] origin = vector(cube.get("origin"), new float[]{0.0F, 0.0F, 0.0F});
                float[] size = vector(cube.get("size"), new float[]{0.0F, 0.0F, 0.0F});
                float[] cubePivot = vector(cube.get("pivot"), pivot);
                float[] cubeRotation = vector(cube.get("rotation"), new float[]{0.0F, 0.0F, 0.0F});
                float[] uv = vector(cube.get("uv"), new float[]{0.0F, 0.0F, 0.0F});
                boolean mirrored = cube.has("mirror")
                        ? cube.get("mirror").getAsBoolean()
                        : bone.has("mirror") && bone.get("mirror").getAsBoolean();
                float inflate = cube.has("inflate") ? cube.get("inflate").getAsFloat() : 0.0F;

                CubeListBuilder cubeBuilder = CubeListBuilder.create()
                        .texOffs(Math.round(uv[0]), Math.round(uv[1]))
                        .mirror(mirrored);
                cubeBuilder.addBox(
                        origin[0] - cubePivot[0],
                        cubePivot[1] - origin[1] - size[1],
                        origin[2] - cubePivot[2],
                        size[0],
                        size[1],
                        size[2],
                        new CubeDeformation(inflate)
                );

                part.addOrReplaceChild(
                        "__cube_" + index,
                        cubeBuilder,
                        PartPose.offsetAndRotation(
                                cubePivot[0] - pivot[0],
                                pivot[1] - cubePivot[1],
                                cubePivot[2] - pivot[2],
                                -Mth.DEG_TO_RAD * cubeRotation[0],
                                Mth.DEG_TO_RAD * cubeRotation[1],
                                -Mth.DEG_TO_RAD * cubeRotation[2]
                        )
                );
            }
        }

        return LayerDefinition.create(mesh, textureWidth, textureHeight);
    }

    private static String geometryFile(String species, boolean baby) {
        if (baby) {
            return switch (species) {
                case "stenonichus" -> "baby_stenonichus.geo.json";
                case "sabertooth_salmon" -> "baby_sabertooth_salmon.geo.json";
                default -> throw new IllegalArgumentException("No baby geometry for " + species);
            };
        }
        return switch (species) {
            case "stenonichus" -> "stenonichus.geo.json";
            case "diplocaulus" -> "diplocaulus.geo.json";
            case "sabertooth_salmon" -> "sabertooth_salmon.geo.json";
            default -> throw new IllegalArgumentException("Unknown Bedrock geometry species " + species);
        };
    }

    private static JsonObject readJson(String resource) {
        try (InputStream stream = BedrockGeoModel.class.getResourceAsStream(resource)) {
            if (stream == null) {
                throw new IllegalStateException("Missing bundled Bedrock resource " + resource);
            }
            try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to read bundled Bedrock resource " + resource, exception);
        }
    }

    private static float[] vector(JsonElement element, float[] fallback) {
        if (element == null || !element.isJsonArray()) {
            return fallback.clone();
        }
        JsonArray array = element.getAsJsonArray();
        float[] result = fallback.clone();
        for (int i = 0; i < Math.min(3, array.size()); i++) {
            result[i] = array.get(i).getAsFloat();
        }
        return result;
    }

    @Override
    public ModelPart root() {
        return this.activeRoot;
    }

    @Override
    public void setupAnim(T entity, float limbSwing, float limbSwingAmount,
                          float ageInTicks, float netHeadYaw, float headPitch) {
        boolean baby = this.babyRoot != null && (entity instanceof PortedFishEntity fish
                ? fish.isBaby()
                : entity instanceof AgeableMob ageable && ageable.isBaby());
        this.activeRoot = baby ? this.babyRoot : this.adultRoot;
        float partialTick = ageInTicks - entity.tickCount;
        String clip = this.selectAnimation(entity, baby, limbSwingAmount, partialTick);
        this.animationPlayer.apply(
                this.activeRoot,
                entity,
                clip,
                this.additionalAnimations(entity, baby),
                partialTick
        );
    }

    private String selectAnimation(T entity, boolean baby, float limbSwingAmount, float partialTick) {
        String action;
        if (entity instanceof StenonichusEntity steno) {
            if (steno.isSleeping()) {
                action = "sleep";
            } else if (steno.isOrderedToSit()) {
                action = "sit";
            } else if (entity.isInWater()) {
                action = "swim";
            } else if (!entity.onGround() && entity.getDeltaMovement().y < -0.35D) {
                action = "fall";
            } else if (entity.getTarget() != null || entity.isSprinting()) {
                action = "run";
            } else if (entity.getDeltaMovement().horizontalDistance() * 20.0D > 0.3D
                    || limbSwingAmount > 0.08F) {
                action = "walk";
            } else {
                action = "idle";
            }
        } else if (entity instanceof DiplocaulusEntity diplo) {
            action = this.selectDiplocaulusAction(diplo, limbSwingAmount, partialTick);
        } else if (entity instanceof SabertoothSalmonEntity salmon) {
            if (baby) {
                if (!entity.isInWater() && entity.onGround()) {
                    action = "land";
                } else if (entity.getDeltaMovement().horizontalDistanceSqr() > 0.0001D
                        || Math.abs(entity.getDeltaMovement().y) > 0.01D) {
                    action = "swim";
                } else {
                    action = "idle";
                }
            } else if (salmon.isCharged()) {
                action = "charge";
            } else if (salmon.isChasing() || entity.getTarget() != null) {
                action = "sprint";
            } else if (!entity.isInWater() && entity.onGround()) {
                action = "land";
            } else if (entity.getDeltaMovement().horizontalDistanceSqr() > 0.0001D
                    || Math.abs(entity.getDeltaMovement().y) > 0.01D) {
                action = "swim";
            } else {
                action = "idle";
            }
        } else {
            action = "idle";
        }

        String prefix = baby && this.species.equals("stenonichus")
                ? "animation.stenonichus.baby."
                : baby && this.species.equals("sabertooth_salmon")
                ? "animation.sabertooth_salmon.baby."
                : "animation." + this.species + ".";
        String requested = prefix + action;
        if (this.animationPlayer.hasAnimation(requested)) {
            return requested;
        }
        String idleFallback = baby && this.species.equals("stenonichus")
                ? "animation.stenonichus.baby.idle"
                : baby && this.species.equals("sabertooth_salmon")
                ? "animation.sabertooth_salmon.baby.idle"
                : "animation." + this.species + ".idle";
        return this.animationPlayer.hasAnimation(idleFallback)
                ? idleFallback
                : "animation." + this.species + ".idle";
    }

    private String selectDiplocaulusAction(
            DiplocaulusEntity diplo,
            float limbSwingAmount,
            float partialTick
    ) {
        RestAnimationState state = this.diplocaulusRestStates.computeIfAbsent(
                diplo.getUUID(), ignored -> new RestAnimationState());
        boolean resting = diplo.isResting();

        if (state.resting != resting) {
            state.resting = resting;
            state.transition = resting
                    ? "animation.diplocaulus.rest"
                    : "animation.diplocaulus.wake";
        }

        if (state.transition != null) {
            if (!this.animationPlayer.isAnimationFinished(diplo, state.transition, partialTick)) {
                return state.transition.substring("animation.diplocaulus.".length());
            }
            state.transition = null;
        }

        if (resting) {
            return "resting";
        }
        if (diplo.isInWater()) {
            return diplo.getDeltaMovement().horizontalDistanceSqr() > 0.0001D
                    || Math.abs(diplo.getDeltaMovement().y) > 0.01D ? "swim" : "idle";
        }
        return diplo.getDeltaMovement().horizontalDistanceSqr() > 0.0001D
                || limbSwingAmount > 0.08F ? "walk" : "land";
    }

    private static final class RestAnimationState {
        private boolean resting;
        private String transition;
    }

    private java.util.List<String> additionalAnimations(T entity, boolean baby) {
        java.util.List<String> animations = new java.util.ArrayList<>();
        if (this.species.equals("stenonichus")) {
            if (baby) {
                animations.add("animation.stenonichus.baby.look_at_target");
                if (entity instanceof StenonichusEntity steno && steno.isSleeping()) {
                    animations.add("animation.boh.zzz");
                }
                if (entity instanceof StenonichusEntity steno && steno.isEating()) {
                    animations.add("animation.stenonichus.baby.eat");
                }
                if (entity.getAttackAnim(0.0F) > 0.01F) {
                    animations.add("animation.stenonichus.baby.attack");
                }
            } else {
                animations.add("animation.stenonichus.physics");
                animations.add("animation.stenonichus.look_at_target");
                if (entity instanceof StenonichusEntity steno && steno.isSleeping()) {
                    animations.add("animation.boh.zzz");
                }
                if (entity instanceof StenonichusEntity steno && steno.isEating()) {
                    animations.add("animation.stenonichus.eat");
                }
                if (entity instanceof StenonichusEntity steno && steno.isRoaring()) {
                    animations.add("animation.stenonichus.roar");
                }
                if (entity.getAttackAnim(0.0F) > 0.01F) {
                    animations.add("animation.stenonichus.attack");
                }
            }
        } else if (this.species.equals("diplocaulus")) {
            animations.add("animation.diplocaulus.physics");
            if (entity.isInWater() || !entity.onGround()) {
                animations.add("animation.diplocaulus.swim_at_target");
            }
        } else if (this.species.equals("sabertooth_salmon")) {
            animations.add("animation.sabertooth_salmon.physics");
            if (!entity.onGround()) {
                animations.add("animation.sabertooth_salmon.swim_at_target");
            }
            if (!baby && entity.getAttackAnim(0.0F) > 0.01F) {
                animations.add("animation.sabertooth_salmon.attack");
            }
        }
        return animations;
    }
}