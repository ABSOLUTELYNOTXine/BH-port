import { world, system } from "@minecraft/server";

world.afterEvents.itemCompleteUse.subscribe((event) => {
    const { itemStack, source: player } = event;

    if (itemStack.typeId === "boh:golden_pufferfish") {
        
        player.addEffect("water_breathing", 300, {
            amplifier: 0,
            showParticles: true
        });

    }
});