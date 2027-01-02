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
import net.minecraft.server.packs.resources.Resource;
import java.io.Reader;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.concurrent.ConcurrentHashMap;

public final class BedrockAssetCatalog {
    private static final ResourceLocation INDEX_LOCATION =
            ResourceLocation.fromNamespaceAndPath(BeastsOfTheHorizon.MOD_ID, "bedrock/asset_index.json");
    private static final String ANIMATION_LOCATION = "animations/entity/source.animation.json";
    private static volatile Index cachedIndex;
    private static final Map<String, Set<String>> SCRIPT_ASSIGNED_VARIABLES = new ConcurrentHashMap<>();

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

    public record TexturePass(ResourceLocation texture, boolean emissive, boolean hideUnlistedBones,
                              Set<String> visibleBones, Set<String> hiddenBones) {
        public TexturePass {
            visibleBones = Set.copyOf(visibleBones);
            hiddenBones = Set.copyOf(hiddenBones);
        }
    }

    private record Visibility(boolean hideUnlistedBones, Set<String> visibleBones, Set<String> hiddenBones) {
        private static final Visibility NONE = new Visibility(false, Set.of(), Set.of());
    }

    public static ResourceLocation model(String species, Entity entity) {
        JsonObject geometries = objectOrEmpty(entityDescription(species), "geometry");
        String geometryId = isBaby(entity) ? stringValue(geometries.get("baby")) : null;
        if (geometryId == null) geometryId = stringValue(geometries.get("adult"));
        if (geometryId == null) geometryId = stringValue(geometries.get("default"));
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
        return ResourceLocation.fromNamespaceAndPath(BeastsOfTheHorizon.MOD_ID, stringValue(geometryIndex.get(geometryId)));
    }

    public static ResourceLocation texture(String species, Entity entity) {
        TexturePass pass = primaryTexturePass(species, entity);
        if (pass == null) throw new IllegalStateException("No original Bedrock texture could be resolved for " + species);
        return pass.texture();
    }

    public static TexturePass primaryTexturePass(String species, Entity entity) {
        List<TexturePass> passes = resolveTexturePasses(species, entity);
        return passes.isEmpty() ? null : passes.get(0);
    }

    public static List<TexturePass> additionalTextures(String species, Entity entity) {
        List<TexturePass> passes = resolveTexturePasses(species, entity);
        return passes.size() <= 1 ? List.of() : List.copyOf(passes.subList(1, passes.size()));
    }

    public static boolean primaryTextureIsEmissive(String species, Entity entity) {
        TexturePass pass = primaryTexturePass(species, entity);
        return pass != null && pass.emissive();
    }

    private static List<TexturePass> resolveTexturePasses(String species, Entity entity) {
        JsonObject description = entityDescription(species);
        JsonObject textures = objectOrEmpty(description, "textures");
        JsonArray controllerIds = description.getAsJsonArray("render_controllers");
        List<TexturePass> passes = new ArrayList<>();

        if (controllerIds != null) {
            for (JsonElement idElement : controllerIds) {
                JsonObject controller = index().renderControllers.getAsJsonObject(idElement.getAsString());
                if (controller == null) continue;
                Visibility visibility = resolveVisibility(controller, entity);
                JsonArray expressions = controller.getAsJsonArray("textures");
                if (expressions == null) continue;

                for (JsonElement expression : expressions) {
                    String key = resolveTextureExpression(expression.getAsString(), controller, entity);
                    if (key == null || key.equalsIgnoreCase("empty")) continue;
                    JsonElement textureElement = textures.get(key);
                    if (textureElement == null || textureElement.isJsonNull()) continue;
                    String path = stringValue(textureElement);
                    if (path == null || path.isBlank()) continue;
                    if (!path.endsWith(".png")) path += ".png";

                    boolean emissive = species.equals("anurognathus")
                            && !flag(entity, "isSleeping")
                            && (key.toLowerCase(Locale.ROOT).startsWith("g")
                            || path.toLowerCase(Locale.ROOT).contains("glow"));
                    if (visibility.hideUnlistedBones() && visibility.visibleBones().isEmpty()) continue;

                    passes.add(new TexturePass(
                            ResourceLocation.fromNamespaceAndPath(BeastsOfTheHorizon.MOD_ID, path),
                            emissive,
                            visibility.hideUnlistedBones(),
                            visibility.visibleBones(),
                            visibility.hiddenBones()
                    ));
                }
            }
        }
        return passes.isEmpty() ? fallbackTexturePasses(entity, textures) : passes;
    }

    private static Visibility resolveVisibility(JsonObject controller, Entity entity) {
        JsonArray rules = controller.getAsJsonArray("part_visibility");
        if (rules == null) return Visibility.NONE;
        boolean hideUnlisted = false;
        Set<String> visible = new LinkedHashSet<>();
        Set<String> hidden = new LinkedHashSet<>();
        for (JsonElement ruleElement : rules) {
            if (!ruleElement.isJsonObject()) continue;
            for (Map.Entry<String, JsonElement> entry : ruleElement.getAsJsonObject().entrySet()) {
                boolean show = evaluateCondition(stringValue(entry.getValue()), entity);
                String bone = entry.getKey();
                if (bone.equals("*")) {
                    hideUnlisted = !show;
                } else if (show) {
                    visible.add(bone);
                    hidden.remove(bone);
                } else {
                    hidden.add(bone);
                    visible.remove(bone);
                }
            }
        }
        return new Visibility(hideUnlisted, visible, hidden);
    }

    private static String resolveTextureExpression(String expression, JsonObject controller, Entity entity) {
        String value = stripOuterParentheses(expression.trim());
        int question = findTopLevel(value, "?");
        if (question >= 0) {
            int colon = findTernaryColon(value, question);
            if (colon > question) {
                boolean chooseTrue = evaluateCondition(value.substring(0, question), entity);
                return resolveTextureExpression(
                        chooseTrue ? value.substring(question + 1, colon) : value.substring(colon + 1),
                        controller,
                        entity
                );
            }
        }
        if (value.startsWith("Texture.")) return value.substring("Texture.".length());
        if (!value.startsWith("Array.")) return null;

        int bracket = value.indexOf('[');
        int close = value.lastIndexOf(']');
        if (bracket < 0 || close <= bracket) return null;
        String arrayName = value.substring(0, bracket).trim();
        String indexExpression = value.substring(bracket + 1, close).trim();
        JsonObject arrays = objectOrEmpty(objectOrEmpty(controller, "arrays"), "textures");
        JsonArray array = arrays.getAsJsonArray(arrayName);
        if (array == null || array.size() == 0) return null;
        int selected = Math.floorMod(evaluateInteger(indexExpression, entity), array.size());
        return resolveTextureExpression(array.get(selected).getAsString(), controller, entity);
    }

    private static boolean evaluateCondition(String expression, Entity entity) {
        String value = stripOuterParentheses(expression == null ? "" : expression.trim());
        int split = findTopLevel(value, "||");
        if (split >= 0) {
            return evaluateCondition(value.substring(0, split), entity)
                    || evaluateCondition(value.substring(split + 2), entity);
        }
        split = findTopLevel(value, "&&");
        if (split >= 0) {
            return evaluateCondition(value.substring(0, split), entity)
                    && evaluateCondition(value.substring(split + 2), entity);
        }
        if (value.startsWith("!")) return !evaluateCondition(value.substring(1), entity);
        split = findTopLevel(value, "!=");
        if (split >= 0) {
            return evaluateInteger(value.substring(0, split), entity)
                    != evaluateInteger(value.substring(split + 2), entity);
        }
        split = findTopLevel(value, "==");
        if (split >= 0) {
            return evaluateInteger(value.substring(0, split), entity)
                    == evaluateInteger(value.substring(split + 2), entity);
        }

        String normalized = value.toLowerCase(Locale.ROOT);
        if (normalized.equals("true")) return true;
        if (normalized.equals("false")) return false;
        if (normalized.equals("query.is_baby") || normalized.equals("q.is_baby")) return isBaby(entity);
        if (normalized.equals("query.is_saddled") || normalized.equals("q.is_saddled")) return flag(entity, "isSaddled");
        if (normalized.equals("query.is_on_ground") || normalized.equals("q.is_on_ground")) return entity.onGround();
        if (normalized.equals("query.is_in_water") || normalized.equals("q.is_in_water")) return entity.isInWater();
        String property = propertyName(value);
        if ("boh:anuro_sleeping".equals(property)) return flag(entity, "isSleeping");
        if ("both:ara_armor".equals(property)) return evaluateInteger(value, entity) > 0;
        return evaluateInteger(value, entity) != 0;
    }

    private static int evaluateInteger(String expression, Entity entity) {
        String value = stripOuterParentheses(expression.trim());
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
        }
        String normalized = value.toLowerCase(Locale.ROOT);
        if (normalized.equals("query.variant") || normalized.equals("q.variant")) return readVariant(entity);
        if (normalized.equals("query.mark_variant") || normalized.equals("q.mark_variant")) {
            return readInteger(entity, "getMarkVariant");
        }
        if (normalized.equals("v.th_base")) return readInteger(entity, "getBedrockBaseVariant");
        if (normalized.equals("v.th_eyes")) return readInteger(entity, "getBedrockEyeVariant");
        if (normalized.equals("v.th_fins")) return readInteger(entity, "getBedrockFinVariant");
        if (normalized.equals("v.th_tail")) return readInteger(entity, "getBedrockTailVariant");
        String property = propertyName(value);
        if ("both:ara_armor".equals(property)) return readInteger(entity, "getArmorLevel");
        if ("boh:anuro_sleeping".equals(property)) return flag(entity, "isSleeping") ? 1 : 0;
        return 0;
    }

    private static String propertyName(String expression) {
        int open = expression.indexOf('(');
        int close = expression.lastIndexOf(')');
        if (open < 0 || close <= open) return "";
        String value = expression.substring(open + 1, close).trim();
        if ((value.startsWith("'") && value.endsWith("'")) || (value.startsWith("\"") && value.endsWith("\""))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private static int findTopLevel(String expression, String token) {
        int depth = 0;
        char quote = 0;
        for (int i = 0; i <= expression.length() - token.length(); i++) {
            char current = expression.charAt(i);
            if (quote != 0) {
                if (current == quote && (i == 0 || expression.charAt(i - 1) != '\\')) quote = 0;
                continue;
            }
            if (current == '\'' || current == '"') {
                quote = current;
                continue;
            }
            if (current == '(' || current == '[') {
                depth++;
                continue;
            }
            if (current == ')' || current == ']') {
                depth--;
                continue;
            }
            if (depth == 0 && expression.startsWith(token, i)) return i;
        }
        return -1;
    }

    private static int findTernaryColon(String expression, int question) {
        int depth = 0;
        int nested = 0;
        char quote = 0;
        for (int i = question + 1; i < expression.length(); i++) {
            char current = expression.charAt(i);
            if (quote != 0) {
                if (current == quote && expression.charAt(i - 1) != '\\') quote = 0;
                continue;
            }
            if (current == '\'' || current == '"') {
                quote = current;
                continue;
            }
            if (current == '(' || current == '[') {
                depth++;
                continue;
            }
            if (current == ')' || current == ']') {
                depth--;
                continue;
            }
            if (depth == 0 && current == '?') nested++;
            else if (depth == 0 && current == ':') {
                if (nested == 0) return i;
                nested--;
            }
        }
        return -1;
    }

    private static String stripOuterParentheses(String expression) {
        String value = expression.trim();
        while (value.startsWith("(") && value.endsWith(")")) {
            int depth = 0;
            boolean wrapsEverything = true;
            for (int i = 0; i < value.length(); i++) {
                char current = value.charAt(i);
                if (current == '(') depth++;
                else if (current == ')') {
                    depth--;
                    if (depth == 0 && i < value.length() - 1) {
                        wrapsEverything = false;
                        break;
                    }
                }
            }
            if (!wrapsEverything) break;
            value = value.substring(1, value.length() - 1).trim();
        }
        return value;
    }

    private static List<TexturePass> fallbackTexturePasses(Entity entity, JsonObject textures) {
        boolean baby = isBaby(entity);
        List<Map.Entry<String, JsonElement>> babyTextures = new ArrayList<>();
        List<Map.Entry<String, JsonElement>> adultTextures = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : textures.entrySet()) {
            String key = entry.getKey().toLowerCase(Locale.ROOT);
            if (isAuxiliaryTexture(key)) continue;
            if (key.contains("baby")) {
                if (baby) babyTextures.add(entry);
            } else {
                adultTextures.add(entry);
            }
        }
        List<Map.Entry<String, JsonElement>> candidates = babyTextures.isEmpty() ? adultTextures : babyTextures;
        if (candidates.isEmpty()) return List.of();
        Map.Entry<String, JsonElement> selected = candidates.get(Math.floorMod(readVariant(entity), candidates.size()));
        String path = stringValue(selected.getValue());
        if (path == null || path.isBlank()) return List.of();
        if (!path.endsWith(".png")) path += ".png";
        return List.of(new TexturePass(
                ResourceLocation.fromNamespaceAndPath(BeastsOfTheHorizon.MOD_ID, path),
                false, false, Set.of(), Set.of()
        ));
    }

    private static boolean isAuxiliaryTexture(String key) {
        return key.contains("glow") || key.contains("saddle") || key.contains("armor")
                || key.contains("helmet") || key.contains("empty") || key.contains("egg")
                || key.contains("harpoon");
    }

    private static int readVariant(Entity entity) {
        return readInteger(entity, "getVariant", "getColorVariant", "getMarkVariant", "getBedrockSkinVariant");
    }

    private static int readInteger(Entity entity, String... names) {
        for (String name : names) {
            try {
                Method method = entity.getClass().getMethod(name);
                Object value = method.invoke(entity);
                if (value instanceof Number number) return number.intValue();
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return 0;
    }

    private static boolean flag(Entity entity, String... names) {
        for (String name : names) {
            try {
                Method method = entity.getClass().getMethod(name);
                if (Boolean.TRUE.equals(method.invoke(entity))) return true;
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return false;
    }

    public static String animation(String species, String... aliases) {
        JsonObject animations = objectOrEmpty(entityDescription(species), "animations");
        for (String alias : aliases) {
            if (animations.has(alias)) return stringValue(animations.get(alias));
        }
        return null;
    }

    public static Map<String, JsonObject> animationControllers(String species) {
        JsonObject aliases = objectOrEmpty(entityDescription(species), "animations");
        Map<String, JsonObject> result = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : aliases.entrySet()) {
            String resourceId = stringValue(entry.getValue());
            if (resourceId == null || !resourceId.startsWith("controller.")) continue;
            JsonObject definition = index().animationControllers.getAsJsonObject(resourceId);
            if (definition != null) result.put(entry.getKey(), definition);
        }
        return result;
    }

    public static int animationTrackCount(JsonObject controller) {
        JsonObject states = objectOrEmpty(controller, "states");
        int count = 0;
        for (Map.Entry<String, JsonElement> entry : states.entrySet()) {
            if (!entry.getValue().isJsonObject()) continue;
            JsonArray animations = entry.getValue().getAsJsonObject().getAsJsonArray("animations");
            if (animations != null) count = Math.max(count, animations.size());
        }
        return Math.max(1, count);
    }

    public static String animationId(String species, String alias) {
        String resource = animation(species, alias);
        return resource != null && resource.startsWith("animation.") ? resource : null;
    }

    public static int animationLoopMode(String species, String alias) {
        String id = animationId(species, alias);
        if (id == null) return 0;
        JsonObject definition = index().animations.getAsJsonObject(id);
        if (definition == null || !definition.has("loop")) return 0;
        JsonElement loop = definition.get("loop");
        if (loop.isJsonPrimitive() && loop.getAsJsonPrimitive().isBoolean()) {
            return loop.getAsBoolean() ? 1 : 0;
        }
        return "hold_on_last_frame".equals(stringValue(loop)) ? 2 : 0;
    }

    public static double animationLength(String species, String alias) {
        String id = animationId(species, alias);
        if (id == null) return 0.0D;
        JsonObject definition = index().animations.getAsJsonObject(id);
        return definition != null && definition.has("animation_length")
                ? definition.get("animation_length").getAsDouble()
                : 0.0D;
    }

    public static ResourceLocation animationResource() {
        return ResourceLocation.fromNamespaceAndPath(BeastsOfTheHorizon.MOD_ID, ANIMATION_LOCATION);
    }

    public static List<String> sourceScripts(String species, String scriptName) {
        JsonObject scripts = objectOrEmpty(entityDescription(species), "scripts");
        JsonElement element = scripts.get(scriptName);
        if (element == null || element.isJsonNull()) return List.of();
        if (element.isJsonPrimitive()) return List.of(element.getAsString());

        if (element.isJsonArray()) {
            List<String> result = new ArrayList<>();
            for (JsonElement entry : element.getAsJsonArray()) {
                if (entry != null && entry.isJsonPrimitive()) {
                    result.add(entry.getAsString());
                }
            }
            return List.copyOf(result);
        }
        return List.of();
    }

    public static Set<String> molangVariableNames() {
        return index().molangVariables;
    }

    public static boolean sourceScriptAssigns(String species, String variableName) {
        Set<String> assigned = SCRIPT_ASSIGNED_VARIABLES.computeIfAbsent(species, key -> {
            Set<String> names = new LinkedHashSet<>();
            Pattern assignment = Pattern.compile("(?:variable|v)\\.([a-zA-Z_][a-zA-Z0-9_]*)\\s*=");
            for (String scriptName : List.of("initialize", "pre_animation")) {
                for (String source : sourceScripts(key, scriptName)) {
                    Matcher matcher = assignment.matcher(source);
                    while (matcher.find()) {
                        names.add(matcher.group(1).toLowerCase(Locale.ROOT));
                    }
                }
            }
            return Set.copyOf(names);
        });
        return assigned.contains(variableName.toLowerCase(Locale.ROOT));
    }

    private static JsonObject entityDescription(String species) {
        return findEntityDefinition(species);
    }

    private static Index index() {
        Index result = cachedIndex;
        if (result != null) return result;
        synchronized (BedrockAssetCatalog.class) {
            if (cachedIndex != null) return cachedIndex;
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
                        String path = identifier.substring(identifier.indexOf(':') + 1);
                        entities.put(normalize(path), source);
                    }
                    ResourceLocation animationLocation = animationResource();
                    Resource animationJson = Minecraft.getInstance().getResourceManager()
                            .getResource(animationLocation)
                            .orElseThrow(() -> new IllegalStateException("Missing merged Bedrock animations " + animationLocation));
                    JsonObject animations;
                    try (Reader animationReader = animationJson.openAsReader()) {
                        animations = objectOrEmpty(
                                JsonParser.parseReader(animationReader).getAsJsonObject(),
                                "animations"
                        );
                    }
                    cachedIndex = new Index(root, entities, animations);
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

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    private static JsonObject findEntityDefinition(String species) {
        List<String> aliases = IDENTIFIER_ALIASES.getOrDefault(species, List.of(species));
        for (String alias : aliases) {
            JsonObject source = index().entities.get(normalize(alias));
            if (source != null) return source;
        }
        JsonObject direct = index().entities.get(normalize(species));
        if (direct != null) return direct;
        throw new IllegalStateException("No original Bedrock client-entity definition found for " + species);
    }

    private static void collectMolangVariables(JsonElement element, Set<String> names) {
        if (element == null || element.isJsonNull()) return;
        if (element.isJsonPrimitive()) {
            if (!element.getAsJsonPrimitive().isString()) return;
            Matcher matcher = Pattern.compile("(?:variable|v)\\.([a-zA-Z_][a-zA-Z0-9_]*)")
                    .matcher(element.getAsString());
            while (matcher.find()) {
                names.add(matcher.group(1).toLowerCase(Locale.ROOT));
            }
            return;
        }
        if (element.isJsonArray()) {
            for (JsonElement child : element.getAsJsonArray()) {
                collectMolangVariables(child, names);
            }
            return;
        }
        if (element.isJsonObject()) {
            for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject().entrySet()) {
                collectMolangVariables(entry.getValue(), names);
            }
        }
    }

    private static final class Index {
        private final JsonObject root;
        private final JsonObject renderControllers;
        private final JsonObject animationControllers;
        private final JsonObject animations;
        private final Map<String, JsonObject> entities;
        private final Set<String> molangVariables;

        private Index(JsonObject root, Map<String, JsonObject> entities, JsonObject animations) {
            this.root = root;
            this.renderControllers = objectOrEmpty(root, "render_controllers");
            this.animationControllers = objectOrEmpty(root, "animation_controllers");
            this.animations = animations;
            this.entities = new LinkedHashMap<>(entities);

            Set<String> variables = new LinkedHashSet<>();
            collectMolangVariables(root, variables);
            collectMolangVariables(animations, variables);
            collectMolangVariables(this.animationControllers, variables);
            this.molangVariables = Set.copyOf(variables);
        }
    }
}
