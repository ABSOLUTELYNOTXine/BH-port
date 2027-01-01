package com.absolutelynotxine.boh.client.bedrock;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.JukeboxBlockEntity;

import java.lang.reflect.Method;
import java.util.Locale;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class BedrockMolangEvaluator {
    private static final Map<UUID, DanceCache> DANCE_CACHE = new HashMap<>();

    private BedrockMolangEvaluator() {
    }

    public static boolean evaluate(
            String expression,
            Entity entity,
            double stateTime,
            boolean allAnimationsFinished
    ) {
        return evaluate(expression, entity, stateTime, allAnimationsFinished, false);
    }

    public static boolean evaluate(
            String expression,
            Entity entity,
            double stateTime,
            boolean allAnimationsFinished,
            boolean anyAnimationFinished
    ) {
        Object value = evaluateValue(expression, entity, stateTime, allAnimationsFinished, anyAnimationFinished);
        return truthy(value);
    }

    private static Object evaluateValue(
            String expression,
            Entity entity,
            double stateTime,
            boolean allAnimationsFinished,
            boolean anyAnimationFinished
    ) {
        String value = stripOuterParentheses(expression == null ? "" : expression.trim());
        if (value.isEmpty()) return 0.0D;

        int split = findTopLevel(value, "||");
        if (split >= 0) {
            return truthy(evaluateValue(value.substring(0, split), entity, stateTime, allAnimationsFinished, anyAnimationFinished))
                    || truthy(evaluateValue(value.substring(split + 2), entity, stateTime, allAnimationsFinished, anyAnimationFinished));
        }

        split = findTopLevel(value, "&&");
        if (split >= 0) {
            return truthy(evaluateValue(value.substring(0, split), entity, stateTime, allAnimationsFinished, anyAnimationFinished))
                    && truthy(evaluateValue(value.substring(split + 2), entity, stateTime, allAnimationsFinished, anyAnimationFinished));
        }

        if (value.startsWith("!")) {
            return !truthy(evaluateValue(value.substring(1), entity, stateTime, allAnimationsFinished, anyAnimationFinished));
        }

        split = findTopLevel(value, "??");
        if (split >= 0) {
            Object left = evaluateValue(value.substring(0, split), entity, stateTime, allAnimationsFinished, anyAnimationFinished);
            return left == null ? evaluateValue(value.substring(split + 2), entity, stateTime, allAnimationsFinished, anyAnimationFinished) : left;
        }

        split = findTernary(value);
        if (split >= 0) {
            int colon = findTernaryColon(value, split);
            if (colon > split) {
                boolean condition = truthy(evaluateValue(value.substring(0, split), entity, stateTime, allAnimationsFinished, anyAnimationFinished));
                return evaluateValue(
                        condition ? value.substring(split + 1, colon) : value.substring(colon + 1),
                        entity,
                        stateTime,
                        allAnimationsFinished,
                        anyAnimationFinished
                );
            }
        }

        for (String operator : new String[]{"==", "!=", ">=", "<=", ">", "<"}) {
            split = findTopLevel(value, operator);
            if (split >= 0) {
                Object left = evaluateValue(value.substring(0, split), entity, stateTime, allAnimationsFinished, anyAnimationFinished);
                Object right = evaluateValue(value.substring(split + operator.length()), entity, stateTime, allAnimationsFinished, anyAnimationFinished);
                return compare(left, right, operator);
            }
        }

        for (String operator : new String[]{"+", "-"}) {
            split = findArithmeticOperator(value, operator);
            if (split >= 0) {
                double left = number(evaluateValue(value.substring(0, split), entity, stateTime, allAnimationsFinished, anyAnimationFinished));
                double right = number(evaluateValue(value.substring(split + 1), entity, stateTime, allAnimationsFinished, anyAnimationFinished));
                return operator.equals("+") ? left + right : left - right;
            }
        }

        for (String operator : new String[]{"*", "/"}) {
            split = findTopLevel(value, operator);
            if (split >= 0) {
                double left = number(evaluateValue(value.substring(0, split), entity, stateTime, allAnimationsFinished, anyAnimationFinished));
                double right = number(evaluateValue(value.substring(split + 1), entity, stateTime, allAnimationsFinished, anyAnimationFinished));
                if (operator.equals("/")) return right == 0.0D ? 0.0D : left / right;
                return left * right;
            }
        }

        if ((value.startsWith("'") && value.endsWith("'"))
                || (value.startsWith("\"") && value.endsWith("\""))) {
            return value.substring(1, value.length() - 1);
        }

        if (value.equalsIgnoreCase("true")) return true;
        if (value.equalsIgnoreCase("false")) return false;

        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException ignored) {
        }

        return queryValue(value, entity, stateTime, allAnimationsFinished, anyAnimationFinished);
    }

    private static Object queryValue(
            String expression,
            Entity entity,
            double stateTime,
            boolean allAnimationsFinished,
            boolean anyAnimationFinished
    ) {
        String value = expression.trim().toLowerCase(Locale.ROOT);
        if (value.startsWith("q.property(") || value.startsWith("query.property(")) {
            return propertyValue(propertyName(expression), entity);
        }
        if (value.startsWith("q.has_property(") || value.startsWith("query.has_property(")) {
            return propertyValue(propertyName(expression), entity) != null;
        }
        if (value.equals("q.has_rider") || value.equals("query.has_rider")) {
            return !entity.getPassengers().isEmpty();
        }
        if (value.equals("q.has_target") || value.equals("query.has_target")
                || value.equals("query.has_target")) {
            return entity instanceof Mob mob && mob.getTarget() != null;
        }
        if (value.equals("query.all_animations_finished") || value.equals("q.all_animations_finished")) {
            return allAnimationsFinished;
        }
        if (value.equals("query.any_animation_finished") || value.equals("q.any_animation_finished")) {
            return anyAnimationFinished;
        }
        if (value.equals("q.state_time") || value.equals("query.state_time")) return stateTime;
        if (value.equals("query.ground_speed") || value.equals("q.ground_speed")) {
            return entity.getDeltaMovement().horizontalDistance() * 20.0D;
        }
        if (value.equals("query.modified_move_speed") || value.equals("q.modified_move_speed")) {
            return entity.getDeltaMovement().horizontalDistance();
        }
        if (value.equals("query.vertical_speed") || value.equals("q.vertical_speed")) {
            return entity.getDeltaMovement().y * 20.0D;
        }
        if (value.equals("query.life_time") || value.equals("q.life_time")) {
            return entity.tickCount / 20.0D;
        }
        if (value.equals("query.variant") || value.equals("q.variant")) {
            return readInteger(entity, "getVariant", "getColorVariant", "getBedrockSkinVariant");
        }
        if (value.equals("query.mark_variant") || value.equals("q.mark_variant")) {
            return readInteger(entity, "getMarkVariant", "getVariant", "getBedrockSkinVariant");
        }
        if (value.equals("query.skin_id") || value.equals("q.skin_id")) {
            return readInteger(entity, "getSkinId", "getSkinID", "getVariant", "getBedrockSkinVariant");
        }
        if (value.equals("variable.attack_time") || value.equals("v.attack_time")) {
            return readNumber(entity, "getBedrockAttackTime", "getAttackTime", "getAttackTicks", "getAttackTimer");
        }
        if (value.startsWith("math.random(")) {
            return deterministicRandom(value, entity, stateTime, allAnimationsFinished, anyAnimationFinished);
        }
        if (value.startsWith("math.") && value.endsWith(")")) {
            return evaluateMathFunction(expression, entity, stateTime, allAnimationsFinished, anyAnimationFinished);
        }
        if (value.startsWith("variable.") || value.startsWith("v.")) {
            return variableValue(value, entity);
        }

        return switch (value) {
            case "query.is_baby", "q.is_baby" -> entity instanceof LivingEntity living && living.isBaby();
            case "query.is_on_ground", "q.is_on_ground" -> entity.onGround();
            case "query.is_in_water", "q.is_in_water", "query.is_swimming", "q.is_swimming" -> entity.isInWater();
            case "query.is_moving", "q.is_moving" -> entity.getDeltaMovement().horizontalDistanceSqr() > 0.0001D;
            case "query.is_riding", "q.is_riding" -> entity.isPassenger();
            case "query.is_saddled", "q.is_saddled" -> flag(entity, "isSaddled");
            case "query.is_sitting", "q.is_sitting" ->
                    entity.isPassenger()
                            || entity instanceof TamableAnimal tamable && tamable.isOrderedToSit()
                            || flag(entity, "isSitting");
            case "query.is_sleeping", "q.is_sleeping" ->
                    entity instanceof LivingEntity living && living.isSleeping() || flag(entity, "isSleeping");
            case "query.is_eating", "q.is_eating" -> flag(entity, "isEating");
            case "query.is_charged", "q.is_charged" -> flag(entity, "isCharged");
            case "query.is_stunned", "q.is_stunned" -> flag(entity, "isStunned");
            case "query.is_sheared", "q.is_sheared" -> flag(entity, "isSheared");
            case "query.is_digging", "q.is_digging" -> flag(entity, "isDigging", "isBuried", "isBurrowed");
            case "query.is_avoiding_mobs", "q.is_avoiding_mobs" ->
                    flag(entity, "isAvoidingMobs", "isFleeing");
            case "query.is_delayed_attacking", "q.is_delayed_attacking" -> flag(entity, "isDelayedAttacking");
            case "query.is_resting", "q.is_resting" -> flag(entity, "isResting", "isSleeping", "isHanging");
            case "query.is_wall_climbing", "q.is_wall_climbing" -> flag(entity, "isWallClimbing", "isClimbing", "isAttached");
            case "query.is_grazing", "q.is_grazing" -> flag(entity, "isGrazing");
            case "query.is_stalking", "q.is_stalking" -> flag(entity, "isStalking");
            case "query.is_interested", "q.is_interested" -> flag(entity, "isInterested");
            case "query.is_using_item", "q.is_using_item" ->
                    entity instanceof LivingEntity living && living.isUsingItem();
            case "query.item_remaining_use_duration", "q.item_remaining_use_duration" ->
                    entity instanceof LivingEntity living
                            ? readNumber(entity, "getUseItemRemainingTicks", "getTicksUsingItem") : 0.0D;
            case "query.ticks_since_last_kinetic_weapon_hit", "q.ticks_since_last_kinetic_weapon_hit" ->
                    readNumber(entity, "getTicksSinceLastKineticWeaponHit", "getTicksSinceLastHit");
            case "query.has_target", "q.has_target" -> entity instanceof Mob mob && mob.getTarget() != null;
            case "query.has_rider", "q.has_rider" -> !entity.getPassengers().isEmpty();
            case "query.all_animations_finished", "q.all_animations_finished" -> allAnimationsFinished;
            default -> {
                Object reflected = readValue(entity, queryMethodName(value));
                yield reflected == null ? 0.0D : reflected;
            }
        };
    }

    private static Object propertyValue(String key, Entity entity) {
        return switch (key) {
            case "both:is_missile" -> flag(entity, "isMissile");
            case "both:ara_armor" -> readInteger(entity, "getArmorLevel");
            case "boh:anuro_sleeping" -> flag(entity, "isSleeping");
            case "boh:anuro_hanging" -> flag(entity, "isHanging", "isResting");
            case "boh:anuro_eating", "both:alca_eating" -> flag(entity, "isEating");
            case "both:alca_dive" -> flag(entity, "isDiving") || entity.isInWater();
            case "both:alca_jump" -> flag(entity, "isWaterJumping", "isJumping", "isLeaping");
            case "both:alca_roar" -> flag(entity, "isRoaring");
            case "both:alca_sit" -> entity instanceof TamableAnimal tamable && tamable.isOrderedToSit()
                    || flag(entity, "isSitting") || flag(entity, "isSleeping");
            case "both:alca_sleep" -> flag(entity, "isSleeping")
                    || entity instanceof LivingEntity living && living.isSleeping();
            case "both:alca_slide" -> flag(entity, "isSliding");
            case "boh:anuro_climbing", "boh:climbing" -> flag(entity, "isClimbing", "isAttached");
            case "boh:wet", "galli:wet" -> entity.isInWaterOrRain() || flag(entity, "isWet");
            case "both:posto_sleep" -> flag(entity, "isSleeping")
                    || entity instanceof LivingEntity living && living.isSleeping();
            case "both:posto_water" -> flag(entity, "isRunningOnWater", "isWaterborne");
            case "both:posto_shake" -> flag(entity, "isShaking");
            case "both:posto_roar" -> flag(entity, "isRoaring");
            case "both:crab_state" -> crabState(entity);
            case "both:ichty_state" -> readInteger(entity, "getBedrockState");
            case "both:ichty_eating" -> flag(entity, "isEatingFish");
            case "both:ichty_attack" -> flag(entity, "isAttackingFish");
            case "both:ichty_calling" -> flag(entity, "isCalling");
            case "galli:action" -> {
                Object action = readValue(entity, "getBedrockAction");
                yield action == null ? "none" : action.toString().toLowerCase(Locale.ROOT);
            }
            case "boh:carried" -> entity.isPassenger() || flag(entity, "isCarried");
            case "both:sit_state" -> {
                if (flag(entity, "isSleeping")
                        || entity instanceof LivingEntity living && living.isSleeping()) {
                    yield "dormido";
                }
                if (entity instanceof TamableAnimal tamable && tamable.isOrderedToSit()) {
                    yield "sentado";
                }
                yield "normal";
            }
            case "boh:action" -> {
                Object action = readValue(entity, "getAction");
                yield action == null ? "none" : action.toString().toLowerCase(Locale.ROOT);
            }
            case "boh:shell" -> flag(entity, "isShelled", "isHiding") ? "in" : "out";
            case "boh:can_dance" -> canDance(entity);
            default -> {
                Object value = readValue(entity, methodName(key));
                yield value;
            }
        };
    }

    private static Object variableValue(String expression, Entity entity) {
        String variable = expression.startsWith("variable.")
                ? expression.substring("variable.".length())
                : expression.substring("v.".length());
        return switch (variable) {
            case "mj_e1" -> majungasaurusHeadOffset(entity);
            case "mj_move" -> {
                double speed = entity.getDeltaMovement().horizontalDistance() * 20.0D;
                yield speed > 3.0D ? 2.0D : speed > 0.1D ? 1.0D : 0.0D;
            }
            case "alca_wet" -> entity.isInWaterOrRain() || flag(entity, "isWet") ? 1.0D : 0.0D;
            case "ichty_look_t" -> {
                long mixed = entity.getUUID().getMostSignificantBits()
                        ^ Long.rotateLeft(entity.getUUID().getLeastSignificantBits(), 23);
                yield Math.floorMod(mixed, 11_000L) / 1_000.0D;
            }
            case "attack_time" -> readNumber(
                    entity, "getBedrockAttackTime", "getAttackTime", "getAttackTicks", "getAttackTimer"
            );
            case "special_idle_cooldown" -> readNumber(
                    entity, "getSpecialIdleCooldown", "getBedrockSpecialIdleCooldown"
            );
            default -> readNumber(entity, methodName(variable));
        };
    }

    public static double majungasaurusHeadOffset(Entity entity) {
        double headYaw = readNumber(entity, "getYHeadRot");
        double difference = (headYaw - entity.getYRot()) % 360.0D;
        if (difference >= 180.0D) difference -= 360.0D;
        if (difference < -180.0D) difference += 360.0D;
        return difference;
    }

    private static String crabState(Entity entity) {
        return switch (readInteger(entity, "getBurrowState")) {
            case 1 -> "buried";
            case 2 -> "buried_peeking";
            case 3 -> "buried_relaxing";
            case 4 -> "buried_emerging";
            default -> "unburied";
        };
    }

    private static Object evaluateMathFunction(
            String expression,
            Entity entity,
            double stateTime,
            boolean allAnimationsFinished,
            boolean anyAnimationFinished
    ) {
        int open = expression.indexOf('(');
        int close = expression.lastIndexOf(')');
        if (open < 0 || close <= open) return 0.0D;

        String function = expression.substring(5, open).trim().toLowerCase(Locale.ROOT);
        java.util.List<String> expressions = splitArguments(expression.substring(open + 1, close));
        double[] args = new double[expressions.size()];
        for (int i = 0; i < expressions.size(); i++) {
            args[i] = number(evaluateValue(
                    expressions.get(i), entity, stateTime, allAnimationsFinished, anyAnimationFinished
            ));
        }

        double a = args.length > 0 ? args[0] : 0.0D;
        double b = args.length > 1 ? args[1] : 0.0D;
        return switch (function) {
            case "abs" -> Math.abs(a);
            case "mod" -> b == 0.0D ? 0.0D : a - b * Math.floor(a / b);
            case "min" -> args.length < 2 ? a : Math.min(a, b);
            case "max" -> args.length < 2 ? a : Math.max(a, b);
            case "floor" -> Math.floor(a);
            case "ceil" -> Math.ceil(a);
            case "round" -> (double) Math.round(a);
            case "sqrt" -> Math.sqrt(Math.max(0.0D, a));
            case "pow" -> Math.pow(a, b);
            case "sin" -> Math.sin(Math.toRadians(a));
            case "cos" -> Math.cos(Math.toRadians(a));
            case "clamp" -> args.length < 3 ? a : Math.max(b, Math.min(args[2], a));
            case "lerp" -> args.length < 3 ? a : a + (b - a) * args[2];
            case "random_integer" -> Math.floor(deterministicRandom(
                    "math.random(" + a + "," + b + ")",
                    entity,
                    stateTime,
                    allAnimationsFinished,
                    anyAnimationFinished
            ));
            default -> 0.0D;
        };
    }

    private static java.util.List<String> splitArguments(String expression) {
        java.util.List<String> arguments = new java.util.ArrayList<>();
        int depth = 0;
        char quote = 0;
        int start = 0;
        for (int i = 0; i < expression.length(); i++) {
            char current = expression.charAt(i);
            if (quote != 0) {
                if (current == quote && (i == 0 || expression.charAt(i - 1) != '\\')) {
                    quote = 0;
                }
                continue;
            }
            if (current == '\'' || current == '"') {
                quote = current;
            } else if (current == '(' || current == '[') {
                depth++;
            } else if (current == ')' || current == ']') {
                depth--;
            } else if (current == ',' && depth == 0) {
                arguments.add(expression.substring(start, i).trim());
                start = i + 1;
            }
        }
        if (start < expression.length() || !expression.isBlank()) {
            arguments.add(expression.substring(start).trim());
        }
        return arguments;
    }

    private static double deterministicRandom(
            String expression,
            Entity entity,
            double stateTime,
            boolean allAnimationsFinished,
            boolean anyAnimationFinished
    ) {
        int open = expression.indexOf('(');
        int close = expression.lastIndexOf(')');
        double minimum = 0.0D;
        double maximum = 1.0D;
        if (open >= 0 && close > open) {
            java.util.List<String> bounds = splitArguments(expression.substring(open + 1, close));
            if (!bounds.isEmpty()) {
                minimum = number(evaluateValue(bounds.get(0), entity, stateTime, allAnimationsFinished, anyAnimationFinished));
            }
            if (bounds.size() > 1) {
                maximum = number(evaluateValue(bounds.get(1), entity, stateTime, allAnimationsFinished, anyAnimationFinished));
            }
        }
        long seed = (long) entity.getId() * 341873128712L + (long) entity.tickCount * 132897987541L;
        long mixed = seed ^ (seed >>> 33);
        double unit = (mixed & 0x7fffffffL) / (double) Integer.MAX_VALUE;
        return minimum + (maximum - minimum) * unit;
    }

    private static Object compare(Object left, Object right, String operator) {
        if (left instanceof String || right instanceof String) {
            String a = left == null ? "" : left.toString();
            String b = right == null ? "" : right.toString();
            return switch (operator) {
                case "==" -> a.equals(b);
                case "!=" -> !a.equals(b);
                default -> compare(number(left), number(right), operator);
            };
        }
        if (left instanceof Boolean || right instanceof Boolean) {
            boolean a = truthy(left);
            boolean b = truthy(right);
            return switch (operator) {
                case "==" -> a == b;
                case "!=" -> a != b;
                default -> compare(a ? 1.0D : 0.0D, b ? 1.0D : 0.0D, operator);
            };
        }
        return compare(number(left), number(right), operator);
    }

    private static boolean compare(double left, double right, String operator) {
        return switch (operator) {
            case "==" -> Math.abs(left - right) < 0.000001D;
            case "!=" -> Math.abs(left - right) >= 0.000001D;
            case ">" -> left > right;
            case "<" -> left < right;
            case ">=" -> left >= right;
            case "<=" -> left <= right;
            default -> false;
        };
    }

    private static boolean truthy(Object value) {
        if (value == null) return false;
        if (value instanceof Boolean bool) return bool;
        if (value instanceof Number number) return number.doubleValue() != 0.0D;
        if (value instanceof String string) return !string.isEmpty() && !string.equals("false");
        return true;
    }

    private static double number(Object value) {
        if (value instanceof Number number) return number.doubleValue();
        if (value instanceof Boolean bool) return bool ? 1.0D : 0.0D;
        if (value instanceof String string) {
            try {
                return Double.parseDouble(string);
            } catch (NumberFormatException ignored) {
                return 0.0D;
            }
        }
        return 0.0D;
    }

    private static String propertyName(String expression) {
        int open = expression.indexOf('(');
        int close = expression.lastIndexOf(')');
        if (open < 0 || close <= open) return "";
        String value = expression.substring(open + 1, close).trim();
        if ((value.startsWith("'") && value.endsWith("'"))
                || (value.startsWith("\"") && value.endsWith("\""))) {
            return value.substring(1, value.length() - 1);
        }
        return value;
    }

    private static String queryMethodName(String expression) {
        String key = expression.toLowerCase(Locale.ROOT);
        if (key.startsWith("query.")) {
            key = key.substring("query.".length());
        } else if (key.startsWith("q.")) {
            key = key.substring("q.".length());
        }

        if (key.startsWith("is_")) {
            return "is" + capitalize(key.substring(3));
        }
        if (key.startsWith("has_")) {
            return "has" + capitalize(key.substring(4));
        }
        return methodName(key);
    }

    private static String capitalize(String value) {
        StringBuilder result = new StringBuilder();
        boolean capitalizeNext = true;
        for (char character : value.toCharArray()) {
            if (character == '_' || character == '.') {
                capitalizeNext = true;
            } else {
                result.append(capitalizeNext ? Character.toUpperCase(character) : character);
                capitalizeNext = false;
            }
        }
        return result.toString();
    }

    private static String methodName(String key) {
        String[] parts = key.toLowerCase(Locale.ROOT).split("[^a-z0-9]+");
        StringBuilder name = new StringBuilder("get");
        for (String part : parts) {
            if (!part.isEmpty()) {
                name.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
            }
        }
        return name.toString();
    }

    private static boolean canDance(Entity entity) {
        UUID id = entity.getUUID();
        int checkTick = Math.floorDiv(entity.tickCount, 10);
        DanceCache cached = DANCE_CACHE.get(id);
        if (cached != null && cached.tick() == checkTick) {
            return cached.playing();
        }

        boolean playing = false;
        BlockPos origin = entity.blockPosition();
        for (int dx = -7; dx <= 7 && !playing; dx++) {
            for (int dy = -7; dy <= 7 && !playing; dy++) {
                for (int dz = -7; dz <= 7; dz++) {
                    if (dx * dx + dy * dy + dz * dz > 49) {
                        continue;
                    }
                    if (entity.level().getBlockEntity(origin.offset(dx, dy, dz))
                            instanceof JukeboxBlockEntity jukebox
                            && jukebox.isRecordPlaying()) {
                        playing = true;
                        break;
                    }
                }
            }
        }

        DANCE_CACHE.put(id, new DanceCache(checkTick, playing));
        if (DANCE_CACHE.size() > 4096) {
            UUID oldest = DANCE_CACHE.keySet().iterator().next();
            if (!oldest.equals(id)) {
                DANCE_CACHE.remove(oldest);
            }
        }
        return playing;
    }

    private record DanceCache(int tick, boolean playing) {
    }

    private static Object readValue(Entity entity, String methodName) {
        for (String candidate : new String[]{methodName, "is" + methodName.substring(3)}) {
            try {
                Method method = entity.getClass().getMethod(candidate);
                return method.invoke(entity);
            } catch (ReflectiveOperationException ignored) {
            }
        }
        return null;
    }

    private static int readInteger(Entity entity, String... methodNames) {
        return (int) Math.round(readNumber(entity, methodNames));
    }

    private static double readNumber(Entity entity, String... methodNames) {
        for (String methodName : methodNames) {
            Object value = readValue(entity, methodName);
            if (value instanceof Number number) return number.doubleValue();
        }
        return 0.0D;
    }

    private static boolean flag(Entity entity, String... methodNames) {
        for (String methodName : methodNames) {
            Object value = readValue(entity, methodName);
            if (value instanceof Boolean bool && bool) return true;
        }
        return false;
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

    private static int findArithmeticOperator(String expression, String token) {
        for (int i = expression.length() - token.length(); i > 0; i--) {
            if (!expression.startsWith(token, i)) continue;
            if (findTopLevel(expression.substring(0, i + token.length()), token) == i) {
                char previous = expression.charAt(i - 1);
                if (previous == 'e' || previous == 'E' || previous == '+' || previous == '-') continue;
                return i;
            }
        }
        return -1;
    }

    private static int findTernary(String expression) {
        return findTopLevel(expression, "?");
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
            if (current == '(' || current == '[') depth++;
            else if (current == ')' || current == ']') depth--;
            else if (depth == 0 && current == '?') nested++;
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
            char quote = 0;
            for (int i = 0; i < value.length(); i++) {
                char current = value.charAt(i);
                if (quote != 0) {
                    if (current == quote && (i == 0 || value.charAt(i - 1) != '\\')) quote = 0;
                    continue;
                }
                if (current == '\'' || current == '"') {
                    quote = current;
                } else if (current == '(') {
                    depth++;
                } else if (current == ')') {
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
}
