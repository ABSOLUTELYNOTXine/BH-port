import { world, system } from "@minecraft/server";

const ENTITY_ID = "boh:pebasiconcha";
const TRAIL_ID = "boh:slime_trail";
const DIMENSIONS = ["overworld", "nether", "the_end"];

// El rastro de baba desaparece solo cuando termina su tick (ver bloque boh:slime_trail).
world.beforeEvents.worldInitialize.subscribe(({ blockComponentRegistry }) => {
    blockComponentRegistry.registerCustomComponent("boh:slime_trail_tick", {
        onTick: ({ block }) => {
            try {
                if (block.typeId === TRAIL_ID) block.setType("minecraft:air");
            } catch (e) {}
        }
    });
});

const lastShell = new Map();
// Sin baba sobre nieve ni bloques incompletos
const NO_TRAIL = /snow|leaves|carpet|slab|stairs|fence|_wall|pane|farmland|dirt_path|trapdoor|chest/;

function isValidEntity(e) {
    return (typeof e.isValid === "function") ? e.isValid() : e.isValid;
}

system.runInterval(() => {
    for (const dimId of DIMENSIONS) {
        let dim;
        try { dim = world.getDimension(dimId); } catch (e) { continue; }

        let snails = [];
        try { snails = dim.getEntities({ type: ENTITY_ID }); } catch (e) { continue; }

        for (const snail of snails) {
            try {
                if (!isValidEntity(snail)) continue;

                // 1) Escalada: el cliente rota el modelo segun esta propiedad
                const climbing = snail.isClimbing === true;
                if (snail.getProperty("boh:climbing") !== climbing) {
                    snail.setProperty("boh:climbing", climbing);
                }

                // 2) Sonido de slime al esconderse / salir de la concha
                const shell = snail.getProperty("boh:shell");
                const prev = lastShell.get(snail.id);
                if (prev !== undefined && prev !== shell) {
                    if (shell === "entering") dim.playSound("mob.slime.attack", snail.location, { volume: 1.0, pitch: 0.7 });
                    else if (shell === "exiting") dim.playSound("mob.slime.big", snail.location, { volume: 0.9, pitch: 1.1 });
                }
                lastShell.set(snail.id, shell);

                // 3) Rastro de baba resbaladiza donde camina
                if (!climbing && shell === "out" && snail.isOnGround) {
                    const x = Math.floor(snail.location.x);
                    const y = Math.floor(snail.location.y);
                    const z = Math.floor(snail.location.z);
                    const feet = dim.getBlock({ x, y, z });
                    const below = dim.getBlock({ x, y: y - 1, z });
                    if (feet && below && feet.isAir && !below.isAir && !below.isLiquid && below.typeId !== TRAIL_ID && !NO_TRAIL.test(below.typeId)) {
                        feet.setType(TRAIL_ID);
                    }
                }
            } catch (e) {}
        }
    }
}, 6);

// ───────────── Huevos de pebasiconcha (bloque boh:pebasiconcha_eggs) ─────────────
// Al criar dos pebasiconchas NO nace la cría directamente: se deposita un bloque de huevos
// cerca de la pareja. El bloque hace tick cada 600 ticks (30 s); con 6 ticks (3 min) eclosiona
// y salen de 1 a 3 crías. Si no hay un sitio libre donde ponerlo, nace la cría como siempre.
const EGGS_ID = "boh:pebasiconcha_eggs";
const EGGS_LAST_AGE = 5;      // 0..5 -> 6 ticks x 600 = 3600 ticks = 3 minutos
const EGGS_MIN = 1, EGGS_MAX = 3;
const NO_EGG_BASE = /leaves|carpet|slab|stairs|fence|_wall|pane|trapdoor|chest|snow|slime_trail|glass|ice|web|vine/;

function validEggBase(below) {
    if (!below || below.isAir || below.isLiquid) return false;
    if (below.isSolid === false) return false;
    return !NO_EGG_BASE.test(below.typeId);
}

function hatchEggs(block, dimension) {
    const { x, y, z } = block.location;
    block.setType("minecraft:air");
    try { dimension.playSound("block.turtle_egg.drop", { x: x + 0.5, y, z: z + 0.5 }); } catch (e) {}
    try { dimension.spawnParticle("minecraft:crop_growth_emitter", { x: x + 0.5, y: y + 0.3, z: z + 0.5 }); } catch (e) {}
    const n = EGGS_MIN + Math.floor(Math.random() * (EGGS_MAX - EGGS_MIN + 1));
    for (let i = 0; i < n; i++) {
        const px = x + 0.5 + (Math.random() - 0.5) * 0.5;
        const pz = z + 0.5 + (Math.random() - 0.5) * 0.5;
        try {
            dimension.spawnEntity(`${ENTITY_ID}<minecraft:entity_born>`, { x: px, y, z: pz });
        } catch (e) {
            try { dimension.runCommand(`summon ${ENTITY_ID} ${px} ${y} ${pz} 0 0 minecraft:entity_born`); } catch (e2) {}
        }
    }
}

world.beforeEvents.worldInitialize.subscribe(({ blockComponentRegistry }) => {
    blockComponentRegistry.registerCustomComponent("boh:pebasiconcha_eggs_ticking", {
        onTick: ({ block, dimension }) => {
            try {
                if (block.typeId !== EGGS_ID) return;
                // sin suelo firme debajo, los huevos se pierden
                if (!validEggBase(block.below())) { block.setType("minecraft:air"); return; }
                const age = block.permutation.getState("boh:age");
                if (age < EGGS_LAST_AGE) {
                    block.setPermutation(block.permutation.withState("boh:age", age + 1));
                    return;
                }
                hatchEggs(block, dimension);
            } catch (e) {}
        }
    });
});

// Sitio libre (aire con suelo firme debajo) lo más cerca posible de la cría recién "nacida".
function findEggSpot(dim, loc) {
    const cx = Math.floor(loc.x), cy = Math.floor(loc.y), cz = Math.floor(loc.z);
    const cells = [];
    for (let dx = -2; dx <= 2; dx++) for (let dz = -2; dz <= 2; dz++) cells.push({ dx, dz, d: dx * dx + dz * dz });
    cells.sort((a, b) => a.d - b.d);
    for (const { dx, dz } of cells) {
        for (const dy of [0, 1, -1, 2, -2]) {
            try {
                const b = dim.getBlock({ x: cx + dx, y: cy + dy, z: cz + dz });
                if (b && b.isAir && validEggBase(b.below())) return b;
            } catch (e) {}
        }
    }
    return undefined;
}

world.afterEvents.entitySpawn.subscribe(({ entity, cause }) => {
    try {
        if (cause !== "Born" || entity.typeId !== ENTITY_ID) return;   // solo crías nacidas por crianza
        const spot = findEggSpot(entity.dimension, entity.location);
        if (!spot) return;                                              // sin sitio: nace la cría
        entity.remove();
        spot.setType(EGGS_ID);
        try { spot.dimension.playSound("block.turtle_egg.crack", spot.center()); } catch (e) {}
    } catch (e) {}
});

// Limpia entradas de caracoles que ya no existen
system.runInterval(() => {
    if (lastShell.size > 200) lastShell.clear();
}, 6000);


// ───────────── Escalada lenta (subida y bajada) ─────────────
// El motor sube/baja las paredes muy rápido (~0.2 bloques/tick). Se limita a una
// fracción de la velocidad de caminata del caracol (su atributo de movimiento, bloques/tick).
const CLIMB_SPEED_FACTOR = 0.5;   // 0.5 = la mitad que al caminar (súbelo/bájalo para ajustar)
const lastClimbY = new Map();
const capFails = new Map();

system.runInterval(() => {
    for (const dimId of DIMENSIONS) {
        let dim;
        try { dim = world.getDimension(dimId); } catch (e) { continue; }

        let snails = [];
        try { snails = dim.getEntities({ type: ENTITY_ID }); } catch (e) { continue; }

        for (const snail of snails) {
            try {
                if (!isValidEntity(snail)) continue;
                const id = snail.id;

                if (snail.isClimbing !== true) { lastClimbY.delete(id); capFails.delete(id); continue; }

                const loc = snail.location;
                const prev = lastClimbY.get(id);
                lastClimbY.set(id, loc.y);
                if (prev === undefined) continue;

                const walk = snail.getComponent("minecraft:movement")?.currentValue ?? 0.07;
                const maxSpeed = walk * CLIMB_SPEED_FACTOR;
                const dy = loc.y - prev;                 // + subiendo, - bajando
                const speed = Math.abs(dy);
                if (speed <= maxSpeed * 1.25) { capFails.set(id, 0); continue; }

                const excess = speed - maxSpeed;
                const dir = dy > 0 ? 1 : -1;
                const fails = (capFails.get(id) ?? 0) + 1;
                capFails.set(id, fails);

                if (fails <= 3) {
                    // 1º intento: frenar con un impulso contrario al movimiento
                    snail.applyImpulse({ x: 0, y: -dir * excess, z: 0 });
                } else {
                    // Si el motor ignora el impulso, se corrige la altura directamente
                    const fixedY = loc.y - dir * excess;
                    snail.teleport({ x: loc.x, y: fixedY, z: loc.z }, { keepVelocity: true });
                    lastClimbY.set(id, fixedY);
                }
            } catch (e) {}
        }
    }
}, 1);

world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => {
    lastClimbY.delete(removedEntityId);
    capFails.delete(removedEntityId);
});
