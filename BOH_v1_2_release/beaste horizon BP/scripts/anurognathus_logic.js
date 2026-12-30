import { world, system } from "@minecraft/server";

// ───────────── Anurognathus ─────────────
// - Alterna vuelo (tipo murciélago) y ratos en el suelo.
// - Solo va a un árbol caminando: lo escala y se cuelga bajo las hojas.
//   De día para dormir; de noche para quedarse colgado un rato.
// - Poliniza flores cada pocos segundos mientras está despierto.

const ENTITY_ID = "boh:anurognathus";
const DIMENSIONS = ["overworld"];

// Ajustes
const NIGHT_START = 13000;          // hora del dia (ticks) en que despierta
const NIGHT_END = 23000;            // hora en que vuelve a dormir
const CEILING_SEARCH_RADIUS = 10;   // radio para buscar techo
const CEILING_MAX_HEIGHT = 10;      // altura maxima del techo sobre el
const HANG_DROP = 0.55;             // cuanto baja el origen del mob respecto al borde del techo (ajusta si ves que flota o se clava)
const FLOWER_SEARCH_RADIUS = 10;
const POLLINATE_SPREAD_CHANCE = 0.15; // 0 = solo particulas, sin plantar flores nuevas
const POLLINATE_COOLDOWN = 200;     // ticks entre polinizaciones por mob (antes 600)
const FEED_TICKS = 40;              // cuanto se queda sobre la flor
const SEEK_SPEED = 0.3;             // velocidad al ir a una flor o techo (bloques/tick)
const SEEK_TIMEOUT = 300;           // ticks maximos para llegar

// Fases (ticks): [minimo, extra al azar]
const AIR_TIME = [500, 300];        // 25-40 s volando
const GROUND_TIME = [160, 120];     // 8-14 s en el suelo
const TREE_CHANCE_DAY = 0.9;
const DAY_SLEEP_MULT = 2;           // de dia: el doble de probable no volar e ir a dormir (menos aire, mas suelo, aterriza antes)
const FLY_TO_SLEEP_CHANCE = 0.25;   // de dia, al aterrizar: 1/4 de probabilidad de volar directo a un techo a dormir
const TREE_CHANCE_NIGHT = 0.45;
const HANG_TIME = [300, 300];       // de noche, 15-30 s colgado
const WALK_SPEED = 0.11;
const TREE_RADIUS = 10;
const TREE_MAX_HEIGHT = 12;

const FLOWERS = new Set([
    "minecraft:dandelion", "minecraft:poppy", "minecraft:blue_orchid", "minecraft:allium",
    "minecraft:azure_bluet", "minecraft:red_tulip", "minecraft:orange_tulip", "minecraft:white_tulip",
    "minecraft:pink_tulip", "minecraft:oxeye_daisy", "minecraft:cornflower", "minecraft:lily_of_the_valley",
    "minecraft:torchflower", "minecraft:sunflower", "minecraft:lilac", "minecraft:rose_bush", "minecraft:peony"
]);
const TALL_FLOWERS = new Set(["minecraft:sunflower", "minecraft:lilac", "minecraft:rose_bush", "minecraft:peony"]);
const FLOWER_GROUND = new Set(["minecraft:grass_block", "minecraft:dirt", "minecraft:podzol"]);

const tasks = new Map();      // id -> tarea actual
const cooldown = new Map();   // id -> tick hasta el que no puede iniciar tarea
const lastAir = new Map();
const eatingSince = new Map();   // watchdog: comiendo atascado
const lastPollinate = new Map();
const phases = new Map();     // id -> { air, until, since, triedTree }
const perched = new Map();    // id -> tick en que se descuelga (solo de noche)

const CLIMB_STEP = 0.05;   // bloques que sube por tick (lento, como el caracol)
const SIDES = [[1, 0], [-1, 0], [0, 1], [0, -1]];
const TREE_OFFSETS = [];
for (let x = -TREE_RADIUS; x <= TREE_RADIUS; x++)
    for (let z = -TREE_RADIUS; z <= TREE_RADIUS; z++) TREE_OFFSETS.push([x, z]);
TREE_OFFSETS.sort((a, b) => Math.hypot(...a) - Math.hypot(...b));

const isTrunk = (b) => !!b && /(_log|_wood|_stem)$/.test(b.typeId) && !/(pumpkin|melon)_stem$/.test(b.typeId);
const isLeafOrTrunk = (b) => !!b && (/leaves/.test(b.typeId) || isTrunk(b));
const pick = ([min, extra]) => min + rnd(extra);
const yawTo = (dx, dz) => -Math.atan2(dx, dz) * 180 / Math.PI;
const clamp = (v, m) => Math.max(-m, Math.min(m, v));

// Arbol cercano con un lado libre desde el suelo hasta las hojas (donde colgarse)
function findTree(dim, loc) {
    const bx = Math.floor(loc.x), ground = Math.floor(loc.y + 0.1), bz = Math.floor(loc.z);
    for (const [ox, oz] of TREE_OFFSETS) for (const oy of [0, 1, -1]) {
        const by = ground + oy;
        const x = bx + ox, z = bz + oz;
        try {
            if (!isTrunk(dim.getBlock({ x, y: by, z }))) continue;
            // primero el lado mas cercano, para no chocar con el propio tronco
            const sides = [...SIDES].sort((a, b) => Math.hypot(x + a[0] + 0.5 - loc.x, z + a[1] + 0.5 - loc.z) - Math.hypot(x + b[0] + 0.5 - loc.x, z + b[1] + 0.5 - loc.z));
            for (const [sx, sz] of sides) {
                const at = dim.getBlock({ x: x + sx, y: by, z: z + sz });
                const under = dim.getBlock({ x: x + sx, y: by - 1, z: z + sz });
                if (!at?.isAir || !under || under.isAir || under.isLiquid) continue;
                for (let h = 1; h <= TREE_MAX_HEIGHT; h++) {
                    const side = dim.getBlock({ x: x + sx, y: by + h, z: z + sz });
                    if (!side) break;
                    if (!side.isAir) {
                        if (h >= 2 && isLeafOrTrunk(side) && isTrunk(dim.getBlock({ x, y: by + h - 1, z }))) {
                            return { type: "walk", x: x + 0.5 + sx * 0.76, y: by, z: z + 0.5 + sz * 0.76,
                                tx: x, tz: z, sx, sz, top: by + h - HANG_DROP };
                        }
                        break;
                    }
                    if (!isTrunk(dim.getBlock({ x, y: by + h - 1, z }))) break;
                }
            }
        } catch (e) {}
    }
    return null;
}

// Camina hasta el pie del arbol. Devuelve "llego", "fallo" o "".
function walkStep(entity, dim, task) {
    const loc = entity.location;
    const dx = task.x - loc.x, dz = task.z - loc.z;
    const dist = Math.hypot(dx, dz);
    if (dist < 0.35) return "llego";
    if (system.currentTick - task.start > 240) return "fallo";
    entity.setRotation({ x: 0, y: yawTo(dx, dz) });
    if (!entity.isOnGround || system.currentTick % 2) return "";
    const ahead = { x: Math.floor(loc.x + dx / dist * 0.6), y: Math.floor(loc.y + 0.1), z: Math.floor(loc.z + dz / dist * 0.6) };
    const front = dim.getBlock(ahead);
    const floor = dim.getBlock({ x: ahead.x, y: ahead.y - 1, z: ahead.z });
    if (front?.isLiquid || floor?.isLiquid) return "fallo";
    let up = 0;
    if (front && !front.isAir && !isTrunk(front) && dim.getBlock({ x: ahead.x, y: ahead.y + 1, z: ahead.z })?.isAir
        && !/grass$|fern|flower|bush|tulip|daisy|poppy|dandelion/.test(front.typeId)) up = 0.42;
    const v = Math.min(WALK_SPEED, dist * 0.4);
    entity.clearVelocity();
    entity.applyImpulse({ x: dx / dist * v, y: up, z: dz / dist * v });
    return "";
}

// Sube pegado al tronco. Devuelve "llego", "fallo" o "".
function climbStep(entity, dim, task) {
    const y = Math.min(entity.location.y + CLIMB_STEP, task.top);
    const trunk = dim.getBlock({ x: task.tx, y: Math.floor(y), z: task.tz });
    const head = dim.getBlock({ x: Math.floor(task.x), y: Math.floor(y + 0.5), z: Math.floor(task.z) });
    if (!isTrunk(trunk) || !head?.isAir || system.currentTick > task.until) return "fallo";
    entity.clearVelocity();
    entity.teleport({ x: task.x, y, z: task.z }, { rotation: { x: 0, y: yawTo(-task.sx, -task.sz) } });
    return y >= task.top ? "llego" : "";
}

// Nuevo punto cercano, como hace el murcielago
function batTarget(dim, loc) {
    for (let i = 0; i < 10; i++) {
        const x = Math.floor(loc.x) + rnd(7) - rnd(7);
        const z = Math.floor(loc.z) + rnd(7) - rnd(7);
        let y = Math.floor(loc.y) + rnd(6) - 2;
        try {
            const top = dim.getTopmostBlock({ x, z });
            if (top && !/leaves/.test(top.typeId) && loc.y >= top.location.y - 1) {
                if (top.isLiquid) y = Math.max(y, top.location.y + 2);
                y = Math.max(top.location.y + 1, Math.min(y, top.location.y + 6));   // no subir sin limite
            }
            if (dim.getBlock({ x, y, z })?.isAir) return { x: x + 0.5, y: y + 0.1, z: z + 0.5 };
        } catch (e) {}
    }
    return null;
}

// Vuelo con inercia: gira y sube/baja a tirones. Se llama cada tick.
function batSteer(entity, task, target, speed, wobble) {
    const loc = entity.location;
    const dx = target.x - loc.x, dy = target.y - loc.y, dz = target.z - loc.z;
    const v = task.v ?? (task.v = { ...entity.getVelocity() });
    v.x += (clamp(dx, 1) * speed - v.x) * 0.12;
    v.y += (clamp(dy, 1) * speed * 0.9 - v.y) * 0.15;
    v.z += (clamp(dz, 1) * speed - v.z) * 0.12;
    const bob = Math.sin(system.currentTick * 0.9) * wobble + (Math.random() - 0.5) * wobble;
    entity.clearVelocity();
    entity.applyImpulse({ x: v.x, y: v.y + bob + 0.03, z: v.z });
    if (Math.hypot(v.x, v.z) > 0.03) entity.setRotation({ x: 0, y: yawTo(v.x, v.z) });
}

const FRUITS = new Set(["minecraft:apple", "minecraft:sweet_berries", "minecraft:glow_berries", "minecraft:melon_slice"]);
function fruitNear(dim, mob) {
    if (mob.getComponent("minecraft:equippable")?.getEquipment("Mainhand")) return false;
    return dim.getEntities({ type: "minecraft:item", location: mob.location, maxDistance: 8 })
        .some(i => FRUITS.has(i.getComponent("minecraft:item")?.itemStack.typeId));
}

// Si cae al agua, sale volando
function escapeWater(entity, dim) {
    const loc = entity.location;
    let dx = 0, dz = 0;
    search: for (let r = 1; r <= 12; r++) {
        for (const [sx, sz] of [...SIDES, [1, 1], [1, -1], [-1, 1], [-1, -1]]) {
            const top = dim.getTopmostBlock({ x: Math.floor(loc.x) + sx * r, z: Math.floor(loc.z) + sz * r });
            if (top && !top.isLiquid) {
                const len = Math.hypot(sx, sz);
                dx = sx / len; dz = sz / len;
                break search;
            }
        }
    }
    entity.clearVelocity();
    entity.applyImpulse({ x: dx * 0.2, y: 0.35, z: dz * 0.2 });
}

function isValidEntity(e) {
    return (typeof e.isValid === "function") ? e.isValid() : e.isValid;
}

function isNight() {
    const t = world.getTimeOfDay();
    return t >= NIGHT_START && t < NIGHT_END;
}

function rnd(n) { return Math.floor(Math.random() * n); }

// Techo de respaldo (cuevas, casas) si no hay arboles. Ignora hojas y troncos.
function findCeiling(dim, loc) {
    let best = null;
    let bestD = Infinity;
    for (let i = 0; i < 40; i++) {
        const cx = Math.floor(loc.x + (Math.random() * 2 - 1) * CEILING_SEARCH_RADIUS);
        const cz = Math.floor(loc.z + (Math.random() * 2 - 1) * CEILING_SEARCH_RADIUS);
        const sy = Math.floor(loc.y) + rnd(5) - 2;
        try {
            const start = dim.getBlock({ x: cx, y: sy, z: cz });
            if (!start || !start.isAir) continue;
            const hit = dim.getBlockFromRay(
                { x: cx + 0.5, y: sy + 0.5, z: cz + 0.5 },
                { x: 0, y: 1, z: 0 },
                { maxDistance: CEILING_MAX_HEIGHT, includeLiquidBlocks: false, includePassableBlocks: false }
            );
            if (!hit) continue;
            const b = hit.block;
            if (isLeafOrTrunk(b)) continue;
            const below = dim.getBlock({ x: b.location.x, y: b.location.y - 1, z: b.location.z });
            if (!below || !below.isAir) continue;
            const spot = { x: cx + 0.5, y: b.location.y - HANG_DROP, z: cz + 0.5 };
            const d = Math.hypot(spot.x - loc.x, spot.y - loc.y, spot.z - loc.z);
            if (d < bestD) { bestD = d; best = spot; }
        } catch (e) {}
    }
    return best;
}

// Revisa toda la zona y devuelve la flor mas cercana
function findFlower(dim, loc) {
    const bx = Math.floor(loc.x), by = Math.floor(loc.y), bz = Math.floor(loc.z);
    for (const [ox, oz] of TREE_OFFSETS) {
        if (Math.abs(ox) > FLOWER_SEARCH_RADIUS || Math.abs(oz) > FLOWER_SEARCH_RADIUS) continue;
        for (let oy = 1; oy >= -6; oy--) {
            const x = bx + ox, y = by + oy, z = bz + oz;
            try {
                const b = dim.getBlock({ x, y, z });
                if (!b || !FLOWERS.has(b.typeId)) continue;
                const h = TALL_FLOWERS.has(b.typeId) ? 1.6 : 0.8;
                if (!dim.getBlock({ x, y: y + Math.ceil(h), z })?.isAir) continue;
                return { type: "pollinate", x: x + 0.5, y: y + h, z: z + 0.5, flower: b.typeId };
            } catch (e) {}
        }
    }
    return null;
}

function startTask(entity, task, event = "boh:anuro_script_on") {
    task.start = system.currentTick;
    tasks.set(entity.id, task);
    entity.triggerEvent(event);
}

function endTask(entity, resume = true) {
    tasks.delete(entity.id);
    cooldown.set(entity.id, system.currentTick + 10 + rnd(20));
    if (resume) entity.triggerEvent("boh:anuro_resume");
}

function toGround(entity) {
    tasks.delete(entity.id);
    entity.triggerEvent("boh:anuro_switch_to_ground");
}

function wake(entity) {
    tasks.delete(entity.id);
    perched.delete(entity.id);
    try { entity.clearVelocity(); } catch (e) {}
    entity.triggerEvent("boh:anuro_wake");
    cooldown.set(entity.id, system.currentTick + 20);
}

function pollinate(dim, task) {
    try {
        dim.spawnParticle("minecraft:crop_growth_emitter", { x: task.x, y: task.y, z: task.z });
        if (TALL_FLOWERS.has(task.flower) || Math.random() >= POLLINATE_SPREAD_CHANCE) return;
        const fx = Math.floor(task.x), fy = Math.floor(task.y), fz = Math.floor(task.z);
        for (let i = 0; i < 8; i++) {
            const x = fx + rnd(5) - 2, z = fz + rnd(5) - 2;
            if (x === fx && z === fz) continue;
            const at = dim.getBlock({ x, y: fy, z });
            const under = dim.getBlock({ x, y: fy - 1, z });
            if (at && under && at.isAir && FLOWER_GROUND.has(under.typeId)) {
                at.setType(task.flower);
                dim.spawnParticle("minecraft:crop_growth_emitter", { x: x + 0.5, y: fy + 0.5, z: z + 0.5 });
                return;
            }
        }
    } catch (e) {}
}

// Avanza la tarea en curso (cada tick)
function runTask(mob, dim, task, tick, decide, night) {
    if (task.type === "fly") {
        if (tick > task.until) { endTask(mob); return; }
        const p = mob.location;
        if (!task.to || Math.random() < 1 / 30 || Math.hypot(task.to.x - p.x, task.to.y - p.y, task.to.z - p.z) < 1.2) {
            task.to = batTarget(dim, p) ?? task.to;
        }
        if (task.to) batSteer(mob, task, task.to, 0.32, 0.05);
        return;
    }
    if (task.type === "walk") {
        const r = walkStep(mob, dim, task);
        if (r === "fallo") toGround(mob);
        if (r === "llego") {
            task.type = "climb";
            task.until = tick + 400;
            mob.triggerEvent("boh:anuro_climb_on");
        }
        return;
    }
    if (task.type === "climb") {
        const r = climbStep(mob, dim, task);
        if (r === "fallo") endTask(mob);
        if (r === "llego") {
            tasks.delete(mob.id);
            mob.clearVelocity();
            if (night) {
                mob.triggerEvent("boh:anuro_perch_on");
                perched.set(mob.id, tick + pick(HANG_TIME));
            } else {
                mob.triggerEvent("boh:anuro_sleep_on");
            }
        }
        return;
    }
    if (task.type === "feed") {
        batSteer(mob, task, task, 0.08, 0.02);
        if (tick % 10 === 0) dim.spawnParticle("minecraft:crop_growth_emitter", { x: task.x, y: task.y - 0.2, z: task.z });
        if (tick > task.until) { pollinate(dim, task); endTask(mob); }
        return;
    }

    // Ir a una flor o a un techo
    if (task.type === "sleep" && night) { endTask(mob); return; }
    if (tick - task.start > SEEK_TIMEOUT) { endTask(mob); return; }
    const p = mob.location;
    if (decide) {   // atascado contra algo: abandonar
        if (task.last && Math.hypot(p.x - task.last.x, p.y - task.last.y, p.z - task.last.z) < 0.3) { endTask(mob); return; }
        task.last = p;
    }
    const flat = Math.hypot(task.x - p.x, task.z - p.z);
    if (Math.hypot(flat, task.y - p.y) < 0.7) {
        if (task.type === "sleep") {
            tasks.delete(mob.id);
            mob.teleport({ x: task.x, y: task.y, z: task.z }, { dimension: dim, keepVelocity: false });
            mob.clearVelocity();
            mob.triggerEvent("boh:anuro_sleep_on");
        } else {
            task.type = "feed";
            task.v = { x: 0, y: 0, z: 0 };
            task.until = tick + FEED_TICKS;
        }
        return;
    }
    // llega desde un poco arriba y baja en picado
    batSteer(mob, task, { x: task.x, y: task.y + (flat > 3 ? 1.5 : 0), z: task.z }, Math.min(SEEK_SPEED, 0.08 + flat * 0.1), 0.02);
}

system.runInterval(() => {
    const tick = system.currentTick;
    const decide = tick % 10 === 0;
    const night = isNight();

    for (const dimId of DIMENSIONS) {
        let dim;
        try { dim = world.getDimension(dimId); } catch (e) { continue; }
        let mobs = [];
        try { mobs = dim.getEntities({ type: ENTITY_ID }); } catch (e) { continue; }

        for (const mob of mobs) {
            try {
                if (!isValidEntity(mob)) continue;
                const id = mob.id;
                const sleeping = mob.getProperty("boh:anuro_sleeping") === true;
                const hanging = mob.getProperty("boh:anuro_hanging") === true;
                const resting = sleeping || hanging;

                // Agua: salir siempre, tiene prioridad sobre todo
                if (!resting && mob.isInWater) {
                    if (tasks.has(id) || mob.getProperty("boh:anuro_air") !== true) endTask(mob);
                    escapeWater(mob, dim);
                    continue;
                }

                // Escalada: la animacion usa esta propiedad
                const climbing = !resting && (tasks.get(id)?.type === "climb" ||
                    (!tasks.has(id) && mob.getProperty("boh:anuro_air") !== true && mob.isClimbing === true));
                if (mob.getProperty("boh:anuro_climbing") !== climbing) mob.setProperty("boh:anuro_climbing", climbing);

                // Sonido de aleteo al despegar
                const air = mob.getProperty("boh:anuro_air") === true;
                if (air && lastAir.get(id) === false && !resting) {
                    dim.playSound("mob.bat.takeoff", mob.location, { volume: 0.5, pitch: 1.0 + Math.random() * 0.3 });
                }
                lastAir.set(id, air);

                // ── Dormido o colgado ──
                if (resting) {
                    if (!decide) continue;
                    const above = dim.getBlock({ x: Math.floor(mob.location.x), y: Math.floor(mob.location.y + HANG_DROP + 0.2), z: Math.floor(mob.location.z) });
                    const roofOk = !above || (!above.isAir && !above.isLiquid);
                    if (!roofOk) wake(mob);
                    else if (sleeping && night && Math.random() < 0.3) wake(mob);
                    // colgado: se baja al acabar el rato, al amanecer o si se perdio al recargar
                    else if (hanging && (!night || tick > (perched.get(id) ?? 0))) wake(mob);
                    continue;
                }

                // ── Comiendo: sin tareas (con watchdog por si se atasca) ──
                if (mob.getProperty("boh:anuro_eating") === true) {
                    tasks.delete(id);
                    const since = eatingSince.get(id) ?? tick;
                    eatingSince.set(id, since);
                    if (tick - since > 120) {
                        eatingSince.delete(id);
                        try { mob.runCommand("replaceitem entity @s slot.weapon.mainhand 0 air"); } catch (e) {}
                        mob.triggerEvent("boh:anuro_reset");
                    }
                    continue;
                }
                eatingSince.delete(id);

                // ── Watchdog: ocupado por script pero sin tarea (se perdio al recargar/descargar) ──
                if (decide && !tasks.has(id) && mob.getProperty("boh:anuro_busy") === true) {
                    mob.triggerEvent("boh:anuro_reset");
                    continue;
                }

                const task = tasks.get(id);
                if (task) runTask(mob, dim, task, tick, decide, night);

                // ── Decidir (libre o volando sin rumbo) ──
                if (!decide || (tasks.has(id) && tasks.get(id).type !== "fly")) continue;
                if ((cooldown.get(id) ?? 0) > tick) continue;

                let phase = phases.get(id);
                if (!phase || phase.air !== air) {
                    let dur = pick(air ? AIR_TIME : GROUND_TIME);
                    if (!night) dur = air ? Math.round(dur / DAY_SLEEP_MULT) : dur * DAY_SLEEP_MULT;
                    phase = { air, until: tick + dur, since: tick, triedTree: false };
                    phases.set(id, phase);
                }

                if (!air) {
                    // En el suelo: solo aqui puede ir a un arbol, caminando
                    if (!phase.triedTree && mob.isOnGround && tick - phase.since > 40) {
                        phase.triedTree = true;
                        if (Math.random() < (night ? TREE_CHANCE_NIGHT : TREE_CHANCE_DAY)) {
                            const tree = findTree(dim, mob.location);
                            if (tree) { startTask(mob, tree, "boh:anuro_walk_on"); continue; }
                            if (!night) {
                                const spot = findCeiling(dim, mob.location);
                                if (spot) { startTask(mob, { type: "sleep", ...spot }); continue; }
                            }
                        }
                        // de dia insiste: reintenta ir a dormir un poco despues
                        if (!night) { phase.triedTree = false; phase.since = tick; }
                    }
                    if (tick > phase.until) mob.triggerEvent("boh:anuro_switch_to_air");
                    continue;
                }

                // Hay fruta cerca: vuelo normal (con recogida de objetos)
                if (fruitNear(dim, mob)) {
                    endTask(mob);
                    cooldown.set(id, tick + 100);
                    continue;
                }

                // En el aire: polinizar
                if ((lastPollinate.get(id) ?? 0) < tick) {
                    const flower = findFlower(dim, mob.location);
                    lastPollinate.set(id, tick + (flower ? POLLINATE_COOLDOWN : 80));
                    if (flower) { startTask(mob, flower); continue; }
                }

                // Aterrizar (de dia tiene sueño y baja antes)
                if (tick > phase.until || (!night && tick - phase.since > 100 && Math.random() < 0.08 * DAY_SLEEP_MULT)) {
                    // de dia, 1/4 de las veces vuela directo a dormir en un techo
                    if (!night && Math.random() < FLY_TO_SLEEP_CHANCE) {
                        const spot = findCeiling(dim, mob.location);
                        if (spot) { startTask(mob, { type: "sleep", ...spot }); continue; }
                    }
                    const top = dim.getTopmostBlock({ x: Math.floor(mob.location.x), z: Math.floor(mob.location.z) });
                    if (top && !top.isLiquid) { toGround(mob); continue; }
                }

                if (!tasks.has(id)) startTask(mob, { type: "fly", until: tick + 100 + rnd(100) });
            } catch (e) {}
        }
    }
}, 1);

// Si le hacen daño dormido o colgado, despierta
world.afterEvents.entityHurt.subscribe(({ hurtEntity }) => {
    try {
        if (hurtEntity.typeId !== ENTITY_ID) return;
        cooldown.set(hurtEntity.id, system.currentTick + 60);   // dejar que huya
        if (hurtEntity.getProperty("boh:anuro_sleeping") === true || hurtEntity.getProperty("boh:anuro_hanging") === true) wake(hurtEntity);
        else if (tasks.has(hurtEntity.id) || hurtEntity.getProperty("boh:anuro_air") !== true) {
            tasks.delete(hurtEntity.id);
            hurtEntity.triggerEvent("boh:anuro_resume");
        }
    } catch (e) {}
});

world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => {
    tasks.delete(removedEntityId);
    cooldown.delete(removedEntityId);
    lastAir.delete(removedEntityId);
    eatingSince.delete(removedEntityId);
    lastPollinate.delete(removedEntityId);
    phases.delete(removedEntityId);
    perched.delete(removedEntityId);
});

// Termino de comer una fruta (evento lanzado por boh:anuro_eat_done): cura un poco.
system.afterEvents.scriptEventReceive.subscribe(({ id, sourceEntity: m }) => {
    if (id !== "boh:anuro_ate" || !m) return;
    try {
        const hp = m.getComponent("minecraft:health");
        hp?.setCurrentValue(Math.min(hp.effectiveMax, hp.currentValue + 2));
        m.dimension.spawnParticle("minecraft:heart_particle", { x: m.location.x, y: m.location.y + 0.7, z: m.location.z });
        cooldown.set(m.id, system.currentTick + 100);
    } catch (e) {}
});
