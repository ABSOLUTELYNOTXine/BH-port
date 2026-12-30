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

## Current implementation

The first runtime entity is the dodo. It has a registered entity type, spawn egg, breeding behavior, basic animal goals and a movement controller with gradual heading changes.

The dodo currently uses Minecraft's chicken model and texture as a temporary in-game test representation. The original add-on assets are not bundled into the Forge mod.
