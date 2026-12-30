import { world, system, ItemStack, StructureSaveMode } from "@minecraft/server";

const MOB = "boh:thoracopterus";
const BUCKET = "boh:thoracopterus_bucket";
const KEY = "boh:thora_structure";
const DIMS = ["overworld", "nether", "the_end"];
const rand = (a, b) => a + Math.floor(Math.random() * (b - a + 1));

/* ---------------- SALTOS Y PLANEO ---------------- */
const fish = new Map();

function blockId(dim, loc, dy = 0) {
    try { return dim.getBlock({ x: loc.x, y: loc.y + dy, z: loc.z })?.typeId; } catch { return undefined; }
}
const isWater = (id) => !!id && /water$|seagrass|kelp|bubble_column/.test(id);

const MAX_UP = 5;    // bloques máximos hacia arriba por salto
const MIN_SIDE = 8;  // bloques mínimos en horizontal por salto
const MAX_SIDE = 14; // bloques máximos en horizontal por salto
// Espera entre saltos (ticks): 5 a 10 segundos.
const JUMP_COOLDOWN_MIN = 100;
const JUMP_COOLDOWN_MAX = 200;
const MAX_DEPTH = 5; // profundidad máxima (bloques bajo la superficie) a la que nadan

// Agua más cercana a un pez varado.
function findWater(dim, loc) {
    let best, bestD = Infinity;
    for (let dx = -10; dx <= 10; dx++) for (let dz = -10; dz <= 10; dz++) {
        const d = dx * dx + dz * dz;
        if (d >= bestD) continue;
        for (let dy = 1; dy >= -5; dy--) {
            const p = { x: Math.floor(loc.x) + dx + 0.5, y: Math.floor(loc.y) + dy, z: Math.floor(loc.z) + dz + 0.5 };
            if (isWater(blockId(dim, p))) { best = p; bestD = d; break; }
        }
    }
    return best;
}

// Dirección de salto que termine sobre agua a `dist` bloques, para no quedar en la orilla.
function leapDirection(dim, loc, view, dist) {
    const start = Math.atan2(view.z, view.x);
    for (const turn of [0, 0.8, -0.8, 1.6, -1.6, 2.4, -2.4, Math.PI]) {
        const x = Math.cos(start + turn), z = Math.sin(start + turn);
        const safe = [dist * 0.5, dist].every((r) =>
            [0, -1, -2].some((dy) => isWater(blockId(dim, { x: loc.x + x * r, y: loc.y, z: loc.z + z * r }, dy))));
        if (safe) return { x, z };
    }
}

// Distancia al azar entre MIN_SIDE y MAX_SIDE; si ahí no hay agua, prueba otras del mismo rango.
function pickLeap(dim, loc, view) {
    const first = MIN_SIDE + Math.random() * (MAX_SIDE - MIN_SIDE);
    const options = [first];
    for (let d = MAX_SIDE; d >= MIN_SIDE; d -= 1) options.push(d);
    for (const dist of options) {
        const dir = leapDirection(dim, loc, view, dist);
        if (dir) return { dir, dist };
    }
}

function tickFish(e, now) {
    let s = fish.get(e.id);
    if (!s) fish.set(e.id, (s = { next: now + rand(40, 120), air: false, ticks: 0, dx: 0, dz: 1 }));
    const loc = e.location, dim = e.dimension;
    const wet = isWater(blockId(dim, loc));

    if (s.air) {
        s.ticks++;
        if (wet && s.ticks > 6) {
            s.air = false;
            dim.playSound("random.splash", loc, { volume: 0.5, pitch: 1.3 });
        } else if (!wet) {
            const v = e.getVelocity();
            const left = s.dist - Math.hypot(loc.x - s.x, loc.z - s.z);
            const speed = Math.max(0, Math.min(0.5, left * 0.2));
            let vy = v.y;
            if (vy < 0 && left > 0.5 && s.ticks < 60) vy = -0.1; // planeo corto
            if (vy > 0) vy = Math.min(vy, Math.max(0, (s.y + MAX_UP - loc.y) * 0.2));
            e.applyImpulse({ x: s.dx * speed - v.x, y: vy - v.y, z: s.dz * speed - v.z });
            const below = blockId(dim, loc, -0.2);
            if (s.ticks > 6 && below && below !== "minecraft:air" && !isWater(below)) s.air = false;
        } else if (s.ticks > 20) {
            s.air = false;
            s.next = now + 10; // el salto no sacó al pez del agua: reintenta pronto
        }
        return;
    }

    if (!wet) {
        // Varado: rebota hacia el agua más cercana hasta volver.
        if (now < (s.hop ?? 0)) return;
        const below = blockId(dim, loc, -0.2);
        if (!below || below === "minecraft:air") return; // todavía en el aire
        s.hop = now + 12;
        const goal = findWater(dim, loc);
        let x = Math.random() - 0.5, z = Math.random() - 0.5, power = 0.15;
        if (goal) {
            x = goal.x - loc.x;
            z = goal.z - loc.z;
            power = Math.min(0.32, 0.1 + Math.hypot(x, z) * 0.08);
        }
        const len = Math.hypot(x, z) || 1;
        e.clearVelocity();
        e.applyImpulse({ x: (x / len) * power, y: 0.45, z: (z / len) * power });
        dim.playSound("mob.fish.flop", loc);
        return;
    }

    // Se mantiene cerca de la superficie: si hay más de MAX_DEPTH bloques de agua encima, sube.
    if (now >= (s.depthAt ?? 0)) {
        s.depthAt = now + 5;
        let d = 0;
        while (d <= MAX_DEPTH && isWater(blockId(dim, loc, d + 1))) d++;
        s.deep = d > MAX_DEPTH;
    }
    if (s.deep) e.applyImpulse({ x: 0, y: 0.12, z: 0 });

    if (now < s.next) return;
    const open = (dy) => blockId(dim, loc, dy) === "minecraft:air";
    if (open(1)) {
        // Justo bajo la superficie: salta.
        const leap = pickLeap(dim, loc, e.getViewDirection());
        if (!leap) { s.next = now + 10; return; }
        const dir = leap.dir;
        Object.assign(s, { dist: leap.dist, dx: dir.x, dz: dir.z, x: loc.x, y: loc.y, z: loc.z, air: true, ticks: 0 });
        e.clearVelocity();
        e.applyImpulse({ x: s.dx * 0.4, y: 0.75, z: s.dz * 0.4 });
        dim.playSound("mob.fish.flop", loc);
        dim.playSound("random.splash", loc, { volume: 0.4, pitch: 1.5 });
        s.next = now + rand(JUMP_COOLDOWN_MIN, JUMP_COOLDOWN_MAX);
    } else if ([2, 3, 4, 5, 6].some(open)) {
        // Ya le toca saltar: sube con fuerza hasta la superficie (sigue "listo" cada tick).
        e.applyImpulse({ x: 0, y: 0.2, z: 0 });
    } else {
        s.next = now + 25;
    }
}

system.runInterval(() => {
    const now = system.currentTick;
    for (const name of DIMS) {
        for (const e of world.getDimension(name).getEntities({ type: MOB })) {
            try { tickFish(e, now); } catch {}
        }
    }
}, 1);

world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => fish.delete(removedEntityId));

/* ---------------- CUBO (se guarda como estructura) ---------------- */
const busy = new Set();

function findFreeSpot(dim, around) {
    const max = dim.heightRange.max;
    const x = Math.floor(around.x), z = Math.floor(around.z);
    for (let y = max - 3; y > max - 40; y -= 6) {
        if (dim.getEntities({ location: { x: x + 0.5, y, z: z + 0.5 }, maxDistance: 5 }).length === 0) return { x, y, z };
    }
}

world.afterEvents.playerInteractWithEntity.subscribe(({ player, target, beforeItemStack }) => {
    try {
        if (target?.typeId !== MOB || beforeItemStack?.typeId !== "minecraft:water_bucket") return;
    } catch { return; }
    if (busy.has(target.id) || busy.has(player.id)) return;

    const inv = player.getComponent("minecraft:inventory").container;
    const slot = player.selectedSlotIndex;
    const dim = target.dimension;
    const home = target.location;
    const spot = findFreeSpot(dim, player.location);
    if (!spot) return;

    const fishId = target.id;
    busy.add(fishId);
    busy.add(player.id);
    const id = `boh:thora_${Date.now().toString(36)}_${Math.floor(Math.random() * 1e9).toString(36)}`;
    const release = () => { busy.delete(fishId); busy.delete(player.id); };

    target.triggerEvent("boh:keep");
    target.teleport({ x: spot.x + 0.5, y: spot.y + 0.4, z: spot.z + 0.5 });
    target.clearVelocity();

    system.runTimeout(() => {
        try {
            if (inv.getItem(slot)?.typeId !== "minecraft:water_bucket") throw new Error("sin cubo");
            const inside = dim.getEntities({ location: target.location, maxDistance: 3 });
            if (inside.length !== 1 || inside[0].id !== fishId) throw new Error("zona ocupada");

            world.structureManager.createFromWorld(id, dim, spot, spot, {
                includeBlocks: false,
                includeEntities: true,
                saveMode: StructureSaveMode.World
            });
            const bucket = new ItemStack(BUCKET, 1);
            bucket.setDynamicProperty(KEY, id);
            if (target.nameTag) bucket.nameTag = `§r${target.nameTag}`;
            inv.setItem(slot, bucket);
            target.remove();
            player.playSound("bucket.fill_fish");
        } catch (err) {
            try { world.structureManager.delete(id); } catch {}
            try { target.teleport(home); } catch {}
            console.warn(`[thoracopterus] ${err}`);
        }
        release();
    }, 1);
});

const BucketComponent = {
    onUseOn({ source: player, block, blockFace }) {
        if (!player || !block || busy.has(player.id)) return;
        const inv = player.getComponent("minecraft:inventory").container;
        const slot = player.selectedSlotIndex;
        const item = inv.getItem(slot);
        if (item?.typeId !== BUCKET) return;

        const off = { Up: [0, 1, 0], Down: [0, -1, 0], North: [0, 0, -1], South: [0, 0, 1], West: [-1, 0, 0], East: [1, 0, 0] }[blockFace];
        const base = block.location;
        const pos = isWater(block.typeId) ? base : { x: base.x + off[0], y: base.y + off[1], z: base.z + off[2] };
        const dest = player.dimension.getBlock(pos);
        if (!dest || !(dest.isAir || isWater(dest.typeId))) return;

        const creative = player.getGameMode().toString().toLowerCase() === "creative";
        const id = item.getDynamicProperty(KEY);

        if (player.dimension.id !== "minecraft:nether" && dest.isAir) dest.setType("minecraft:water");

        if (id) {
            // La estructura se borra al usarse: un cubo copiado ya no genera nada.
            if (world.structureManager.get(id)) {
                world.structureManager.place(id, player.dimension, pos, { includeBlocks: false, includeEntities: true });
                world.structureManager.delete(id);
            }
            inv.setItem(slot, new ItemStack("minecraft:bucket", 1));
        } else {
            // Cubo sacado del creativo (sin datos): pez nuevo al azar.
            const e = player.dimension.spawnEntity(MOB, { x: pos.x + 0.5, y: pos.y + 0.1, z: pos.z + 0.5 });
            e.triggerEvent("boh:keep");
            if (!creative) inv.setItem(slot, new ItemStack("minecraft:bucket", 1));
        }
        player.dimension.playSound("bucket.empty_fish", pos);
    }
};

world.beforeEvents.worldInitialize.subscribe(({ itemComponentRegistry }) => {
    itemComponentRegistry.registerCustomComponent("boh:thora_bucket_comp", BucketComponent);
});
