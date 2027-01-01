# BH creature porting method

Target: Minecraft 1.20.1, Forge 47.4.28, Java 17.

The repository owner supplied `BOH_v1_2_release` as the source addon. Its behavior pack, resource pack, models, animation files, controllers and textures are the authoritative sources for this port.

## 1. Source audit

For each creature, inspect:

- BP entity identifier, component values and component groups.
- Event handlers, entity properties, spawn initialization and age transitions.
- Goal/target priorities, target filters, movement/navigation and environment sensors.
- Interactions, tame/breed/feed rules, equipment, inventory, buckets and item drops.
- Spawn-rule biome tags, height filters, light filters, herd sizes and density caps.
- Loot table, egg item/projectile behavior and breeding offspring.
- RP geometry, texture dimensions and UVs, bone parents and pivots, render controllers, animation clips and animation-controller transitions.

Do not infer missing behavior from a creature's name. If a source rule cannot be represented in Forge or depends on an unavailable entity/block, record the gap instead of silently inventing a replacement.

## 2. Decide the class boundary

Use shared bases only for behavior that is genuinely common and remains correct for every subclass. Typical shared concerns are movement plumbing, synchronized variant state, baby growth, generic item matching and save/load helpers.

Use dedicated entity logic for species-specific behavior such as prey filters, navigation mode changes, environmental reactions, combat state machines, rest behavior, unique interactions and lifecycle rules. Avoid large collections of species-name conditionals in a shared base.

Keep the model/renderer adapter reusable, but feed it each species' own geometry, texture and animation files. A shared loader is not permission to replace individual models with generic placeholder geometry.

## 3. Convert behavior

Translate source behavior into explicit Forge server-side state and goals:

1. Register synchronized state only when the client needs it for rendering.
2. Keep authoritative decisions, timers, targeting and damage on the logical server.
3. Persist state that must survive unload/reload.
4. Keep target predicates explicit and exclude dead entities, self, same-species entities and protected tame animals where appropriate.
5. Keep land/water transitions and navigation consistent with the species' actual environment.
6. Recreate feeding, growth, breeding, offspring and item interactions from source rules.
7. Use cooldowns and bounded searches; avoid scanning the whole world every tick.
8. Map controller states and transition clips to explicit Forge-side state logic. Preserve source blend durations for locomotion and overlays. Record any unsupported controller behavior instead of claiming exact parity.

When Bedrock's component behavior has no direct Forge equivalent, implement the closest bounded equivalent and document the difference.

## 4. Convert original visuals

The source pack is supplied by the repository owner. The original source assets may be carried into this project as inputs to the Forge conversion.

For each creature:

1. Preserve the original geometry JSON, texture PNGs and animation JSON as versioned files.
2. Convert bone names, parent links, parent-relative pivots, cube rotations, inflation, mirror flags and UV coordinates to native Minecraft model parts.
3. Respect the geometry's declared texture width and height. Do not reuse a texture atlas size from another creature.
4. Use separate baby geometry whenever the source supplies it; do not substitute a scaled adult mesh.
5. Evaluate source animation keyframes, interpolation modes and supported Molang expressions against the relevant Forge entity state.
6. Preserve original texture variants and connect the entity's persisted variant value to the matching texture.
7. Keep source controller JSON files for parity inspection. Forge must translate the required state transitions; the Bedrock runtime itself is not required.

The runtime JAR must not depend on Bedrock's engine, controller runtime or resource-pack loader.

## 5. Connect the complete creature

A conversion is not complete just because an entity class exists. Check all of these together:

- Entity registry type and dimensions.
- Attribute registration.
- Spawn placement type and source-aligned biome/height/light/density conditions.
- Spawn egg, bucket or egg item, as applicable.
- Loot tables and offspring/hatching path.
- Client renderer, model layers and model-state poses.
- Variant and baby state synchronization, persistence and rendering.
- Save/load behavior for every custom timer/state.
- Original geometry, texture, animation and variant assets are present in the built JAR.

## 6. Verification gate

For each wave:

- Inspect the final diff for accidental changes outside the selected species and shared integration points.
- Compare copied source assets against the owner-provided addon files using SHA-256.
- Parse every bundled geometry and animation JSON file.
- Build with the repository's Windows Server 2022 / Java 17 / Gradle 8.8 workflow.
- Fix compiler and packaging errors before presenting the wave.
- Inspect the actual JAR contents after CI uploads the artifact.
- Report CI success separately from in-game behavior.
- Maintain an in-game QA list for natural spawning, spawn eggs/buckets, dimensions, movement, combat, feeding, age/growth, breeding, unload/reload and visual states.

A successful compile and asset check are packaging gates, not proof of gameplay or visual parity.

## Pilot wave 1: Stenonichus, Diplocaulus, Sabertooth Salmon

| Species | Source visuals | Implemented behavior | Remaining parity / QA |
|---|---|---|---|
| Stenonichus | Original adult and baby geometry, all six original textures, adult and baby animation clips with timed sound events, original sleep particle and head locator | 3 variants, 20 HP / 16 attack, source prey family and follow range, inherited taming/feeding, zombie-only baby jockey, water avoidance and door navigation, fall immunity, scheduled rest/wake, source zzz particle cadence, timed step/attack/roar sounds, thunderstorm shelter, eating/healing, egg-based breeding, 1–7 breeding XP and 1–3 player-kill XP | Model scale/orientation and collision-box QA; live spawn, breeding, eating, jockey, particle placement and combat QA. Adult player riding and source equipment pickup are intentionally not implemented because the source only defines a zombie passenger for babies. |
| Diplocaulus | Original 64x64 geometry, all 9 original textures, source animation clips and custom bucket item texture | Amphibious navigation, land movement, seek water, land rest/wake transition, lava and cold/snowy-biome damage, 9 variants, source empty death loot, custom bucket capture, 1,200-tick baby growth/feeding, same-species breeding, 1–5 breeding XP and 1–3 player-kill XP | Exact underwater/cave navigation; visual, spawn, bucket, growth and breeding QA. Main locomotion/rest transitions use source blend durations. |
| Sabertooth Salmon | Original adult and baby geometry, all 7 original textures, adult and baby animation clips with timed attack sound event, custom bucket/head/Harpoon item textures | 6 weighted variants, axolotl avoidance, source prey filters and hurt-by alerts, aquatic movement, source land skip and move-to-water behavior, surface leaps, five-second chase/charged strike, juvenile parent following, 4–8 member schooling with source neighborhood/separation rules, custom bucket capture, 1,200-tick baby growth/feeding and breeding, 1–3 player-kill XP | Flock tuning against live group behavior; visual, spawn, combat, bucket, growth and breeding QA. Locomotion and attack blends use source controller durations. |
