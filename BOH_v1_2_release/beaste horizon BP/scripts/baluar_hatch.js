import { world } from "@minecraft/server";

world.beforeEvents.worldInitialize.subscribe(({ blockComponentRegistry }) => {
    blockComponentRegistry.registerCustomComponent("boh:baluar_ticking", {
        onRandomTick: ({ block }) => {
            const { dimension, location } = block;

            if (location.y < -64 || location.y > 320) return;

            const blockBelow = dimension.getBlock({ x: location.x, y: location.y - 1, z: location.z });
            const isOnMoss = blockBelow?.typeId === "minecraft:moss_block";
            
            const chance = isOnMoss ? 0.4 : 0.1;
            if (Math.random() > chance) return;

            const stage = block.permutation.getState("boh:crack_stage");

            if (stage < 2) {
                block.setPermutation(block.permutation.withState("boh:crack_stage", stage + 1));
                
                dimension.playSound("block.turtle_egg.crack", location);
                dimension.spawnParticle("minecraft:crop_growth_emitter", { 
                    x: location.x + 0.5, y: location.y + 0.5, z: location.z + 0.5 
                });
            } else {
                block.setType("minecraft:air");
                dimension.playSound("block.turtle_egg.drop", location);
                
                const spawnPos = `${location.x + 0.5} ${location.y} ${location.z + 0.5}`;
                dimension.runCommand(`summon boh:baluar ${spawnPos} 0 0 minecraft:entity_born`);
            }
        }
    });
});