# Beasts of the Horizon: Forge port

Target: Minecraft Forge 1.20.1, Forge 47.4.28, Java 17.

The repository currently contains the original Bedrock 1.2 behavior and resource packs under `BOH_v1_2_release`. The port project is being built alongside those untouched source files.

## Build

The build uses a Windows 2022 GitHub Actions runner. The workflow runs `tools/port_bedrock_assets.py` before compiling and packages the converted resources into the mod JAR.

For a local build, install Java 17, Python 3.11, and Gradle 8.8, then run:

```powershell
python tools/port_bedrock_assets.py
gradle build --no-daemon
```

## Current implementation scope

The asset pipeline imports geometry, textures, animations, sounds, entity metadata, and supported crafting recipes. The Java layer registers catalogued entities, items, and blocks and provides a shared GeckoLib renderer.

This is an active port baseline, not a feature-complete release. Bedrock component groups, AI, interaction events, breeding/taming rules, loot, spawn conditions, block states, particles, and script-driven behavior still require individual Forge implementations and parity tests.

Some combat-oriented items are intentionally left out of this implementation. The original Bedrock source files remain unchanged in the repository.

## Source compatibility

The supplied pack declares a minimum Bedrock engine version of 1.21.80 and includes newer-format content. Each component must be translated to Forge equivalents rather than copied as if Bedrock JSON were natively executable in Java Edition.
