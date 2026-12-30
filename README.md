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

In a test world, use the Beasts of the Horizon creative tab to find the Dodo Spawn Egg, or run:

```text
/summon boh:dodo
```

Dodos can also spawn naturally in plains, sunflower plains, forests, flower forests, birch forests, old-growth birch forests and meadows. They breed with melon slices.

## Current implementation

The dodo is the first implemented creature. It has a registered entity type, spawn egg, breeding behavior, basic animal goals, natural spawning and a movement controller with gradual heading changes.

The dodo currently uses Minecraft's chicken model and texture as a temporary in-game test representation. The original add-on assets are not bundled into the Forge mod.

The remaining creatures and content have not yet been ported.
