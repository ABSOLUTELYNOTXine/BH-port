from __future__ import annotations

import json
import shutil
from pathlib import Path
from typing import Any

ROOT = Path(__file__).resolve().parents[1]
BP = ROOT / "BOH_v1_2_release" / "beaste horizon BP"
RP = ROOT / "BOH_v1_2_release" / "beaste horizon RP"
RES = ROOT / "src" / "main" / "resources"
JAVA_OUT = ROOT / "src" / "main" / "java" / "com" / "notxine" / "boh" / "generated" / "BHGeneratedCatalog.java"
MOD_ID = "boh"
EXCLUDED_ITEM_IDS = {"hutaraptor_dagger", "saber_harpoon", "clawed_glove", "lambeo_axe"}


def load_json(path: Path) -> dict[str, Any]:
    try:
        value = json.loads(path.read_text(encoding="utf-8-sig"))
        return value if isinstance(value, dict) else {}
    except (OSError, json.JSONDecodeError):
        return {}


def component_value(entity: dict[str, Any], component: str, field: str, fallback: Any) -> Any:
    root = entity.get("minecraft:entity", entity)
    components = root.get("components", {})
    if component in components and field in components[component]:
        return components[component][field]
    groups = root.get("component_groups", {})
    for group_name in ("adult", "both:base", "base", "default"):
        group = groups.get(group_name, {})
        if component in group and field in group[component]:
            return group[component][field]
    for group in groups.values():
        if component in group and field in group[component]:
            return group[component][field]
    return fallback


def identifier_path(identifier: str) -> str:
    return identifier.split(":", 1)[-1].lower().replace(".", "_")


def java_string(value: str) -> str:
    return json.dumps(value, ensure_ascii=True)


def copy_tree(source: Path, destination: Path, suffixes: set[str] | None = None) -> int:
    if not source.exists():
        return 0
    count = 0
    for path in source.rglob("*"):
        if not path.is_file():
            continue
        if suffixes is not None and path.suffix.lower() not in suffixes:
            continue
        target = destination / path.relative_to(source)
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(path, target)
        count += 1
    return count


def convert_item_reference(value: Any) -> Any:
    if isinstance(value, str):
        if ":" not in value:
            return "boh:" + value
        namespace, path = value.split(":", 1)
        return value if namespace == "minecraft" else "boh:" + path
    if isinstance(value, dict):
        if "item" in value:
            return {"item": convert_item_reference(value["item"])}
        return value
    return value


def convert_result(result: Any) -> dict[str, Any] | None:
    if isinstance(result, str):
        return {"item": convert_item_reference(result)}
    if not isinstance(result, dict):
        return None
    item = result.get("item") or result.get("name")
    if not item:
        return None
    converted = {"item": convert_item_reference(item)}
    count = result.get("count", result.get("amount", 1))
    if isinstance(count, int) and count > 1:
        converted["count"] = count
    return converted


def convert_recipe(document: dict[str, Any]) -> dict[str, Any] | None:
    for key, recipe_type in (
        ("minecraft:recipe_shaped", "minecraft:crafting_shaped"),
        ("minecraft:recipe_shapeless", "minecraft:crafting_shapeless"),
    ):
        recipe = document.get(key)
        if not isinstance(recipe, dict):
            continue
        result = convert_result(recipe.get("result"))
        if result is None:
            return None
        output: dict[str, Any] = {"type": recipe_type, "result": result}
        if recipe_type.endswith("crafting_shaped"):
            output["pattern"] = recipe.get("pattern", [])
            output["key"] = {
                symbol: convert_item_reference(value)
                for symbol, value in recipe.get("key", {}).items()
            }
        else:
            output["ingredients"] = [
                convert_item_reference(value)
                for value in recipe.get("ingredients", [])
            ]
        return output
    return None


def build_catalog() -> tuple[list[dict[str, Any]], list[dict[str, Any]], list[str]]:
    entity_specs: dict[str, dict[str, Any]] = {}
    for path in sorted((BP / "entities").glob("*.json")):
        document = load_json(path).get("minecraft:entity", {})
        description = document.get("description", {})
        raw_id = description.get("identifier")
        if not raw_id:
            continue
        key = identifier_path(raw_id)
        category = str(description.get("spawn_category", "creature")).upper()
        if category not in {"CREATURE", "MONSTER", "WATER_CREATURE", "WATER_AMBIENT", "AMBIENT", "MISC"}:
            category = "CREATURE"
        width = component_value(document, "minecraft:collision_box", "width", 0.9)
        height = component_value(document, "minecraft:collision_box", "height", 1.2)
        health = component_value(document, "minecraft:health", "value", 20)
        speed = component_value(document, "minecraft:movement", "value", 0.22)
        damage = component_value(document, "minecraft:attack", "damage", 0)
        entity_specs[key] = {
            "id": key,
            "category": category,
            "width": float(width) if isinstance(width, (int, float)) else 0.9,
            "height": float(height) if isinstance(height, (int, float)) else 1.2,
            "health": float(health) if isinstance(health, (int, float)) else 20.0,
            "speed": float(speed) if isinstance(speed, (int, float)) else 0.22,
            "damage": float(damage) if isinstance(damage, (int, float)) else 0.0,
        }

    item_specs: dict[str, dict[str, Any]] = {}
    for path in sorted((BP / "items").glob("*.json")):
        item = load_json(path).get("minecraft:item", {})
        raw_id = item.get("description", {}).get("identifier")
        if not raw_id:
            continue
        key = identifier_path(raw_id)
        if key in EXCLUDED_ITEM_IDS:
            continue
        components = item.get("components", {})
        food = components.get("minecraft:food", {})
        stack_size = components.get("minecraft:max_stack_size", 64)
        durability = components.get("minecraft:durability", {}).get("max_durability", 0)
        nutrition = food.get("nutrition", 0)
        saturation = food.get("saturation_modifier", 0.0)
        if isinstance(saturation, str):
            saturation = {"poor": 0.1, "low": 0.3, "normal": 0.6, "good": 0.8, "supernatural": 1.2}.get(saturation, 0.6)
        item_specs[key] = {
            "id": key,
            "stack": int(stack_size) if isinstance(stack_size, (int, float)) else 64,
            "durability": int(durability) if isinstance(durability, (int, float)) else 0,
            "nutrition": int(nutrition) if isinstance(nutrition, (int, float)) else 0,
            "saturation": float(saturation) if isinstance(saturation, (int, float)) else 0.6,
        }

    block_ids: set[str] = set()
    for path in sorted((BP / "blocks").glob("*.json")):
        raw_id = load_json(path).get("minecraft:block", {}).get("description", {}).get("identifier")
        if raw_id:
            block_ids.add(identifier_path(raw_id))

    return list(entity_specs.values()), list(item_specs.values()), sorted(block_ids)


def copy_models_and_build_entity_map() -> dict[str, dict[str, str]]:
    model_by_identifier: dict[str, Path] = {}
    model_destination = RES / "assets" / MOD_ID / "geo"
    for path in sorted((RP / "models").rglob("*.geo.json")):
        document = load_json(path)
        geometries = document.get("minecraft:geometry", [])
        if isinstance(geometries, dict):
            geometries = [geometries]
        for geometry in geometries:
            identifier = geometry.get("description", {}).get("identifier")
            if identifier:
                model_by_identifier[identifier] = path
        target = model_destination / path.name
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copy2(path, target)

    output: dict[str, dict[str, str]] = {}
    for path in sorted((RP / "entity").glob("*.json")):
        description = load_json(path).get("minecraft:client_entity", {}).get("description", {})
        raw_id = description.get("identifier")
        if not raw_id:
            continue
        key = identifier_path(raw_id)
        geometry_data = description.get("geometry", {})
        texture_data = description.get("textures", {})
        default_geometry = geometry_data.get("default") or next(iter(geometry_data.values()), None)
        baby_geometry = geometry_data.get("baby")
        default_texture = texture_data.get("default") or next(iter(texture_data.values()), None)
        selected_model = model_by_identifier.get(default_geometry)
        selected_baby = model_by_identifier.get(baby_geometry)
        model_path = "geo/fallback.geo.json"
        baby_path = model_path
        if selected_model:
            model_path = "geo/" + key + ".geo.json"
            target = RES / "assets" / MOD_ID / model_path
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(selected_model, target)
        if selected_baby:
            baby_path = "geo/" + key + "_baby.geo.json"
            target = RES / "assets" / MOD_ID / baby_path
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copy2(selected_baby, target)
        else:
            baby_path = model_path

        texture_path = "textures/entity/fallback.png"
        if isinstance(default_texture, str):
            relative = default_texture.removeprefix("textures/").lstrip("/")
            candidate = RES / "assets" / MOD_ID / "textures" / (relative + ".png")
            if candidate.exists():
                texture_path = "textures/" + relative + ".png"

        model_stem = selected_model.stem.removesuffix(".geo") if selected_model else key
        animation_candidates = [
            RP / "animations" / (model_stem + ".animation.json"),
            RP / "animations" / (key + ".animation.json"),
        ]
        animation_file = next((candidate for candidate in animation_candidates if candidate.exists()), None)
        animation_path = "animations/fallback.animation.json"
        idle_name = ""
        walk_name = ""
        if animation_file:
            animation_path = "animations/" + animation_file.name
            animation_data = load_json(animation_file).get("animations", {})
            animation_names = list(animation_data.keys())
            idle_name = next((name for name in animation_names if name.endswith(".idle") or ".idle." in name), "")
            walk_name = next((name for name in animation_names if name.endswith(".walk") or ".walk." in name), "")
        output[key] = {
            "model": model_path,
            "baby_model": baby_path,
            "texture": texture_path,
            "animation": animation_path,
            "idle_animation": idle_name,
            "walk_animation": walk_name,
        }
    return output


def write_generated_catalog(entities: list[dict[str, Any]], items: list[dict[str, Any]], blocks: list[str], models: dict[str, dict[str, str]]) -> None:
    lines = [
        "package com.notxine.boh.generated;",
        "",
        "import java.util.Map;",
        "import java.util.LinkedHashMap;",
        "",
        "public final class BHGeneratedCatalog {",
        "    private BHGeneratedCatalog() {}",
        "    public record EntitySpec(String id, String category, float width, float height, float health, float speed, float damage) {}",
        "    public record ItemSpec(String id, int stack, int durability, int nutrition, float saturation) {}",
        "    public record ModelSpec(String model, String babyModel, String texture, String animation, String idleAnimation, String walkAnimation) {}",
        "",
        "    public static final EntitySpec[] ENTITIES = new EntitySpec[] {",
    ]
    for spec in entities:
        lines.append(
            "        new EntitySpec(%s, %s, %.5ff, %.5ff, %.5ff, %.5ff, %.5ff),"
            % (java_string(spec["id"]), java_string(spec["category"]), spec["width"], spec["height"], spec["health"], spec["speed"], spec["damage"])
        )
    lines += ["    };", "", "    public static final ItemSpec[] ITEMS = new ItemSpec[] {"]
    for spec in items:
        lines.append(
            "        new ItemSpec(%s, %d, %d, %d, %.5ff),"
            % (java_string(spec["id"]), spec["stack"], spec["durability"], spec["nutrition"], spec["saturation"])
        )
    lines += ["    };", "", "    public static final String[] BLOCKS = new String[] {"]
    for block_id in blocks:
        lines.append("        %s," % java_string(block_id))
    lines += ["    };", "", "    public static final Map<String, ModelSpec> MODELS = new LinkedHashMap<>();", "    static {"]
    for entity_id, info in sorted(models.items()):
        lines.append(
            "        MODELS.put(%s, new ModelSpec(%s, %s, %s, %s, %s, %s));"
            % (
                java_string(entity_id),
                java_string(info["model"]),
                java_string(info["baby_model"]),
                java_string(info["texture"]),
                java_string(info["animation"]),
                java_string(info["idle_animation"]),
                java_string(info["walk_animation"]),
            )
        )
    lines += [
        "    }",
        "",
        "    public static EntitySpec entity(String id) {",
        "        for (EntitySpec spec : ENTITIES) if (spec.id().equals(id)) return spec;",
        "        return null;",
        "    }",
        "",
        "    public static ItemSpec item(String id) {",
        "        for (ItemSpec spec : ITEMS) if (spec.id().equals(id)) return spec;",
        "        return null;",
        "    }",
        "",
        "    public static ModelSpec model(String id) {",
        "        return MODELS.getOrDefault(id, new ModelSpec(\"geo/fallback.geo.json\", \"geo/fallback.geo.json\", \"textures/entity/fallback.png\", \"animations/fallback.animation.json\", \"\", \"\"));",
        "    }",
        "}",
    ]
    JAVA_OUT.parent.mkdir(parents=True, exist_ok=True)
    JAVA_OUT.write_text("\n".join(lines) + "\n", encoding="utf-8")


def convert_recipes() -> tuple[int, int]:
    target_root = RES / "data" / MOD_ID / "recipes"
    target_root.mkdir(parents=True, exist_ok=True)
    converted = 0
    skipped = 0
    for path in sorted((BP / "recipes").glob("*.json")):
        document = load_json(path)
        recipe = convert_recipe(document)
        if recipe is None:
            skipped += 1
            continue
        encoded = json.dumps(recipe, indent=2)
        if any(token in encoded for token in EXCLUDED_ITEM_IDS):
            skipped += 1
            continue
        description = next((value.get("description", {}) for value in document.values() if isinstance(value, dict)), {})
        raw_id = description.get("identifier", path.stem)
        recipe_id = identifier_path(raw_id)
        (target_root / (recipe_id + ".json")).write_text(json.dumps(recipe, indent=2) + "\n", encoding="utf-8")
        converted += 1
    return converted, skipped


def main() -> None:
    if not BP.exists() or not RP.exists():
        raise SystemExit("Expected the original Bedrock behavior and resource packs under BOH_v1_2_release.")

    asset_root = RES / "assets" / MOD_ID
    (asset_root / "geo").mkdir(parents=True, exist_ok=True)
    (asset_root / "animations").mkdir(parents=True, exist_ok=True)
    (asset_root / "textures").mkdir(parents=True, exist_ok=True)
    (asset_root / "sounds").mkdir(parents=True, exist_ok=True)

    texture_count = copy_tree(RP / "textures", asset_root / "textures", {".png"})
    animation_count = copy_tree(RP / "animations", asset_root / "animations", {".json"})
    sound_count = copy_tree(RP / "sounds", asset_root / "sounds", {".ogg", ".wav"})
    copy_tree(RP / "particles", asset_root / "bedrock_source" / "particles", {".json"})
    sound_definitions = RP / "sounds.json"
    if sound_definitions.exists():
        shutil.copy2(sound_definitions, asset_root / "sounds.json")

    icon = RP / "pack_icon.png"
    fallback_texture = asset_root / "textures" / "entity" / "fallback.png"
    fallback_texture.parent.mkdir(parents=True, exist_ok=True)
    if icon.exists():
        shutil.copy2(icon, fallback_texture)

    fallback_geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {"identifier": "geometry.boh.fallback", "texture_width": 64, "texture_height": 64},
            "bones": [{"name": "root", "pivot": [0, 0, 0], "cubes": [{"origin": [-4, 0, -2], "size": [8, 12, 4], "uv": [0, 0]}]}]
        }]
    }
    (asset_root / "geo" / "fallback.geo.json").write_text(json.dumps(fallback_geo, indent=2) + "\n", encoding="utf-8")
    fallback_animation = {"format_version": "1.8.0", "animations": {}}
    (asset_root / "animations" / "fallback.animation.json").write_text(json.dumps(fallback_animation, indent=2) + "\n", encoding="utf-8")

    entities, items, blocks = build_catalog()
    models = copy_models_and_build_entity_map()
    write_generated_catalog(entities, items, blocks, models)
    recipe_count, skipped_recipes = convert_recipes()

    catalog = {
        "minecraft_target": "1.20.1",
        "forge_target": "47.4.28",
        "source_pack_version": "1.2.0",
        "entity_count": len(entities),
        "item_count": len(items),
        "block_count": len(blocks),
        "mapped_render_entities": len(models),
        "geometry_models": len(list((RP / "models").rglob("*.geo.json"))),
        "textures_copied": texture_count,
        "animations_copied": animation_count,
        "sounds_copied": sound_count,
        "recipes_converted": recipe_count,
        "recipes_skipped": skipped_recipes,
        "excluded_restricted_items": sorted(EXCLUDED_ITEM_IDS),
    }
    (asset_root / "port_catalog.json").write_text(json.dumps(catalog, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(catalog, indent=2))


if __name__ == "__main__":
    main()
