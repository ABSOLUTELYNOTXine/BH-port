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
EXCLUDED_ITEM_IDS: set[str] = set()


def load_json(path: Path) -> dict[str, Any]:
    try:
        value = json.loads(path.read_text(encoding="utf-8-sig"))
        return value if isinstance(value, dict) else {}
    except (OSError, json.JSONDecodeError):
        return {}


def find_component_entry(entity: dict[str, Any], component: str) -> tuple[dict[str, Any] | None, str]:
    root = entity.get("minecraft:entity", entity)
    direct = root.get("components", {}).get(component)
    if isinstance(direct, dict):
        return direct, "root"

    groups = root.get("component_groups", {})
    prioritized = sorted(
        groups.items(),
        key=lambda entry: (
            0 if "adult" in entry[0].lower() else
            1 if "base" in entry[0].lower() else
            2 if "normal" in entry[0].lower() else
            3 if "wild" in entry[0].lower() else
            4 if "baby" in entry[0].lower() else 5,
            entry[0].lower(),
        ),
    )
    for group_name, group in prioritized:
        candidate = group.get(component)
        if isinstance(candidate, dict):
            return candidate, group_name
    return None, ""


def component_value(entity: dict[str, Any], component: str, field: str, fallback: Any) -> Any:
    value, _group = find_component_entry(entity, component)
    if isinstance(value, dict):
        return value.get(field, fallback)
    return fallback


def find_component_in_group(entity: dict[str, Any], component: str, group_token: str) -> dict[str, Any] | None:
    root = entity.get("minecraft:entity", entity)
    token = group_token.lower()
    for group_name, group in root.get("component_groups", {}).items():
        if token in group_name.lower():
            value = group.get(component)
            if isinstance(value, dict):
                return value
    return None


def source_family_values(entity: dict[str, Any]) -> list[str]:
    value = component_value(entity, "minecraft:type_family", "family", [])
    if isinstance(value, str):
        return [value]
    if isinstance(value, list):
        return [str(entry).lower() for entry in value if isinstance(entry, str)]
    return []


def identifier_path(identifier: str) -> str:
    return identifier.split(":", 1)[-1].lower().replace(".", "_")


def find_component(entity: dict[str, Any], component: str) -> dict[str, Any] | None:
    value, _group = find_component_entry(entity, component)
    return value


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


def build_catalog() -> tuple[list[dict[str, Any]], list[dict[str, Any]], list[dict[str, Any]]]:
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
        projectile_data = find_component(document, "minecraft:projectile") or {}
        projectile_hit = projectile_data.get("on_hit", {}) if isinstance(projectile_data, dict) else {}
        spawn_chance = projectile_hit.get("spawn_chance", {}) if isinstance(projectile_hit, dict) else {}
        spawn_definition = str(spawn_chance.get("spawn_definition", "")) if isinstance(spawn_chance, dict) else ""
        spawn_target = identifier_path(spawn_definition.split("<", 1)[0]) if spawn_definition else ""
        tame_data, tame_group = find_component_entry(document, "minecraft:tameable")
        breed_data, breed_group = find_component_entry(document, "minecraft:breedable")
        ageable_data = find_component_in_group(document, "minecraft:ageable", "baby")
        if not isinstance(ageable_data, dict):
            ageable_data, _ageable_group = find_component_entry(document, "minecraft:ageable")
        baby_scale_data = find_component_in_group(document, "minecraft:scale", "baby")
        baby_box_data = find_component_in_group(document, "minecraft:collision_box", "baby")
        ride_data, ride_group = find_component_entry(document, "minecraft:rideable")
        breeds_with = (breed_data or {}).get("breeds_with", []) if isinstance(breed_data, dict) else []
        breed_pair = breeds_with[0] if isinstance(breeds_with, list) and breeds_with else breeds_with
        if not isinstance(breed_pair, dict):
            breed_pair = {}
        breed_baby_type = breed_pair.get("baby_type", "")
        if isinstance(breed_baby_type, str) and breed_baby_type:
            breed_baby_type = identifier_path(breed_baby_type)
        else:
            breed_baby_type = ""
        if not breed_baby_type and key == "dodo":
            breed_baby_type = "fertile_dodo_egg"
        breathable_data = find_component(document, "minecraft:breathable") or {}
        families = source_family_values(document)
        ride_seats = ride_data.get("seats", {}) if isinstance(ride_data, dict) else {}
        if isinstance(ride_seats, list):
            seat_pos = ride_seats[0].get("position", [0.0, 1.0, 0.0]) if ride_seats else [0.0, 1.0, 0.0]
        elif isinstance(ride_seats, dict):
            seat_pos = ride_seats.get("position", [0.0, 1.0, 0.0])
        else:
            seat_pos = [0.0, 1.0, 0.0]
        if not isinstance(seat_pos, list) or len(seat_pos) < 3:
            seat_pos = [0.0, 1.0, 0.0]
        tame_items = [identifier_path(value) for value in (tame_data or {}).get("tame_items", []) if isinstance(value, str)]
        breed_items = [identifier_path(value) for value in (breed_data or {}).get("breed_items", []) if isinstance(value, str)]
        incubating_egg_targets = {
            "fertile_dodo_egg": ("dodo", 600, 0, 0, 4),
            "gallimimus_egg": ("gallimimus", 0, 1, 4, 3),
        }
        egg_data = incubating_egg_targets.get(key)
        entity_specs[key] = {
            "id": key,
            "category": category,
            "width": float(width) if isinstance(width, (int, float)) else 0.9,
            "height": float(height) if isinstance(height, (int, float)) else 1.2,
            "health": float(health) if isinstance(health, (int, float)) else 20.0,
            "speed": float(speed) if isinstance(speed, (int, float)) else 0.22,
            "damage": float(damage) if isinstance(damage, (int, float)) else 0.0,
            "spawnable": bool(description.get("is_spawnable", False)),
            "tameable": tame_data is not None,
            "tame_chance": float((tame_data or {}).get("probability", 1.0)),
            "tame_items": tame_items,
            "tame_group": tame_group,
            "tame_requires_knockout": "knockout" in tame_group.lower() or "stun" in tame_group.lower(),
            "tame_requires_baby": "baby" in tame_group.lower(),
            "age_duration_ticks": int(ageable_data.get("duration", 0) * 20) if isinstance(ageable_data, dict) and isinstance(ageable_data.get("duration", 0), (int, float)) else 0,
            "baby_scale": float(baby_scale_data.get("value", 0.5)) if isinstance(baby_scale_data, dict) else 0.5,
            "baby_width": float(baby_box_data.get("width", width * 0.5)) if isinstance(baby_box_data, dict) else float(width) * 0.5,
            "baby_height": float(baby_box_data.get("height", height * 0.5)) if isinstance(baby_box_data, dict) else float(height) * 0.5,
            "breed_items": breed_items,
            "breed_group": breed_group,
            "breed_requires_tame": bool(breed_data.get("require_tame", False)) if isinstance(breed_data, dict) else False,
            "breed_baby_type": breed_baby_type,
            "families": families,
            "can_fly": find_component(document, "minecraft:can_fly") is not None,
            "can_climb": find_component(document, "minecraft:can_climb") is not None,
            "breathes_water": bool(breathable_data.get("breathes_water", False)) if isinstance(breathable_data, dict) else False,
            "breathes_air": bool(breathable_data.get("breathes_air", True)) if isinstance(breathable_data, dict) else True,
            "rideable": ride_data is not None,
            "ride_group": ride_group,
            "ride_seat_count": int(ride_data.get("seat_count", 1)) if isinstance(ride_data, dict) else 0,
            "ride_seat_x": float(seat_pos[0]) if isinstance(seat_pos[0], (int, float)) else 0.0,
            "ride_seat_y": float(seat_pos[1]) if isinstance(seat_pos[1], (int, float)) else 1.0,
            "ride_seat_z": float(seat_pos[2]) if isinstance(seat_pos[2], (int, float)) else 0.0,
            "ride_requires_saddle": "saddled" in ride_group.lower(),
            "projectile": bool(projectile_data),
            "impact_damage": float(projectile_hit.get("impact_damage", {}).get("damage", 0)) if isinstance(projectile_hit.get("impact_damage", {}), dict) else 0.0,
            "spawn_target": spawn_target,
            "first_spawn_chance": int(spawn_chance.get("first_spawn_chance", 0)) if isinstance(spawn_chance, dict) else 0,
            "second_spawn_chance": int(spawn_chance.get("second_spawn_chance", 0)) if isinstance(spawn_chance, dict) else 0,
            "first_spawn_count": int(spawn_chance.get("first_spawn_count", 0)) if isinstance(spawn_chance, dict) else 0,
            "second_spawn_count": int(spawn_chance.get("second_spawn_count", 0)) if isinstance(spawn_chance, dict) else 0,
            "projectile_item": "",
            "incubating_egg": egg_data is not None,
            "hatch_ticks": egg_data[1] if egg_data else 0,
            "hatch_chance": egg_data[2] if egg_data else 0,
            "hatch_chance_on_moss": egg_data[3] if egg_data else 0,
            "hatch_stages": egg_data[4] if egg_data else 0,
            "hatch_target": egg_data[0] if egg_data else "",
        }

    item_specs: dict[str, dict[str, Any]] = {}
    for path in sorted((BP / "items").glob("*.json")):
        item = load_json(path).get("minecraft:item", {})
        raw_id = item.get("description", {}).get("identifier")
        if not raw_id:
            continue
        key = identifier_path(raw_id)
        components = item.get("components", {})
        food = components.get("minecraft:food", {})
        block_placer = components.get("minecraft:block_placer", {})
        entity_placer = components.get("minecraft:entity_placer", {})
        projectile = components.get("minecraft:projectile", {})
        projectile_entity = projectile.get("projectile_entity", "") if isinstance(projectile, dict) else ""
        stack_size = components.get("minecraft:max_stack_size", 64)
        durability = components.get("minecraft:durability", {}).get("max_durability", 0)
        nutrition = food.get("nutrition", 0)
        saturation = food.get("saturation_modifier", 0.0)
        if isinstance(saturation, str):
            saturation = {"poor": 0.1, "low": 0.3, "normal": 0.6, "good": 0.8, "supernatural": 1.2}.get(saturation, 0.6)
        icon = components.get("minecraft:icon", key)
        if isinstance(icon, dict):
            icon = icon.get("texture", key)
        bucket_definitions = {
            "dunkleosteus_bucket": ("dunkleosteus", True),
            "diplocaulus_bucket": ("diplocaulus", False),
            "sacabambaspis_bucket": ("sacabambaspis", False),
            "palaeoniscum_bucket": ("palaeoniscum", False),
            "sabertooth_salmon_bucket": ("sabertooth_salmon", False),
            "thoracopterus_bucket": ("thoracopterus", False),
        }
        bucket_data = bucket_definitions.get(key, ("", False))
        item_specs[key] = {
            "id": key,
            "stack": int(stack_size) if isinstance(stack_size, (int, float)) else 64,
            "durability": int(durability) if isinstance(durability, (int, float)) else 0,
            "nutrition": int(nutrition) if isinstance(nutrition, (int, float)) else 0,
            "saturation": float(saturation) if isinstance(saturation, (int, float)) else 0.6,
            "icon": str(icon),
            "block_target": identifier_path(block_placer.get("block", "")) if isinstance(block_placer, dict) and block_placer.get("block") else "",
            "entity_target": identifier_path(entity_placer.get("entity", "")) if isinstance(entity_placer, dict) and entity_placer.get("entity") else "",
            "projectile_entity": identifier_path(projectile_entity) if projectile_entity else "",
            "attack_damage": float(components.get("minecraft:damage", 0)) if isinstance(components.get("minecraft:damage", 0), (int, float)) else 0.0,
            "hand_equipped": bool(components.get("minecraft:hand_equipped", False)),
            "enchantability": int(components.get("minecraft:enchantable", {}).get("value", 0)) if isinstance(components.get("minecraft:enchantable", {}), dict) else 0,
            "bucket_entity": bucket_data[0],
            "bucket_only_baby": bool(bucket_data[1]),
            "bucket_places_water": bool(bucket_data[0]),
            "fish_flask": key == "slovenicus_frask",
        }

    projectile_items = {
        spec["projectile_entity"]: spec["id"]
        for spec in item_specs.values()
        if spec.get("projectile_entity")
    }
    for entity_spec in entity_specs.values():
        entity_spec["projectile_item"] = projectile_items.get(entity_spec["id"], "")

    terrain_data = load_json(RP / "textures" / "terrain_texture.json").get("texture_data", {})
    segment_map = {
        "cattail_bottom": ("cattail", 0, 2),
        "cattail_top": ("cattail", 1, 2),
        "puya_alpestris_base": ("puya_alpestris", 0, 3),
        "puya_alpestris_trunk": ("puya_alpestris", 1, 3),
        "puya_alpestris": ("puya_alpestris", 2, 3),
        "golden_puya_alpestris_base": ("golden_puya", 0, 3),
        "golden_puya_alpestris_trunk": ("golden_puya", 1, 3),
        "golden_puya_alpestris": ("golden_puya", 2, 3),
    }
    block_specs: dict[str, dict[str, Any]] = {}
    for path in sorted((BP / "blocks").glob("*.json")):
        document = load_json(path).get("minecraft:block", {})
        description = document.get("description", {})
        raw_id = description.get("identifier")
        if not raw_id:
            continue
        key = identifier_path(raw_id)
        components = document.get("components", {})
        material_instances = components.get("minecraft:material_instances", {})
        primary_material = material_instances.get("*") or next(iter(material_instances.values()), {})
        texture_key = primary_material.get("texture", key) if isinstance(primary_material, dict) else key
        texture_entry = terrain_data.get(texture_key, {})
        texture_value = texture_entry.get("textures", f"textures/blocks/{texture_key}") if isinstance(texture_entry, dict) else f"textures/blocks/{texture_key}"
        if isinstance(texture_value, list):
            texture_value = texture_value[0] if texture_value else f"textures/blocks/{texture_key}"
        texture_relative = str(texture_value).removeprefix("textures/").removesuffix(".png")
        texture_file = RES / "assets" / MOD_ID / "textures" / (texture_relative + ".png")
        if not texture_file.exists():
            matches = list((RES / "assets" / MOD_ID / "textures").rglob(texture_key + ".png"))
            if matches:
                texture_relative = matches[0].relative_to(RES / "assets" / MOD_ID / "textures").with_suffix("").as_posix()
            else:
                texture_relative = "entity/fallback"
        geometry = str(components.get("minecraft:geometry", ""))
        model_parent = "minecraft:block/cross" if "cross" in geometry else "minecraft:block/cube_all"
        if key in {"slime_trail", "pebasiconcha_eggs"}:
            model_parent = "minecraft:block/thin_block"
        mining = components.get("minecraft:destructible_by_mining", {})
        explosion = components.get("minecraft:destructible_by_explosion", {})
        friction = components.get("minecraft:friction", 0.6)
        tick = components.get("minecraft:tick", {})
        interval = tick.get("interval_range", [0, 0]) if isinstance(tick, dict) else [0, 0]
        if not isinstance(interval, list) or len(interval) != 2:
            interval = [0, 0]
        segment_group, segment_index, segment_count = segment_map.get(key, (key, 0, 1))
        category = description.get("menu_category", {}).get("category")
        stage_textures = []
        for permutation in document.get("permutations", []):
            stage_materials = permutation.get("components", {}).get("minecraft:material_instances", {})
            stage_material = stage_materials.get("*") or next(iter(stage_materials.values()), {})
            stage_key = stage_material.get("texture") if isinstance(stage_material, dict) else None
            if not stage_key:
                continue
            stage_entry = terrain_data.get(stage_key, {})
            stage_path = stage_entry.get("textures", f"textures/blocks/{stage_key}") if isinstance(stage_entry, dict) else f"textures/blocks/{stage_key}"
            if isinstance(stage_path, list):
                stage_path = stage_path[0] if stage_path else f"textures/blocks/{stage_key}"
            stage_relative = str(stage_path).removeprefix("textures/").removesuffix(".png")
            stage_file = RES / "assets" / MOD_ID / "textures" / (stage_relative + ".png")
            if stage_file.exists():
                stage_textures.append("textures/" + stage_relative + ".png")
        block_specs[key] = {
            "id": key,
            "texture": "textures/" + texture_relative + ".png",
            "texture_stages": stage_textures or ["textures/" + texture_relative + ".png"],
            "model_parent": model_parent,
            "no_collision": components.get("minecraft:collision_box") is False,
            "hardness": float(mining.get("seconds_to_destroy", 1.0)) if isinstance(mining, dict) else 1.0,
            "resistance": float(explosion.get("explosion_resistance", 3.0)) if isinstance(explosion, dict) else 3.0,
            "friction": float(friction) if isinstance(friction, (int, float)) else 0.6,
            "placeable": category is not None and category != "none",
            "segment_group": segment_group,
            "segment_index": segment_index,
            "segment_count": 7 if key == "puya_alpestris_giant" else segment_count,
            "tick_min": int(interval[0]) if isinstance(interval[0], (int, float)) else 0,
            "tick_max": int(interval[1]) if isinstance(interval[1], (int, float)) else 0,
            "giant_puya": key == "puya_alpestris_giant",
            "pebasiconcha_eggs": key == "pebasiconcha_eggs",
            "slime_trail": key == "slime_trail",
            "egg_block": key in {"archelon_egg", "baluar_egg"},
            "crack_stages": 3 if key in {"archelon_egg", "baluar_egg"} else 0,
            "age_stages": 16 if key == "archelon_egg" else 0,
        }

    return list(entity_specs.values()), list(item_specs.values()), list(block_specs.values())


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
        def resolve_texture(value: Any) -> str | None:
            if not isinstance(value, str):
                return None
            relative = value.removeprefix("textures/").lstrip("/").removesuffix(".png")
            candidate = RES / "assets" / MOD_ID / "textures" / (relative + ".png")
            return "textures/" + relative + ".png" if candidate.exists() else None

        adult_textures = [
            resolved for key_name, value in texture_data.items()
            if not key_name.startswith("baby_")
            for resolved in [resolve_texture(value)] if resolved
        ]
        baby_textures = [
            resolved for key_name, value in texture_data.items()
            if key_name.startswith("baby_")
            for resolved in [resolve_texture(value)] if resolved
        ]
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
            "textures": adult_textures or [texture_path],
            "baby_textures": baby_textures or adult_textures or [texture_path],
        }
    return output


def java_string_array(values: list[str]) -> str:
    return "new String[] {" + ", ".join(java_string(value) for value in values) + "}"


def write_generated_catalog(entities: list[dict[str, Any]], items: list[dict[str, Any]], blocks: list[dict[str, Any]], models: dict[str, dict[str, Any]]) -> None:
    lines = [
        "package com.notxine.boh.generated;",
        "",
        "import java.util.Map;",
        "import java.util.LinkedHashMap;",
        "",
        "public final class BHGeneratedCatalog {",
        "    private BHGeneratedCatalog() {}",
        "    public record EntitySpec(String id, String category, float width, float height, float health, float speed, float damage, boolean spawnable, boolean tameable, float tameChance, String[] tameItems, boolean tameRequiresKnockout, boolean tameRequiresBaby, int ageDurationTicks, float babyScale, float babyWidth, float babyHeight, String[] breedItems, boolean breedRequiresTame, String breedBabyType, String[] families, boolean canFly, boolean canClimb, boolean breathesWater, boolean breathesAir, boolean rideable, int rideSeatCount, float rideSeatX, float rideSeatY, float rideSeatZ, boolean rideRequiresSaddle, boolean projectile, float impactDamage, String spawnTarget, int firstSpawnChance, int secondSpawnChance, int firstSpawnCount, int secondSpawnCount, String projectileItem, boolean incubatingEgg, int hatchTicks, int hatchChance, int hatchChanceOnMoss, int hatchStages, String hatchTarget) {}",
        "    public record ItemSpec(String id, int stack, int durability, int nutrition, float saturation, String icon, String blockTarget, String entityTarget, String projectileEntity, float attackDamage, boolean handEquipped, int enchantability, String bucketEntity, boolean bucketOnlyBaby, boolean bucketPlacesWater, boolean fishFlask) {}",
        "    public record ModelSpec(String model, String babyModel, String texture, String animation, String idleAnimation, String walkAnimation, String[] textures, String[] babyTextures) {}",
        "    public record BlockSpec(String id, String texture, String modelParent, boolean noCollision, float hardness, float resistance, float friction, boolean placeable, int segmentIndex, int segmentCount, int tickMin, int tickMax, boolean giantPuya, boolean pebasiconchaEggs, boolean slimeTrail, boolean eggBlock, int crackStages, int ageStages, String[] textureStages) {}",
        "",
        "    public static final EntitySpec[] ENTITIES = new EntitySpec[] {",
    ]
    for spec in entities:
        lines.append(
            "        new EntitySpec(%s, %s, %.5ff, %.5ff, %.5ff, %.5ff, %.5ff, %s, %s, %.5ff, %s, %s, %s, %d, %.5ff, %.5ff, %.5ff, %s, %s, %s, %s, %s, %s, %s, %s, %s, %d, %.5ff, %.5ff, %.5ff, %s, %s, %.5ff, %s, %d, %d, %d, %d, %s, %s, %d, %d, %d, %d, %s),"
            % (java_string(spec["id"]), java_string(spec["category"]), spec["width"], spec["height"], spec["health"], spec["speed"], spec["damage"], str(spec["spawnable"]).lower(), str(spec["tameable"]).lower(), spec["tame_chance"], java_string_array(spec["tame_items"]), str(spec["tame_requires_knockout"]).lower(), str(spec["tame_requires_baby"]).lower(), spec["age_duration_ticks"], spec["baby_scale"], spec["baby_width"], spec["baby_height"], java_string_array(spec["breed_items"]), str(spec["breed_requires_tame"]).lower(), java_string(spec["breed_baby_type"]), java_string_array(spec["families"]), str(spec["can_fly"]).lower(), str(spec["can_climb"]).lower(), str(spec["breathes_water"]).lower(), str(spec["breathes_air"]).lower(), str(spec["rideable"]).lower(), spec["ride_seat_count"], spec["ride_seat_x"], spec["ride_seat_y"], spec["ride_seat_z"], str(spec["ride_requires_saddle"]).lower(), str(spec["projectile"]).lower(), spec["impact_damage"], java_string(spec["spawn_target"]), spec["first_spawn_chance"], spec["second_spawn_chance"], spec["first_spawn_count"], spec["second_spawn_count"], java_string(spec["projectile_item"]), str(spec["incubating_egg"]).lower(), spec["hatch_ticks"], spec["hatch_chance"], spec["hatch_chance_on_moss"], spec["hatch_stages"], java_string(spec["hatch_target"]))
        )
    lines += ["    };", "", "    public static final ItemSpec[] ITEMS = new ItemSpec[] {"]
    for spec in items:
        lines.append(
            "        new ItemSpec(%s, %d, %d, %d, %.5ff, %s, %s, %s, %s, %.5ff, %s, %d, %s, %s, %s, %s),"
            % (java_string(spec["id"]), spec["stack"], spec["durability"], spec["nutrition"], spec["saturation"], java_string(spec["icon"]), java_string(spec["block_target"]), java_string(spec["entity_target"]), java_string(spec["projectile_entity"]), spec["attack_damage"], str(spec["hand_equipped"]).lower(), spec["enchantability"], java_string(spec["bucket_entity"]), str(spec["bucket_only_baby"]).lower(), str(spec["bucket_places_water"]).lower(), str(spec["fish_flask"]).lower())
        )
    lines += ["    };", "", "    public static final BlockSpec[] BLOCKS = new BlockSpec[] {"]
    for spec in blocks:
        lines.append(
            "        new BlockSpec(%s, %s, %s, %s, %.5ff, %.5ff, %.5ff, %s, %d, %d, %d, %d, %s, %s, %s, %s, %d, %d, %s),"
            % (
                java_string(spec["id"]),
                java_string(spec["texture"]),
                java_string(spec["model_parent"]),
                str(spec["no_collision"]).lower(),
                spec["hardness"],
                spec["resistance"],
                spec["friction"],
                str(spec["placeable"]).lower(),
                spec["segment_index"],
                spec["segment_count"],
                spec["tick_min"],
                spec["tick_max"],
                str(spec["giant_puya"]).lower(),
                str(spec["pebasiconcha_eggs"]).lower(),
                str(spec["slime_trail"]).lower(),
                str(spec["egg_block"]).lower(),
                spec["crack_stages"],
                spec["age_stages"],
                java_string_array(spec.get("texture_stages", [spec["texture"]])),
            )
        )
    lines += ["    };", "", "    public static final Map<String, ModelSpec> MODELS = new LinkedHashMap<>();", "    static {"]
    for entity_id, info in sorted(models.items()):
        lines.append(
            "        MODELS.put(%s, new ModelSpec(%s, %s, %s, %s, %s, %s, %s, %s));"
            % (
                java_string(entity_id),
                java_string(info["model"]),
                java_string(info["baby_model"]),
                java_string(info["texture"]),
                java_string(info["animation"]),
                java_string(info["idle_animation"]),
                java_string(info["walk_animation"]),
                java_string_array(info["textures"]),
                java_string_array(info["baby_textures"]),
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
        "        return MODELS.getOrDefault(id, new ModelSpec(\"geo/fallback.geo.json\", \"geo/fallback.geo.json\", \"textures/entity/fallback.png\", \"animations/fallback.animation.json\", \"\", \"\", new String[] {\"textures/entity/fallback.png\"}, new String[] {\"textures/entity/fallback.png\"}));",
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
        description = next((value.get("description", {}) for value in document.values() if isinstance(value, dict)), {})
        raw_id = description.get("identifier", path.stem)
        recipe_id = identifier_path(raw_id)
        (target_root / (recipe_id + ".json")).write_text(json.dumps(recipe, indent=2) + "\n", encoding="utf-8")
        converted += 1
    return converted, skipped


def convert_block_loot_tables() -> tuple[int, int]:
    target_root = RES / "data" / MOD_ID / "loot_tables" / "blocks"
    target_root.mkdir(parents=True, exist_ok=True)
    converted = 0
    skipped = 0
    source_root = BP / "loot_tables" / "blocks"
    for path in sorted(source_root.glob("*.json")):
        source = load_json(path)
        pools = []
        for pool in source.get("pools", []):
            entries = []
            for entry in pool.get("entries", []):
                if entry.get("type") != "item":
                    continue
                raw_item = entry.get("name")
                if not isinstance(raw_item, str):
                    continue
                converted_entry: dict[str, Any] = {
                    "type": "minecraft:item",
                    "name": convert_item_reference(raw_item),
                }
                weight = entry.get("weight")
                if isinstance(weight, int) and weight > 0:
                    converted_entry["weight"] = weight
                functions = []
                for function in entry.get("functions", []):
                    if function.get("function") == "set_count":
                        count = function.get("count", 1)
                        if isinstance(count, dict):
                            count = {
                                "type": "minecraft:uniform",
                                "min": count.get("min", 1),
                                "max": count.get("max", count.get("min", 1)),
                            }
                        functions.append({"function": "minecraft:set_count", "count": count})
                if functions:
                    converted_entry["functions"] = functions
                entries.append(converted_entry)
            if entries:
                pools.append({"rolls": pool.get("rolls", 1), "entries": entries})
        if not pools:
            skipped += 1
            continue
        output = {"type": "minecraft:block", "pools": pools}
        (target_root / path.name).write_text(json.dumps(output, indent=2) + "\\n", encoding="utf-8")
        converted += 1
    return converted, skipped


BIOME_TAG_MAP = {
    "savanna": ["minecraft:savanna", "minecraft:savanna_plateau", "minecraft:windswept_savanna"],
    "roofed": ["minecraft:dark_forest"],
    "roofed_forest": ["minecraft:dark_forest"],
    "forest": ["minecraft:forest", "minecraft:flower_forest"],
    "birch_forest": ["minecraft:birch_forest", "minecraft:old_growth_birch_forest"],
    "beach": ["minecraft:beach", "minecraft:snowy_beach"],
    "jungle": ["minecraft:jungle", "minecraft:sparse_jungle", "minecraft:bamboo_jungle"],
    "taiga": ["minecraft:taiga", "minecraft:snowy_taiga", "minecraft:old_growth_pine_taiga", "minecraft:old_growth_spruce_taiga"],
    "desert": ["minecraft:desert"],
    "plains": ["minecraft:plains", "minecraft:sunflower_plains"],
    "river": ["minecraft:river", "minecraft:frozen_river"],
    "ocean": ["minecraft:ocean", "minecraft:cold_ocean", "minecraft:lukewarm_ocean", "minecraft:warm_ocean", "minecraft:frozen_ocean"],
    "deep_ocean": ["minecraft:deep_ocean", "minecraft:deep_cold_ocean", "minecraft:deep_lukewarm_ocean", "minecraft:deep_frozen_ocean"],
    "swamp": ["minecraft:swamp", "minecraft:mangrove_swamp"],
    "mesa": ["minecraft:badlands", "minecraft:eroded_badlands", "minecraft:wooded_badlands"],
    "badlands": ["minecraft:badlands", "minecraft:eroded_badlands", "minecraft:wooded_badlands"],
    "mountain": ["minecraft:meadow", "minecraft:grove", "minecraft:snowy_slopes", "minecraft:jagged_peaks", "minecraft:frozen_peaks", "minecraft:stony_peaks"],
    "extreme_hills": ["minecraft:meadow", "minecraft:grove", "minecraft:snowy_slopes", "minecraft:jagged_peaks", "minecraft:frozen_peaks", "minecraft:stony_peaks"],
    "ice": ["minecraft:snowy_plains", "minecraft:ice_spikes", "minecraft:snowy_taiga", "minecraft:frozen_peaks", "minecraft:jagged_peaks"],
    "mushroom_island": ["minecraft:mushroom_fields"],
    "mushroom": ["minecraft:mushroom_fields"],
}


def collect_biome_values(node: Any) -> set[str]:
    found: set[str] = set()
    if isinstance(node, dict):
        if node.get("test") == "has_biome_tag" and isinstance(node.get("value"), str):
            found.add(node["value"])
        for value in node.values():
            found.update(collect_biome_values(value))
    elif isinstance(node, list):
        for value in node:
            found.update(collect_biome_values(value))
    return found


def convert_spawn_rules(entity_ids: set[str]) -> tuple[int, int]:
    tag_root = RES / "data" / MOD_ID / "tags" / "worldgen" / "biome"
    modifier_root = RES / "data" / MOD_ID / "forge" / "biome_modifier"
    tag_root.mkdir(parents=True, exist_ok=True)
    modifier_root.mkdir(parents=True, exist_ok=True)
    converted = 0
    skipped = 0
    for path in sorted((BP / "spawn_rules").glob("*.json")):
        document = load_json(path).get("minecraft:spawn_rules", {})
        raw_id = document.get("description", {}).get("identifier")
        if not raw_id:
            skipped += 1
            continue
        entity_id = identifier_path(raw_id)
        if entity_id not in entity_ids:
            skipped += 1
            continue
        for rule_index, condition in enumerate(document.get("conditions", [])):
            biome_values = collect_biome_values(condition.get("minecraft:biome_filter", []))
            biome_ids = sorted({biome for value in biome_values for biome in BIOME_TAG_MAP.get(value, [])})
            if not biome_ids:
                skipped += 1
                continue
            weight = int(condition.get("minecraft:weight", {}).get("default", 10))
            herd = condition.get("minecraft:herd", {})
            minimum = int(herd.get("min_size", 1))
            maximum = int(herd.get("max_size", max(1, minimum)))
            tag_name = f"spawn_{entity_id}_{rule_index}"
            (tag_root / f"{tag_name}.json").write_text(
                json.dumps({"replace": False, "values": biome_ids}, indent=2) + "\n",
                encoding="utf-8",
            )
            modifier = {
                "type": "forge:add_spawns",
                "biomes": f"#{MOD_ID}:{tag_name}",
                "spawners": [{
                    "type": f"{MOD_ID}:{entity_id}",
                    "weight": max(1, weight),
                    "minCount": max(1, minimum),
                    "maxCount": max(1, maximum),
                }],
            }
            (modifier_root / f"{tag_name}.json").write_text(json.dumps(modifier, indent=2) + "\n", encoding="utf-8")
            converted += 1
    return converted, skipped


def generate_item_models(items: list[dict[str, Any]], entities: list[dict[str, Any]], blocks: list[dict[str, Any]]) -> int:
    model_root = RES / "assets" / MOD_ID / "models" / "item"
    model_root.mkdir(parents=True, exist_ok=True)
    texture_data = load_json(RP / "textures" / "item_texture.json").get("texture_data", {})
    generated = 0
    for spec in items:
        icon_key = spec.get("icon", spec["id"])
        entry = texture_data.get(icon_key, {})
        texture_value = entry.get("textures", f"textures/items/{spec['id']}") if isinstance(entry, dict) else f"textures/items/{spec['id']}"
        if isinstance(texture_value, list):
            texture_value = texture_value[0] if texture_value else f"textures/items/{spec['id']}"
        if not isinstance(texture_value, str):
            texture_value = f"textures/items/{spec['id']}"
        relative = texture_value.removeprefix("textures/").removesuffix(".png")
        candidate = RES / "assets" / MOD_ID / "textures" / (relative + ".png")
        if not candidate.exists():
            candidate = RES / "assets" / MOD_ID / "textures" / "items" / (spec["id"] + ".png")
            relative = "items/" + spec["id"]
        if not candidate.exists():
            continue
        model = {"parent": "minecraft:item/generated", "textures": {"layer0": f"{MOD_ID}:{relative}"}}
        (model_root / (spec["id"] + ".json")).write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
        generated += 1
    for entity in entities:
        if entity.get("spawnable"):
            egg_id = entity["id"] + "_spawn_egg"
            (model_root / (egg_id + ".json")).write_text(
                json.dumps({"parent": "minecraft:item/template_spawn_egg"}, indent=2) + "\n",
                encoding="utf-8",
            )
            generated += 1
    for block in blocks:
        if block.get("placeable"):
            texture = f"{MOD_ID}:{block['texture'].removeprefix('textures/').removesuffix('.png')}"
            (model_root / (block["id"] + ".json")).write_text(
                json.dumps({"parent": "minecraft:item/generated", "textures": {"layer0": texture}}, indent=2) + "\n",
                encoding="utf-8",
            )
            generated += 1
    return generated


def resolve_block_texture(texture_key: str, terrain_data: dict[str, Any]) -> str:
    entry = terrain_data.get(texture_key, {})
    value = entry.get("textures", f"textures/blocks/{texture_key}") if isinstance(entry, dict) else f"textures/blocks/{texture_key}"
    if isinstance(value, list):
        value = value[0] if value else f"textures/blocks/{texture_key}"
    relative = str(value).removeprefix("textures/").removesuffix(".png")
    candidate = RES / "assets" / MOD_ID / "textures" / (relative + ".png")
    if candidate.exists():
        return "textures/" + relative + ".png"
    matches = list((RES / "assets" / MOD_ID / "textures").rglob(texture_key + ".png"))
    if matches:
        return "textures/" + matches[0].relative_to(RES / "assets" / MOD_ID / "textures").as_posix()
    return "textures/entity/fallback.png"


def convert_geo_geometry(geometry: dict[str, Any], material_textures: dict[str, str], fallback_texture: str) -> dict[str, Any]:
    description = geometry.get("description", {})
    texture_width = max(1, int(description.get("texture_width", 64)))
    texture_height = max(1, int(description.get("texture_height", 64)))
    textures: dict[str, str] = {"particle": f"{MOD_ID}:{fallback_texture.removeprefix('textures/').removesuffix('.png')}"}
    material_slots: dict[str, str] = {}
    for index, (material_name, texture_path) in enumerate(material_textures.items()):
        slot = f"mat{index}"
        relative = texture_path.removeprefix("textures/").removesuffix(".png")
        textures[slot] = f"{MOD_ID}:{relative}"
        material_slots[material_name] = "#" + slot
    textures.setdefault("all", next(iter(textures.values())))

    elements = []
    for bone in geometry.get("bones", []):
        for cube in bone.get("cubes", []):
            origin = cube.get("origin", [0, 0, 0])
            size = cube.get("size", [0, 0, 0])
            inflate = float(cube.get("inflate", 0.0))
            from_pos = [max(0.0, min(16.0, float(origin[i]) + 8.0 - inflate)) for i in range(3)]
            to_pos = [max(0.0, min(16.0, float(origin[i]) + float(size[i]) + 8.0 + inflate)) for i in range(3)]
            for axis in range(3):
                if abs(to_pos[axis] - from_pos[axis]) < 0.01:
                    to_pos[axis] = min(16.0, from_pos[axis] + 0.01)
                    if abs(to_pos[axis] - from_pos[axis]) < 0.01:
                        from_pos[axis] = max(0.0, to_pos[axis] - 0.01)

            uv_data = cube.get("uv", [0, 0])
            faces: dict[str, Any] = {}
            face_names = ("north", "south", "east", "west", "up", "down")
            default_uv = uv_data if isinstance(uv_data, list) and len(uv_data) >= 2 else [0, 0]
            for face in face_names:
                face_data = uv_data.get(face) if isinstance(uv_data, dict) else None
                if isinstance(face_data, dict):
                    uv = face_data.get("uv", default_uv)
                    uv_size = face_data.get("uv_size", [1, 1])
                    material_name = face_data.get("material_instance", "all")
                    texture_ref = material_slots.get(material_name, "#all")
                else:
                    uv = default_uv
                    if face in ("north", "south"):
                        uv_size = [size[0], size[1]]
                    elif face in ("east", "west"):
                        uv_size = [size[2], size[1]]
                    else:
                        uv_size = [size[0], size[2]]
                    texture_ref = "#all"
                if not isinstance(uv, list) or len(uv) < 2:
                    uv = [0, 0]
                if not isinstance(uv_size, list) or len(uv_size) < 2:
                    uv_size = [1, 1]
                faces[face] = {
                    "uv": [float(uv[0]), float(uv[1]), float(uv[0]) + float(uv_size[0]), float(uv[1]) + float(uv_size[1])],
                    "texture": texture_ref,
                }

            element: dict[str, Any] = {"from": from_pos, "to": to_pos, "faces": faces}
            rotation = cube.get("rotation")
            pivot = cube.get("pivot", bone.get("pivot", [0, 0, 0]))
            if isinstance(rotation, list) and len(rotation) == 3:
                axes = ["x", "y", "z"]
                nonzero = [(axis, float(value)) for axis, value in zip(axes, rotation) if abs(float(value)) > 0.001]
                if len(nonzero) == 1:
                    axis, angle = nonzero[0]
                    element["rotation"] = {
                        "origin": [float(pivot[i]) + 8.0 for i in range(3)],
                        "axis": axis,
                        "angle": max(-45.0, min(45.0, angle)),
                        "rescale": False,
                    }
            elements.append(element)

    if not elements:
        return {"parent": "minecraft:block/cube_all", "textures": {"all": textures["particle"]}}
    return {
        "parent": "minecraft:block/block",
        "textures": textures,
        "elements": elements,
        "gui_light": "side",
    }


def generate_block_models(blocks: list[dict[str, Any]]) -> int:
    asset_root = RES / "assets" / MOD_ID
    model_root = asset_root / "models" / "block"
    blockstate_root = asset_root / "blockstates"
    model_root.mkdir(parents=True, exist_ok=True)
    blockstate_root.mkdir(parents=True, exist_ok=True)

    terrain_data = load_json(RP / "textures" / "terrain_texture.json").get("texture_data", {})
    source_by_id: dict[str, dict[str, Any]] = {}
    for source_path in (BP / "blocks").glob("*.json"):
        block_document = load_json(source_path).get("minecraft:block", {})
        raw_id = block_document.get("description", {}).get("identifier")
        if raw_id:
            source_by_id[identifier_path(raw_id)] = block_document

    geometry_by_id: dict[str, dict[str, Any]] = {}
    for geometry_path in (RP / "models" / "blocks").glob("*.geo.json"):
        geometries = load_json(geometry_path).get("minecraft:geometry", [])
        if isinstance(geometries, dict):
            geometries = [geometries]
        for geometry in geometries:
            identifier = geometry.get("description", {}).get("identifier")
            if identifier:
                geometry_by_id[identifier] = geometry

    count = 0
    for spec in blocks:
        block_id = spec["id"]
        fallback = spec["texture"]
        source = source_by_id.get(block_id, {})
        components = source.get("components", {})
        material_instances = components.get("minecraft:material_instances", {})
        material_textures: dict[str, str] = {}
        for material_name, material_data in material_instances.items():
            if isinstance(material_data, dict) and material_data.get("texture"):
                material_textures[material_name] = resolve_block_texture(str(material_data["texture"]), terrain_data)

        default_texture = resolve_block_texture(
            next(iter(material_instances.values())).get("texture", block_id)
            if material_instances and isinstance(next(iter(material_instances.values())), dict)
            else block_id,
            terrain_data,
        )

        if spec["giant_puya"]:
            variants = {}
            for part in range(spec["segment_count"]):
                geometry = geometry_by_id.get(f"geometry.boh.puya_giant_{part}")
                if geometry:
                    model = convert_geo_geometry(geometry, material_textures, default_texture)
                else:
                    model = {"parent": "minecraft:block/cross", "textures": {"cross": f"{MOD_ID}:{default_texture.removeprefix('textures/').removesuffix('.png')}"}}
                model_name = f"{block_id}_part_{part}"
                (model_root / (model_name + ".json")).write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
                variants[f"part={part}"] = {"model": f"{MOD_ID}:block/{model_name}"}
            (blockstate_root / (block_id + ".json")).write_text(json.dumps({"variants": variants}, indent=2) + "\n", encoding="utf-8")
            count += 1
            continue

        geo_name = str(components.get("minecraft:geometry", ""))
        geometry = geometry_by_id.get(geo_name)
        if spec["egg_block"]:
            stage_textures = spec.get("texture_stages", [fallback])
            variants = {}
            age_values = range(max(1, spec["age_stages"])) if spec["age_stages"] > 0 else [None]
            for crack_stage, texture_path in enumerate(stage_textures[:max(1, spec["crack_stages"])]):
                relative = texture_path.removeprefix("textures/").removesuffix(".png")
                model_name = f"{block_id}_crack_{crack_stage}"
                model = {"parent": "minecraft:block/cube_all", "textures": {"all": f"{MOD_ID}:{relative}"}}
                (model_root / (model_name + ".json")).write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
                for age in age_values:
                    key = f"crack_stage={crack_stage}"
                    if age is not None:
                        key += f",age={age}"
                    variants[key] = {"model": f"{MOD_ID}:block/{model_name}"}
            (blockstate_root / (block_id + ".json")).write_text(json.dumps({"variants": variants}, indent=2) + "\n", encoding="utf-8")
            count += 1
            continue

        if spec["pebasiconcha_eggs"] or spec["slime_trail"]:
            height = 0.6 if spec["slime_trail"] else 2.0
            model = {
                "parent": "minecraft:block/block",
                "textures": {"all": f"{MOD_ID}:{fallback.removeprefix('textures/').removesuffix('.png')}", "particle": f"{MOD_ID}:{fallback.removeprefix('textures/').removesuffix('.png')}"},
                "elements": [{
                    "from": [0, 0, 0],
                    "to": [16, height, 16],
                    "faces": {
                        "up": {"texture": "#all"},
                        "down": {"texture": "#all"},
                        "north": {"texture": "#all"},
                        "south": {"texture": "#all"},
                        "east": {"texture": "#all"},
                        "west": {"texture": "#all"},
                    },
                }],
            }
        elif "cross" in geo_name or spec["model_parent"] == "minecraft:block/cross":
            texture = f"{MOD_ID}:{fallback.removeprefix('textures/').removesuffix('.png')}"
            model = {"parent": "minecraft:block/cross", "textures": {"cross": texture, "particle": texture}}
        elif geometry:
            model = convert_geo_geometry(geometry, material_textures, default_texture)
        else:
            texture = f"{MOD_ID}:{fallback.removeprefix('textures/').removesuffix('.png')}"
            model = {"parent": "minecraft:block/cube_all", "textures": {"all": texture}}

        (model_root / (block_id + ".json")).write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")
        if spec["pebasiconcha_eggs"]:
            variants = {f"age={index}": {"model": f"{MOD_ID}:block/{block_id}"} for index in range(6)}
        else:
            variants = {"": {"model": f"{MOD_ID}:block/{block_id}"}}
        (blockstate_root / (block_id + ".json")).write_text(json.dumps({"variants": variants}, indent=2) + "\n", encoding="utf-8")
        count += 1
    return count


def convert_entity_sounds() -> int:
    source_path = RP / "sounds.json"
    if not source_path.exists():
        return 0
    source = load_json(source_path)
    bedrock_source = RES / "assets" / MOD_ID / "bedrock_source"
    bedrock_source.mkdir(parents=True, exist_ok=True)
    shutil.copy2(source_path, bedrock_source / "sounds.json")
    output: dict[str, Any] = {}
    entity_data = source.get("entity_sounds", {}).get("entities", {})
    sound_root = RP / "sounds"
    for entity_id, entity_spec in entity_data.items():
        for event_name, event_spec in entity_spec.get("events", {}).items():
            sound_id = event_spec if isinstance(event_spec, str) else (event_spec or {}).get("sound")
            if not isinstance(sound_id, str) or not sound_id:
                continue
            candidates = [
                sound_root / (sound_id.replace(".", "/") + ".ogg"),
                sound_root / (sound_id + ".ogg"),
                sound_root / (sound_id.replace(".", "_") + ".ogg"),
            ]
            sound_file = next((candidate for candidate in candidates if candidate.exists()), None)
            if sound_file is None:
                leaf = sound_id.rsplit(".", 1)[-1] + ".ogg"
                matches = list(sound_root.rglob(leaf)) if sound_root.exists() else []
                if len(matches) == 1:
                    sound_file = matches[0]
            if sound_file is None:
                continue
            relative = sound_file.relative_to(sound_root).with_suffix("").as_posix()
            entity_path = identifier_path(entity_id)
            output[f"entity.{entity_path}.{event_name.replace('.', '_')}"] = {
                "category": "hostile" if "maip" in entity_path or "majungasaurus" in entity_path else "neutral",
                "sounds": [{"name": f"{MOD_ID}:{relative}", "type": "file"}],
            }
    if output:
        (RES / "assets" / MOD_ID / "sounds.json").write_text(json.dumps(output, indent=2) + "\n", encoding="utf-8")
    return len(output)


def convert_loot_tables() -> tuple[int, int]:
    target_root = RES / "data" / MOD_ID / "loot_tables" / "entities"
    target_root.mkdir(parents=True, exist_ok=True)
    converted = 0
    skipped = 0
    for path in sorted((BP / "loot_tables" / "entities").glob("*.json")):
        source = load_json(path)
        pools = []
        for pool in source.get("pools", []):
            entries = []
            for entry in pool.get("entries", []):
                if entry.get("type") != "item":
                    continue
                raw_item = entry.get("name")
                if not isinstance(raw_item, str):
                    continue
                item_id = identifier_path(raw_item)
                if item_id in EXCLUDED_ITEM_IDS:
                    continue
                converted_entry: dict[str, Any] = {
                    "type": "minecraft:item",
                    "name": convert_item_reference(raw_item),
                }
                weight = entry.get("weight")
                if isinstance(weight, int) and weight > 0:
                    converted_entry["weight"] = weight
                functions = []
                for function in entry.get("functions", []):
                    function_name = function.get("function")
                    if function_name == "set_count":
                        count = function.get("count", 1)
                        if isinstance(count, dict):
                            minimum = count.get("min", 1)
                            maximum = count.get("max", minimum)
                            count_provider: Any = {
                                "type": "minecraft:uniform",
                                "min": minimum,
                                "max": maximum,
                            }
                        else:
                            count_provider = count
                        functions.append({
                            "function": "minecraft:set_count",
                            "count": count_provider,
                        })
                    elif function_name == "looting_enchant":
                        functions.append({
                            "function": "minecraft:enchanted_count",
                            "count": function.get("count", 1),
                        })
                if functions:
                    converted_entry["functions"] = functions
                entries.append(converted_entry)
            if not entries:
                continue
            rolls = pool.get("rolls", 1)
            if isinstance(rolls, dict):
                rolls = {
                    "type": "minecraft:uniform",
                    "min": rolls.get("min", 1),
                    "max": rolls.get("max", rolls.get("min", 1)),
                }
            output_pool: dict[str, Any] = {"rolls": rolls, "entries": entries}
            if isinstance(pool.get("conditions"), list):
                translated_conditions = []
                for condition in pool["conditions"]:
                    if condition.get("condition") == "random_chance":
                        translated_conditions.append({
                            "condition": "minecraft:random_chance",
                            "chance": condition.get("chance", 1.0),
                        })
                if translated_conditions:
                    output_pool["conditions"] = translated_conditions
            pools.append(output_pool)
        if not pools:
            skipped += 1
            continue
        output = {
            "type": "minecraft:entity",
            "pools": pools,
        }
        (target_root / path.name).write_text(json.dumps(output, indent=2) + "\n", encoding="utf-8")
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
    item_model_count = generate_item_models(items, entities, blocks)
    block_model_count = generate_block_models(blocks)
    spawn_count, skipped_spawn_rules = convert_spawn_rules({spec["id"] for spec in entities})
    sound_event_count = convert_entity_sounds()
    loot_count, skipped_loot_tables = convert_loot_tables()
    block_loot_count, skipped_block_loot_tables = convert_block_loot_tables()
    recipe_count, skipped_recipes = convert_recipes()

    catalog = {
        "minecraft_target": "1.20.1",
        "forge_target": "47.4.28",
        "source_pack_version": "1.2.0",
        "entity_count": len(entities),
        "item_count": len(items),
        "block_count": len(blocks),
        "block_models_generated": block_model_count,
        "mapped_render_entities": len(models),
        "geometry_models": len(list((RP / "models").rglob("*.geo.json"))),
        "textures_copied": texture_count,
        "animations_copied": animation_count,
        "sounds_copied": sound_count,
        "sound_events_converted": sound_event_count,
        "loot_tables_converted": loot_count,
        "loot_tables_skipped": skipped_loot_tables,
        "block_loot_tables_converted": block_loot_count,
        "block_loot_tables_skipped": skipped_block_loot_tables,
        "item_models_generated": item_model_count,
        "spawn_rules_converted": spawn_count,
        "spawn_rules_skipped": skipped_spawn_rules,
        "recipes_converted": recipe_count,
        "recipes_skipped": skipped_recipes,
        "excluded_restricted_items": sorted(EXCLUDED_ITEM_IDS),
    }
    (asset_root / "port_catalog.json").write_text(json.dumps(catalog, indent=2) + "\n", encoding="utf-8")
    print(json.dumps(catalog, indent=2))


if __name__ == "__main__":
    main()
