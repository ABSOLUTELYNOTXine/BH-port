import { world, system, BlockPermutation } from "@minecraft/server";

const ID = "boh:puya_alpestris_giant";
const PARTS = 7;

// Al colocar la base se arma la planta completa.
world.afterEvents.playerPlaceBlock.subscribe(({ block, dimension }) => {
    if (block.typeId !== ID) return;
    const { x, y, z } = block.location;
    for (let i = 1; i < PARTS; i++) {
        if (!dimension.getBlock({ x, y: y + i, z })?.isAir) {
            dimension.runCommand(`setblock ${x} ${y} ${z} air destroy`);
            return;
        }
    }
    for (let i = 1; i < PARTS; i++) {
        dimension.getBlock({ x, y: y + i, z }).setPermutation(BlockPermutation.resolve(ID, { "boh:part": i }));
    }
});

// Como el bambu: al romper una parte cae todo lo que esta encima.
world.afterEvents.playerBreakBlock.subscribe(({ block, brokenBlockPermutation, dimension }) => {
    if (brokenBlockPermutation.type.id !== ID) return;
    const { x, y, z } = block.location;
    const part = brokenBlockPermutation.getState("boh:part");
    system.run(() => {
        for (let i = 1; i < PARTS - part; i++) {
            const above = dimension.getBlock({ x, y: y + i, z });
            if (above?.typeId === ID && above.permutation.getState("boh:part") === part + i) {
                dimension.runCommand(`setblock ${x} ${y + i} ${z} air destroy`);
            }
        }
    });
});
