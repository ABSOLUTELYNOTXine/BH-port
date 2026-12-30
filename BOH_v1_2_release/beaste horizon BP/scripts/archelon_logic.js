import { world, ItemStack } from "@minecraft/server";

// ---------------------------------------------------------------------------
// Huevo de archelon (bloque): eclosiona tras 2 dias de Minecraft (48000 ticks).
// El bloque hace tick cada 1000 ticks (ver blocks/archelon_egg.json):
// 3 fases de agrietado x 16 pasos = 48 ticks de bloque = 48000 ticks.
// ---------------------------------------------------------------------------
const TRAMPLE_CHANCE = 0.2; // probabilidad de que se rompa al pisarlo

world.beforeEvents.worldInitialize.subscribe(({ blockComponentRegistry }) => {
    blockComponentRegistry.registerCustomComponent("boh:archelon_egg_ticking", {
        // Pisar el huevo: suena y tiene 40% de probabilidad de romperse (como el de tortuga).
        onStepOn: ({ block, dimension, entity }) => {
            try {
                if (!entity || entity.typeId === "boh:archelon") return;
                if (entity.typeId === "minecraft:player" && entity.isSneaking) return;
                const { location } = block;
                dimension.playSound("block.turtle_egg.crack", location);
                if (Math.random() < TRAMPLE_CHANCE) {
                    dimension.playSound("block.turtle_egg.break", location);
                    dimension.spawnParticle("minecraft:crop_growth_emitter", {
                        x: location.x + 0.5, y: location.y + 0.3, z: location.z + 0.5
                    });
                    block.setType("minecraft:air");
                }
            } catch (e) {}
        },
        onTick: ({ block, dimension }) => {
            const { location } = block;
            const age = block.permutation.getState("boh:age");
            const stage = block.permutation.getState("boh:crack_stage");

            if (age < 15) {
                block.setPermutation(block.permutation.withState("boh:age", age + 1));
                return;
            }
            if (stage < 2) {
                block.setPermutation(
                    block.permutation.withState("boh:age", 0).withState("boh:crack_stage", stage + 1)
                );
                dimension.playSound("block.turtle_egg.crack", location);
                dimension.spawnParticle("minecraft:crop_growth_emitter", {
                    x: location.x + 0.5, y: location.y + 0.5, z: location.z + 0.5
                });
                return;
            }
            block.setType("minecraft:air");
            dimension.playSound("block.turtle_egg.drop", location);
            dimension.runCommand(
                `summon boh:archelon ${location.x + 0.5} ${location.y} ${location.z + 0.5} 0 0 minecraft:entity_born`
            );
        }
    });
});

// ---------------------------------------------------------------------------
// Al crecer la cria suelta escamas del color de su variante (0 azul, 1 roja).
// ---------------------------------------------------------------------------
world.afterEvents.dataDrivenEntityTrigger.subscribe((ev) => {
    const e = ev.entity;
    try {
        if (!e || e.typeId !== "boh:archelon") return;
        const variant = e.getComponent("minecraft:variant")?.value ?? 0;
        const id = variant === 1 ? "boh:archelon_scale_red" : "boh:archelon_scale_blue";
        const count = 1 + Math.floor(Math.random() * 2);
        e.dimension.spawnItem(new ItemStack(id, count), e.location);
    } catch (err) {}
}, { entityTypes: ["boh:archelon"], eventTypes: ["minecraft:ageable_grow_up"] });
