# Beasts of the Horizon

A Forge mod for Minecraft 1.20.1.

The project targets Forge 47.4.28 and Java 17.

## Build

Use Gradle 8.8 and a Java 17 JDK.

Run:

```text
gradle --no-daemon build
```

The mod jar is written to `build/libs`.

## Run

Start the development client with:

```text
gradle runClient
```

The creative tab contains spawn eggs for the current test creatures. They can also be summoned with:

```text
/summon boh:dodo
/summon boh:dunkleosteus
```

Dodos spawn naturally in plains, sunflower plains, forests, flower forests, birch forests, old-growth birch forests and meadows. They breed with melon slices and can be tamed with glistering melon slices.

Dunkleosteus spawns in ocean biomes.

## Current implementation

The dodo has a registered entity type, spawn egg, breeding behavior, taming, owner following, sit commands, natural spawning and a movement controller with gradual heading changes.

Dunkleosteus is the first aquatic prototype. It uses the vanilla fish movement and navigation as a starting point for testing.

Both creatures currently use vanilla models and textures as temporary in-game test representations. The original add-on assets are not bundled into the Forge mod.

The remaining creatures and content have not yet been ported.
