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

## Content registry

The Forge branch registers all 27 creature identifiers from the source pack, a spawn egg for each creature, the source pack's item catalogue, and all 18 source block identifiers.

The current entity implementation is grouped into ground, flying and aquatic base classes. The Dodo keeps its own taming and owner interaction implementation. Dunkleosteus uses aquatic movement. The remaining species have initial navigation, spawning and baseline AI so that entity registration and in-game testing can proceed before species-specific behavior is refined.

The current item and block icons use vanilla textures as temporary placeholders. Original resource-pack assets are not bundled in this branch because the source pack's distribution rights have not been established.

## Current scope

The registration catalogue and test implementations are in place. Exact species-specific animations, combat, breeding variants, riding inventories, equipment behavior, block growth, structures, loot and recipe parity still require individual implementation and in-game verification.
