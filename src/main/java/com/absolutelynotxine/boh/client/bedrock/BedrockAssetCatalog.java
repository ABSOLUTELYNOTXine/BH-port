package com.absolutelynotxine.boh.client.bedrock;

import com.absolutelynotxine.boh.BeastsOfTheHorizon;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.server.packs.resources.Resource;

import java.io.Reader;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class BedrockAssetCatalog {
    private static final ResourceLocation INDEX_LOCATION =
            ResourceLocation.fromNamespaceAndPath(BeastsOfTheHorizon.MOD_ID, "bedrock/asset_index.json");
    private static final String ANIMATION_LOCATION = "animations/entity/source.animation.json";
    private static volatile Index cachedIndex;

    private static final Map<String, List<String>> IDENTIFIER_ALIASES = Map.ofEntries(
            Map.entry("crab", List.of("crab", "horseshoe_crab")),
            Map.entry("dunkleosteus", List.of("dunkleosteus", "dunkleo")),
            Map.entry("gallimimus", List.of("gallimimus", "galli")),
            Map.entry("lambeosaurus", List.of("lambeosaurus", "lambeo")),
            Map.entry("microraptor", List.of("microraptor", "micro")),
            Map.entry("hutaraptor", List.of("hutaraptor", "raptor")),
            Map.entry("stenonichus", List.of("stenonichus", "steno")),
            Map.entry("thylacine", List.of("thylacine", "thyla")),
            Map.entry("ara", List.of("ara_erythrocephala", "ara")),
            Map.entry("huehuecanauhtlus", List.of("huehuecanauhtlus", "huehue")),
            Map.entry("diplocaulus", List.of("diplocaulus", "diplo")),
            Map.entry("pleciosaurus", List.of("pleciosaurus", "plesiosaurus", "pleciosaurio")),
            Map.entry("sabertooth_salmon", List.of("sabertooth_salmon", "saber")),
            Map.entry("palaeoniscum", List.of("palaeoniscum", "palaeo"))
    );

    private BedrockAssetCatalog() {
    }

    public static ResourceLocation model(String species, Entity entity) {
        JsonObject description = entityDescription(species);
        JsonObject geometries = objectOrEmpty(description, "geometry");
        String geometryId = null;

        if (isBaby(entity) && geometries.has("baby")) {
            geometryId = stringValue(geometries.get("baby"));
        }
        if (geometryId == null && geometries.has("adult")) {
            geometryId = stringValue(geometries.get("adult"));
        }
        if (geometryId == null && geometries.has("default")) {
            geometryId = stringValue(geometries.get("default"));
        }
        if (geometryId == null && geometries.size() > 0) {
            geometryId = stringValue(geometries.entrySet().iterator().next().getValue());
        }
        if (geometryId == null) {
            throw new IllegalStateException("No Bedrock geometry is registered for " + species);
        }

        JsonObject geometryIndex = index().root.getAsJsonObject("geometries");
        if (geometryIndex == null || !geometryIndex.has(geometryId)) {
            throw new IllegalStateException("Missing imported Bedrock geometry " + geometryId + " for " + species);
        }
        return ResourceLocation.fromNamespaceAndPath(
                BeastsOfTheHorizon.MOD_ID,
                stringValue(geometryIndex.get(geometryId))
        );
    }

    public static ResourceLocation texture(String species, Entity entity) {
        JsonObject textures = objectOrEmpty(entityDescription(species), "textures");
        boolean baby = isBaby(entity);
        List<Map.Entry<String, JsonElement>> candidates = new ArrayList<>();
        List<Map.Entry<String, JsonElement>> adultCandidates = new ArrayList<>();

        for (Map.Entry<String, JsonElement> entry : textures.entrySet()) {
            String key = entry.getKey().toLowerCase(Locale.ROOT);
            if (isAuxiliaryTexture(key)) {
                continue;
            }
            boolean isBabyTexture = key.contains("baby");
            if (isBabyTexture) {
                if (baby) {
                    candidates.add(entry);
                }
            } else {
                adultCandidates.add(entry);
            }
        }

        if (candidates.isEmpty()) {
            candidates = adultCandidates;
        }
        if (candidates.isEmpty()) {
            throw new IllegalStateException("No original Bedrock texture is registered for " + species);
        }

        int variant = readVariant(entity);
        Map.Entry<String, JsonElement> selected = candidates.get(Math.floorMod(variant, candidates.size()));
        String path = stringValue(selected.getValue());
        if (!path.endsWith(".png")) {
            path += ".png";
        }
        return ResourceLocation.fromNamespaceAndPath(BeastsOfTheHorizon.MOD_ID, path);
    }

    public static String animation(String species, String... aliases) {
        JsonObject animations = objectOrEmpty(entityDescription(species), "animations");
        for (String alias : aliases) {
            if (animations.has(alias)) {
                return stringValue(animations.get(alias));
            }
        }
        return null;
    }

    public static ResourceLocation animationResource() {
        return ResourceLocation.fromNamespaceAndPath(BeastsOfTheHorizon.MOD_ID, ANIMATION_LOCATION);
    }

    private static JsonObject entityDescription(String species) {
        String key = normalize(species);
        JsonObject result = index().entities.get(key);
        if (result == null) {
            throw new IllegalStateException("No original Bedrock client-entity definition found for " + species);
        }
        return result;
    }

    private static Index index() {
        Index result = cachedIndex;
        if (result != null) {
            return result;
        }

        synchronized (BedrockAssetCatalog.class) {
            if (cachedIndex != null) {
                return cachedIndex;
            }

            try {
                Resource resource = Minecraft.getInstance().getResourceManager()
                        .getResource(INDEX_LOCATION)
                        .orElseThrow(() -> new IllegalStateException("Missing generated Bedrock asset index " + INDEX_LOCATION));
                try (Reader reader = resource.openAsReader()) {
                    JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                    JsonArray sourceEntities = root.getAsJsonArray("entities");
                    Map<String, JsonObject> entities = new LinkedHashMap<>();

                    for (JsonElement element : sourceEntities) {
                        JsonObject source = element.getAsJsonObject();
                        String identifier = source.get("identifier").getAsString();
                        String identifierPath = identifier.substring(identifier.indexOf(':') + 1);
                        entities.put(normalize(identifierPath), source);
                    }

                    cachedIndex = new Index(root, entities);
                    return cachedIndex;
                }
            } catch (Exception exception) {
                throw new IllegalStateException("Unable to load original Bedrock resource-pack index", exception);
            }
        }
    }

    private static JsonObject objectOrEmpty(JsonObject parent, String key) {
        JsonElement element = parent.get(key);
        return element != null && element.isJsonObject() ? element.getAsJsonObject() : new JsonObject();
    }

    private static String stringValue(JsonElement element) {
        return element == null || element.isJsonNull() ? null : element.getAsString();
    }

    private static boolean isBaby(Entity entity) {
        return entity instanceof LivingEntity living && living.isBaby();
    }

    private static boolean isAuxiliaryTexture(String key) {
        return key.contains("glow")
                || key.contains("saddle")
                || key.contains("armor")
                || key.contains("helmet")
                || key.contains("empty")
                || key.contains("egg")
                || key.contains("harpoon");
    }

    private static int readVariant(Entity entity) {
        for (String methodName : List.of("getVariant", "getColorVariant", "getMarkVariant")) {
            try {
                Method method = entity.getClass().getMethod(methodName);
                Object value = method.invoke(entity);
                if (value instanceof Number number) {
                    return number.intValue();
                }
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return 0;
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static final class Index {
        private final JsonObject root;
        private final Map<String, JsonObject> entities;

        private Index(JsonObject root, Map<String, JsonObject> entities) {
            this.root = root;
            this.entities = new LinkedHashMap<>();
            for (Map.Entry<String, JsonObject> entry : entities.entrySet()) {
                this.entities.put(entry.getKey(), entry.getValue());
            }
        }
    }

    static {
        Map<String, List<String>> aliases = IDENTIFIER_ALIASES;
        for (Map.Entry<String, List<String>> entry : aliases.entrySet()) {
            String[] values = entry.getValue().toArray(String[]::new);
            if (values.length == 0) {
                throw new IllegalStateException("Empty Bedrock identifier alias list for " + entry.getKey());
            }
        }
    }

    private static JsonObject findEntityDefinition(String species) {
        String normalizedSpecies = normalize(species);
        List<String> aliases = IDENTIFIER_ALIASES.getOrDefault(species, List.of(species));
        for (String alias : aliases) {
            JsonObject definition = index().entities.get(normalize(alias));
            if (definition != null) {
                return definition;
            }
        }
        JsonObject direct = index().entities.get(normalizedSpecies);
        if (direct != null) {
            return direct;
        }
        throw new IllegalStateException("No original Bedrock client-entity definition found for " + species);
    }
}
