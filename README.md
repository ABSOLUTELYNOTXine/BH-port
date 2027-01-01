# Beasts of the Horizon

Forge port target: Minecraft 1.20.1, Forge 47.4.28, Java 17.

## Build

Use Java 17 and Gradle 8.8:

```text
gradle --no-daemon build
```

The GitHub Actions workflow builds on Windows Server 2022 and uploads the reobfuscated JAR as `boh-forge-1.20.1`.

## Source assets

`BOH_v1_2_release` is the original addon supplied by the repository owner and is the authoritative source for this port. Its models, animation files, controllers and textures are used directly as the source inputs for the Forge conversion.

The runtime JAR includes the original Stenonichus, Diplocaulus and Sabertooth Salmon geometry JSON, animation JSON and all 22 original variant PNGs. The Windows CI compares every copied file against its source counterpart with SHA-256 and fails if any asset differs. The runtime does not load the Bedrock engine or require Bedrock resource-pack support.

## Rendering implementation

The three species are registered through the Bedrock geometry renderer adapter. Each entity gets its own original geometry file, texture mapping, adult/baby mesh selection where the source contains a baby mesh, and animation set.

- Stenonichus: original adult 128x128 geometry, separate 64x64 baby geometry, three adult textures, three baby textures.
- Diplocaulus: original 64x64 geometry and all nine variant textures.
- Sabertooth Salmon: original adult 128x128 geometry, separate 64x64 baby geometry, six adult textures and the original baby texture.

The geometry adapter converts the original bone hierarchy, parent-relative pivots, cube transforms and UV coordinates into native Minecraft model parts. Render-culling bounds follow each source geometry's visible bounds and offset without altering collision dimensions. The animation adapter reads source keyframes, supported Molang expressions, additive overlays and timed sound-effect keyframes; source clip sounds are played on the client timeline to avoid duplicate server playback. Main-state and overlay changes are crossfaded using source controller blend durations. Stenonichus' original sleep particle and locator are translated to a native Forge particle using the original particle texture and timing. Source item textures are used for the ported egg, claw, feather, buckets, salmon head and Harpoon. The source controller JSON files are preserved in the JAR; their state selection is translated into Forge-side entity/model state logic rather than running the Bedrock controller engine.

## Pilot behavior

### Stenonichus

- Dedicated entity with 20 HP and 16 attack damage.
- Three weighted/persisted color variants.
- Source-filtered prey targeting and inherited taming, feeding and riding behavior.
- Water avoidance, fall-damage immunity and a scheduled rest/wake cycle.
- Roar on target acquisition and a thunderstorm shelter goal.
- Breeding produces the existing throwable Stenonichus egg item and awards 1–7 XP.
- Player kills award 1–3 XP; adult/baby step sounds and attack/roar sounds follow source animation keyframes.

The source equipment-pickup behavior is intentionally not ported.

### Diplocaulus

- Dedicated amphibious entity with 14 HP and nine variants.
- Land/water navigation and movement-control switching.
- Seeks nearby water, rests on land and wakes when disturbed or returning to water.
- Uses the source rest-start, resting and wake animation sequence.
- Takes lava damage and cold/snowy-biome damage.
- Custom 1,200-tick baby growth, feeding and same-species breeding; awards 1–5 XP for breeding and 1–3 XP on player kills.

### Sabertooth Salmon

- Dedicated aquatic entity with 7 HP and six weighted variants.
- Avoids axolotls and targets the source prey types.
- Has an adult chase-to-charged-strike cycle and source attack animations, including the timed attack sound keyframe.
- Player kills award 1–3 XP.
- Uses adult and baby source geometry, animation sets and textures.
- Juveniles follow nearby adults; adults use a school-following goal.
- Custom 1,200-tick baby growth, feeding and same-species breeding.
- Supports source-radius random swimming, probabilistic swim wandering and timed swim idling, plus the source-inspired land hop behavior.

## Verification status

A successful GitHub Actions build confirms Java compilation, reobfuscation and JAR packaging. The Windows asset-verification step checks that the bundled geometry, animation, texture and sound assets match the supplied addon sources byte-for-byte.

It does not prove visual correctness or gameplay parity in a live world. The three entities still require in-game QA for model scale/orientation, animation transitions, natural spawning, egg/bucket interactions, growth, breeding, collision boxes, combat and save/reload behavior. Do not treat a green compile as a substitute for that test.

## Porting checklist

See [PORTING_METHOD.md](PORTING_METHOD.md) for the repeatable source-audit, implementation, asset-conversion and verification process.
