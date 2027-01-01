# Beasts of the Horizon

Forge port target: Minecraft 1.20.1, Forge 47.4.28, Java 17.

## Build

Use Gradle 8.8 with Java 17:

```text
gradle --no-daemon build
```

Run the development client:

```text
gradle runClient
```

The GitHub Actions build runs on Windows Server 2022, uses Java 17 and Gradle 8.8, builds the mod and uploads the reobfuscated JAR as the `boh-forge-1.20.1` artifact.

## Content registry

The Forge branch registers all 27 creature identifiers from the source pack, a spawn egg for each creature, the source item catalogue and all 18 source block identifiers.

Entity implementations are grouped into shared ground, flying and aquatic foundations, with dedicated entity classes for species whose behavior requires additional state and logic. Rendering uses a shared procedural model for many species and dedicated renderers/models where implemented.

## Ported behavior and systems

Implemented behavior currently includes:

- Dodo feeding, foraging, taming, nighttime rest, threat avoidance and egg laying.
- Anurognathus canopy rest, flower feeding/pollination, age stages and movement parity.
- Ichtyornis fishing/perching, age and egg/spawn behavior.
- Gallimimus burrowing, threat response, counterattacks and rider gliding.
- Horseshoe crab staged burrowing, age-dependent dimensions and spawn habitats.
- Pebasiconcha shell defense and climbing.
- Huehuecanauhtlus irrigation, ground riding, dash/spit abilities and egg breeding.
- Hutaraptor rider gliding.
- Baluar shoulder riding/gliding, inventory theft, age stages and egg laying.
- Thylacine pack anger and prey selection.
- Dunkleosteus prey filtering, grab cooldown, age stages and breeding.
- Gran Alca amphibious movement, hunting, threat response, night rest, chest inventory and egg breeding.
- Palaeoniscum schooling, life cycle, variants, breeding and bucket interactions.
- Majungasaurus day/night hunting, sleep/wake and stalking behavior.
- Archelon color-variant data, breeding egg placement and variant-specific loot.
- Slovenicus growth and color-variant weights.
- Cattail, Leefructus, Puya and Giant Puya block behavior and natural generation.
- Source-aligned species loot tables and restored crafting recipes.

Some source behavior-controller timing, visual animation and interaction details are still approximations and require further parity work.

## Asset policy

The original Bedrock resource pack remains in `BOH_v1_2_release` as source/reference material. Its distribution rights have not been established, so original resource-pack textures, models and sounds are not copied into the Forge runtime resources.

The Forge mod currently uses vanilla placeholders for several entity and item textures. Some entities persist their source color-variant state, but distinct original variant textures are not yet bundled. The Windows CI checks that no Forge texture is byte-identical to a texture in the source resource pack.

## Verification and remaining work

A successful GitHub Actions build proves that the Forge project compiled, reobfuscated and packaged a JAR. It does not prove that every entity behaves correctly in a live Minecraft world.

Natural spawn distribution, long-running lifecycle behavior, riding/inventory interactions, breeding/hatching, hitboxes, world generation and visual behavior still need owner in-game QA. Do not treat an unmerged branch, successful compile or placeholder renderer as completed feature parity.

## Dedicated species port wave 1

The first dedicated conversion wave replaces generic registrations for Stenonichus, Diplocaulus and Sabertooth Salmon with species-specific entity classes.

- Stenonichus: dedicated 20 HP / 16 damage predator, 3 persisted variants, source-filtered prey selection, adult sword/axe pickup, water avoidance, fall-damage immunity, 70-80 second rest scheduling, wake-on-threat/water/weather, roar pose and thunderstorm response. Breeding drops the existing throwable Stenonichus egg item instead of spawning a live juvenile.
- Diplocaulus: dedicated amphibious navigation and land movement, seek nearby water, source-rate land rest, lava damage, 9 persisted variants, 1,200-tick baby growth/feeding and same-species breeding.
- Sabertooth Salmon: dedicated 6-way weighted variant state, axolotl avoidance, aquatic schooling and juvenile parent-follow, walk/hop movement on land, source target filtering, five-second chase-to-charged strike cycle, 1,200-tick baby growth/feeding and same-species breeding.

The three species now have dedicated registry types, attributes and natural-spawn conditions. Existing spawn eggs / buckets are retained, and the source Stenonichus egg item now drops from breeding and hatches through the existing egg projectile. The procedural model already provides Diplocaulus head lobes and Sabertooth Salmon teeth; this wave adds state-driven poses. No Bedrock RP model, texture or sound files are copied into Forge runtime assets.

The porting checklist and parity rules are documented in [PORTING_METHOD.md](PORTING_METHOD.md). This wave is source-driven but not a claim of exact parity: Stenonichus storm shelter/equipment selection is partial, Diplocaulus freezing damage and exact underwater movement are outstanding, Sabertooth flock cohesion/separation and exact movement timing are approximated, and all three still require in-game spawn, egg/bucket, growth, breeding, model and combat QA.
