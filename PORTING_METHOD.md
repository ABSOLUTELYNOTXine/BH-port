# BH creature porting method

Target: Minecraft 1.20.1, Forge 47.4.28, Java 17.

This is the repeatable workflow for bringing each creature from the bundled Bedrock behavior/resource pack into the Forge implementation. The source pack is reference material, not a runtime dependency.

## 1. Source audit

For each creature, collect and record:

- BP entity identifier, component values and component groups.
- Event handlers, entity properties, spawn initialization and age transitions.
- Goal/target priorities, target filters, movement/navigation and environment sensors.
- Interactions, tame/breed/feed rules, equipment, inventory, buckets and item drops.
- Spawn-rule biome tags, height filters, light filters, herd sizes and density caps.
- Loot table, egg item/projectile behavior and breeding offspring.
- RP geometry, part names, render controllers, animation clips and animation states as visual references only.

Do not infer missing behavior from the creature's name. If a source rule cannot be represented in Forge or depends on an unavailable entity/block, record the gap instead of silently inventing a replacement.

## 2. Decide the class boundary

Use shared bases only for behavior that is actually shared and can remain correct for every subclass. Typical shared concerns are common movement plumbing, persistent variant state, baby growth, generic item matching and save/load helpers.

Use a dedicated species class for any species-specific behavior, including prey filters, movement mode changes, environmental reactions, combat state machines, rest behavior, unique interactions or lifecycle rules. Avoid growing a generic base into a large collection of species-name conditionals.

Before adding a new base, check whether the current code already has a suitable parent. Keep existing species implementations stable unless the new conversion needs a clearly isolated change.

## 3. Convert behavior

Translate source behavior into explicit Forge server-side state and goals:

1. Register synchronized state only when the client needs to render it.
2. Keep authoritative decisions, timers and damage on the logical server.
3. Persist state that must survive unload/reload.
4. Keep target predicates explicit and exclude invalid targets such as dead entities, self, same-species entities and protected tame animals where appropriate.
5. Keep movement, water/land transitions and navigation consistent with the species' actual environment.
6. Recreate feeding, growth, breeding, offspring and item interactions from source rules.
7. Use cooldowns and bounded searches; avoid scanning the whole world every tick.

When Bedrock's component behavior has no direct Forge equivalent, implement the closest bounded equivalent and document the difference.

## 4. Connect the complete creature

A conversion is not complete just because an entity class exists. Check all of these together:

- Entity registry type and dimensions.
- Attribute registration.
- Spawn placement type and source-aligned biome/height/light/density conditions.
- Spawn egg, bucket or egg item, as applicable.
- Loot tables and offspring/hatching path.
- Client renderer, model layer and model-state poses.
- Variant and baby state synchronization, persistence and rendering.
- Save/load behavior for every custom timer/state.

Do not bundle original Bedrock textures, models, sounds or other resource-pack assets into Forge runtime unless distribution rights are explicitly established. Existing procedural models and separately authored Forge assets are acceptable.

## 5. Verification gate

For each wave:

- Inspect the final diff for accidental changes outside the selected species and shared integration points.
- Build with the repository's Windows Server 2022 / Java 17 / Gradle 8.8 workflow.
- Fix compiler and packaging errors before presenting the wave.
- Report CI success separately from in-game behavior.
- Maintain an explicit in-game QA list for natural spawning, spawn eggs/buckets, dimensions, movement, combat, feeding, age/growth, breeding, unload/reload and visual states.

A successful compile is a packaging gate, not proof of gameplay parity.

## Pilot wave 1: Stenonichus, Diplocaulus, Sabertooth Salmon

| Species | Dedicated code | Source-derived systems | Remaining parity/QA |
|---|---|---|---|
| Stenonichus | `StenonichusEntity` | 3 variants, 20 HP / 16 attack, source-filtered prey, tame/ride/feed, adult sword/axe pickup, avoid water, fall immunity, scheduled rest/wake, roar pose, storm state; breeding lays throwable source egg | Storm shelter, zombie jockey, full gear preference, precise animation/timer parity, distinct variant textures, natural spawn and egg QA |
| Diplocaulus | `DiplocaulusEntity` + `PortedFishEntity` | Amphibious navigation, seek water, land locomotion, source-rate land rest, lava damage, 9 variants, 1,200-tick juvenile stage, food and breeding | Freezing damage, exact underwater/cave navigation, variant textures, live spawn/bucket/growth/breeding QA |
| Sabertooth Salmon | `SabertoothSalmonEntity` + `PortedFishEntity` | 6 weighted variants, axolotl avoidance, parent/school following, amphibious walking/hopping, source target filtering, five-second chase/charged strike, 1,200-tick juvenile stage, food and breeding | Flock cohesion/separation, exact land/water speed transitions, variant textures, live spawn/combat/bucket/growth/breeding QA |
