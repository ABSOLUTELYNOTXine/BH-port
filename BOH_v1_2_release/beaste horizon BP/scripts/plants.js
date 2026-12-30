import { world, BlockPermutation } from "@minecraft/server";

const multiBlockPlants = [
    {
        blocks: [
            "both:cattail_bottom",
            "both:cattail_top"
        ]
    },
    {
        blocks: [
            "both:puya_alpestris_base",
            "both:puya_alpestris_trunk",
            "both:puya_alpestris"
        ]
    },
    {
        blocks: [
            "both:golden_puya_alpestris_base",
            "both:golden_puya_alpestris_trunk",
            "both:golden_puya_alpestris"
        ]
    }
];

world.afterEvents.playerPlaceBlock.subscribe(ev => {
    const placedBlock = ev.block;
    
    const matchingPlant = multiBlockPlants.find(plant => placedBlock.permutation.matches(plant.blocks[0]));

    if (matchingPlant) {
        const { x, y, z } = placedBlock.location;
        let enoughSpace = true;

        for (let i = 1; i < matchingPlant.blocks.length; i++) {
            const blockAbove = ev.dimension.getBlock({ x: x, y: y + i, z: z });
            if (!blockAbove || !blockAbove.isAir) {
                enoughSpace = false;
                break;
            }
        }

        if (enoughSpace) {
            for (let i = 1; i < matchingPlant.blocks.length; i++) {
                const blockAbove = ev.dimension.getBlock({ x: x, y: y + i, z: z });
                blockAbove.setPermutation(BlockPermutation.resolve(matchingPlant.blocks[i]));
            }
        } else {
            ev.dimension.runCommand(`setblock ${x} ${y} ${z} air[] destroy`);
        }
    }
});

world.afterEvents.playerBreakBlock.subscribe(ev => {
    for (const plant of multiBlockPlants) {
        const index = plant.blocks.findIndex((id) => ev.brokenBlockPermutation.matches(id));
        
        if (index > 0) {
            const { x, y, z } = ev.block.location;
            
            for (let i = index - 1; i >= 0; i--) {
                const yOffset = i - index;
                ev.dimension.runCommand(`setblock ${x} ${y + yOffset} ${z} air[] destroy`);
            }
            break;
        }
    }
});