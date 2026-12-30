import { world, system, EquipmentSlot, ItemStack } from "@minecraft/server";

/* =====================================================================
   ICHTYORNIS  (both:ichtyornis)
   - Pesca: picada hacia peces poco profundos, el pez se monta (rider) en el
     hocico, se ahoga y el ave se lo come. Con rider no busca otros peces.
   - Guante de Maip: el ave domesticada se posa en el brazo del dueño.
   - Lanzamiento: atacar con el guante y el ave en el brazo la lanza al agua
     a buscar un pez para el dueño (follow_owner y teleport apagados).
   - Planeo + inclinación dinámica (la inclinación visual la hace el RP).
   - Cría: llamada extra al azar en el suelo cada 20 s.
   ===================================================================== */

const ID = "both:ichtyornis";
const GLOVE = "both:clawed_glove";
const DIMS = ["overworld", "nether", "the_end"];

/* ---------- ajustes ---------- */
const CFG = {
    HUNT_RANGE: 20,            // radio de búsqueda de peces (pesca libre)
    FETCH_RANGE: 32,           // radio de búsqueda cuando fue lanzado
    FETCH_TIME: 600,           // 30 s sin follow_owner mientras busca
    FETCH_BREATH: 400,         // 20 s de respiración acuática oculta para el pez
    RELEASE_DIST: 4,           // suelta el pez a 4 bloques del dueño
    HUNT_COOLDOWN: 400,        // 20 s entre pescas libres
    HUNT_TIMEOUT: 100,         // 5 s para atrapar; si no, sale del agua
    RETRY_COOLDOWN: 300,       // 15 s de espera tras fallar
    GRAB_RADIUS: 2.5,          // alcance horizontal para atrapar
    GRAB_HEIGHT: 2.5,          // alcance vertical para atrapar
    RISE_HEIGHT: 3,            // sube 3 bloques antes de planear
    GLIDE_PUSH: 0.3,           // velocidad extra al empezar a planear
    GLIDE_PUSH_TICKS: 8,       // el empujón se desvanece en 0.4 s
    LIFT_TICKS: 60,            // 3 s subiendo con el pez antes de comerlo
    EATING_TICKS: 78,          // dura la animación de comer
    SWALLOW_TICK: 50,          // momento en que el pez desaparece
    CRUISE_SPEED: 0.45,        // vuelo continuo
    CRUISE_HEIGHT: 5,          // bloques sobre agua/suelo
    CRUISE_MIN: 300,           // 15 s a 25 s antes de buscar tierra
    CRUISE_MAX: 500,
    DIVE_SPEED: 0.68,
    GLIDE_SPEED: 0.5,
    CARRY_RELEASE_MAX: 460,    // seguridad: suelta el pez si pasa de ~23 s
    EAT_TICKS: 60,             // tiempo con el pez en el hocico antes de comerlo
    DROWN_DAMAGE: 1,           // daño por ahogamiento cada 10 ticks
    EAT_HEAL: 4,
    LAUNCH_POWER: 0.9,
    DELIVER_AS_ITEM: false,    // true = al soltar, el pez se convierte en item
    BABY_CALL_INTERVAL: 400,   // 20 s
    BABY_CALL_CHANCE: 0.75,
    PERCH_RANGE: 10,
    LAUNCH_DELAY: 7,           // ticks de agachado antes de soltar el ave (coincide con la animación)
    LAUNCH_ANIM_TICKS: 12,     // duración de animation.player.ichtyornis_launch
    LAUNCH_SPEED: 1.1,         // velocidad del disparo inicial
    BOOST_TICKS: 8,            // ticks que va 'disparada' antes de planear
};

const PREY_DENY = new Set(["boh:dunkleosteus", "boh:pleciosaurus", "boh:archelon", "boh:diplocaulus"]);
const FISH_ITEM_BY_TYPE = {
    "minecraft:cod": "minecraft:cod",
    "minecraft:salmon": "minecraft:salmon",
    "minecraft:tropical_fish": "minecraft:tropical_fish",
    "minecraft:pufferfish": "minecraft:pufferfish",
};

/* ---------- utilidades ---------- */
const valid = (e) => {
    try { return typeof e?.isValid === "function" ? e.isValid() : !!e?.isValid; } catch { return false; }
};
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const len = (v) => Math.hypot(v.x, v.y, v.z);
const dist = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
const dist2d = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const isBaby = (e) => { try { return !!e.getComponent("minecraft:is_baby"); } catch { return false; } };
const isTamed = (e) => { try { return !!e.getComponent("minecraft:is_tamed"); } catch { return false; } };
const setProp = (e, k, v) => { try { e.setProperty(k, v); } catch { } };
const trig = (e, ev) => { try { e.triggerEvent(ev); } catch { } };
const isWaterId = (id) => !!id && /water$|kelp|seagrass|bubble_column/.test(id);
const blockId = (dim, x, y, z) => {
    try { return dim.getBlock({ x: Math.floor(x), y: Math.floor(y), z: Math.floor(z) })?.typeId; } catch { return undefined; }
};

function ridersOf(e) {
    try { return e.getComponent("minecraft:rideable")?.getRiders() ?? []; } catch { return []; }
}
function isRiding(e) {
    try { return e.getComponent("minecraft:riding")?.entityRidingOn !== undefined; } catch { return false; }
}
function hasGlove(player) {
    try {
        const eq = player.getComponent("minecraft:equippable");
        return eq?.getEquipment(EquipmentSlot.Mainhand)?.typeId === GLOVE ||
               eq?.getEquipment(EquipmentSlot.Offhand)?.typeId === GLOVE;
    } catch { return false; }
}
function playerById(id) {
    if (!id) return undefined;
    return world.getAllPlayers().find((p) => p.id === id);
}
function ownerOf(bird) {
    const p = playerById(bird.getDynamicProperty("both:ichty_owner"));
    if (p && valid(p)) return p;
    return undefined;
}

/* ---------- sentar / levantar agachado: solo el dueño puede (igual que la alca) ---------- */
try {
    world.beforeEvents.playerInteractWithEntity?.subscribe((ev) => {
        const { player, target } = ev;
        if (target?.typeId !== ID || !player?.isSneaking || !isTamed(target)) return;
        const owner = target.getDynamicProperty("both:ichty_owner");
        if (owner && owner !== player.id) ev.cancel = true;
    });
} catch { }

/* ---------- registro del dueño al domesticar ---------- */
world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => {
    if (eventId !== "both:ichty_on_tame" || entity?.typeId !== ID) return;
    try {
        const p = entity.dimension.getPlayers({ location: entity.location, maxDistance: 12, closest: 1 })[0];
        if (p) entity.setDynamicProperty("both:ichty_owner", p.id);
        entity.dimension.spawnParticle("minecraft:heart_particle", { ...entity.location, y: entity.location.y + 1 });
    } catch { }
}, { entityTypes: [ID], eventTypes: ["both:ichty_on_tame"] });

/* =====================================================================
   PECES (presas)
   ===================================================================== */
function isPrey(f) {
    if (!valid(f) || PREY_DENY.has(f.typeId) || f.hasTag("ichty_taken")) return false;
    try {
        if (f.getComponent("minecraft:riding")?.entityRidingOn !== undefined) return false;
        const hp = f.getComponent("minecraft:health");
        if (hp && hp.effectiveMax > 12) return false;     // solo peces pequeños
    } catch { }
    return true;
}
// "poco profundo": hay aire a menos de 6 bloques sobre el pez
function isReachable(f) {
    const l = f.location, dim = f.dimension;
    for (let dy = 0; dy <= 6; dy++) {
        if (!isWaterId(blockId(dim, l.x, l.y + dy, l.z))) return true;
    }
    return false;
}
function findPrey(bird, range) {
    let best, bestD = Infinity;
    try {
        const list = bird.dimension.getEntities({ location: bird.location, maxDistance: range, families: ["fish"] });
        for (const f of list) {
            if (!isPrey(f)) continue;
            const d = dist(f.location, bird.location);
            if (d >= bestD) continue;
            if (!isReachable(f)) continue;
            best = f; bestD = d;
        }
    } catch { }
    return best;
}
function waterTop(dim, loc) {
    for (let dy = 0; dy >= -24; dy--) {
        if (isWaterId(blockId(dim, loc.x, loc.y + dy, loc.z))) {
            let y = Math.floor(loc.y + dy);
            while (isWaterId(blockId(dim, loc.x, y + 1, loc.z))) y++;
            return y + 1;
        }
    }
    return undefined;
}

/* =====================================================================
   MÁQUINA DE ESTADOS POR AVE
   modos: search (lanzada, planea buscando) | dive (picada) | climb (sale del agua)
          carry (lleva el pez al dueño) | eat (se come el pez) | idle
   ===================================================================== */
const S = new Map();      // bird.id -> estado
const cooldowns = new Map();

function endCycle(b, s) {
    S.delete(b.id);
    if (s.held && valid(s.held)) { try { s.held.removeTag("ichty_taken"); } catch { } }
    if (!valid(b)) return;
    setProp(b, "both:ichty_eating", false);
    trig(b, isTamed(b) ? "both:ichty_resume_tamed" : "both:ichty_resume");
    try { startCruise(b); } catch { }
}

function startScripted(b, s) {
    trig(b, "both:ichty_script_on");
    setProp(b, "both:ichty_fetch", s.fetch ? 1 : 0);
}

// Vuelo dirigido por impulsos: acerca la velocidad actual a la deseada.
function steer(b, desired, gain = 0.35) {
    try {
        const v = b.getVelocity();
        b.applyImpulse({ x: (desired.x - v.x) * gain, y: (desired.y - v.y) * gain, z: (desired.z - v.z) * gain });
        const vv = { x: v.x + (desired.x - v.x) * gain, y: v.y + (desired.y - v.y) * gain, z: v.z + (desired.z - v.z) * gain };
        const h = Math.hypot(vv.x, vv.z);
        if (h > 0.02) {
            // orientación + inclinación dinámica (cabeceo según la pendiente de vuelo)
            const yaw = Math.atan2(-vv.x, vv.z) * 180 / Math.PI;
            const pitch = clamp(-Math.atan2(vv.y, h) * 180 / Math.PI, -60, 75);
            b.setRotation({ x: pitch, y: yaw });
        }
    } catch { }
}
function toward(from, to, speed) {
    const d = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z };
    const l = len(d) || 1;
    return { x: d.x / l * speed, y: d.y / l * speed, z: d.z / l * speed };
}

function beginHunt(b, s, prey) {
    s.mode = "rise"; s.prey = prey; s.t = 0; s.riseFrom = b.location.y; s.noGlide = false;
    setProp(b, "both:ichty_state", 0);
}

// Monta el pez en el ave. Si la API no lo logra, lo acerca y fuerza el rider con /ride.
function forceRide(b, rideable, prey) {
    const mounted = () => ridersOf(b).some((r) => r.id === prey.id);
    try { rideable.addRider(prey); } catch { }
    if (mounted()) return true;
    try { prey.teleport(b.location); rideable.addRider(prey); } catch { }
    if (mounted()) return true;
    try {
        b.addTag("ichty_grabber");
        prey.runCommand("ride @s start_riding @e[type=both:ichtyornis,tag=ichty_grabber,c=1] teleport_rider");
    } catch { }
    try { b.removeTag("ichty_grabber"); } catch { }
    return mounted();
}
// no atrapó: sale del agua y luego espera RETRY_COOLDOWN
function giveUp(s) {
    s.mode = "retreat"; s.prey = undefined; s.t = 0;
}

// pez del ave: montado de verdad o cargado a la fuerza
function fishOf(b, s) {
    return ridersOf(b)[0] ?? (s?.held && valid(s.held) ? s.held : undefined);
}
// si el juego rechaza la montura, el pez se mueve con el hocico cada tick
function holdFish(b, s) {
    if (!s.held) return;
    if (!valid(s.held)) { s.held = undefined; return; }
    try {
        const d = b.getViewDirection(), l = b.location;
        s.held.teleport({ x: l.x + d.x * 0.55, y: l.y + 0.45, z: l.z + d.z * 0.55 });
        s.held.clearVelocity();
    } catch { }
}

// punto justo delante del dueño
function frontOf(player) {
    const l = player.location, v = player.getViewDirection();
    const h = Math.hypot(v.x, v.z) || 1;
    const p = { x: l.x + v.x / h * 1.6, y: l.y + 0.2, z: l.z + v.z / h * 1.6 };
    const id = blockId(player.dimension, p.x, p.y, p.z);
    return !id || id === "minecraft:air" || isWaterId(id) ? p : { x: l.x, y: l.y + 0.2, z: l.z };
}
const isSolid = (id) => !!id && id !== "minecraft:air" && !isWaterId(id);

function grab(b, s) {
    const prey = s.prey;
    const rideable = b.getComponent("minecraft:rideable");
    if (!valid(prey) || !rideable || rideable.getRiders().length > 0) return false;
    try { prey.addTag("ichty_taken"); } catch { return false; }
    // el pez se monta en el hocico (rider)
    if (!forceRide(b, rideable, prey)) {
        console.warn(`[ichtyornis] montura rechazada por ${prey.typeId}; se carga a la fuerza`);
        s.held = prey;
        holdFish(b, s);
    }
    if (prey.typeId === "boh:thoracopterus") setProp(prey, "boh:carried", true);
    if (!s.fetch && isTamed(b)) {
        s.fetch = true;
        s.ownerId = b.getDynamicProperty("both:ichty_owner");
        s.until = system.currentTick + CFG.FETCH_TIME;
    }
    if (s.fetch) {
        // respiración acuática oculta para que llegue vivo hasta el dueño
        try { prey.addEffect("water_breathing", CFG.FETCH_BREATH, { amplifier: 0, showParticles: false }); } catch { }
        s.mode = "climb"; s.t = 0;
        setProp(b, "both:ichty_fetch", 2);
    } else {
        try { prey.addEffect("water_breathing", CFG.FETCH_BREATH, { amplifier: 0, showParticles: false }); } catch { }
        s.mode = "lift"; s.t = 0;
    }
    try { b.dimension.playSound("random.splash", b.location, { volume: 0.7, pitch: 1.2 }); } catch { }
    setProp(b, "both:ichty_state", 0);
    return true;
}

function releaseFish(b, s, owner) {
    const riders = ridersOf(b);
    if (s.held && valid(s.held)) riders.push(s.held);
    s.held = undefined;
    const rideable = b.getComponent("minecraft:rideable");
    try { rideable?.ejectRiders(); } catch { }
    for (const f of riders) {
        try {
            f.removeTag("ichty_taken");
            if (f.typeId === "boh:thoracopterus") setProp(f, "boh:carried", false);
            if (owner && owner.dimension.id === b.dimension.id) f.teleport(frontOf(owner));
            if (CFG.DELIVER_AS_ITEM && FISH_ITEM_BY_TYPE[f.typeId]) {
                const loc = f.location;
                f.remove();
                b.dimension.spawnItem(new ItemStack(FISH_ITEM_BY_TYPE[f.typeId], 1), loc);
            }
        } catch { }
    }
}

function tickBird(b, s, now) {
    if (!valid(b)) { S.delete(b.id); return; }
    const loc = b.location, dim = b.dimension;
    const owner = s.fetch ? playerById(s.ownerId) : undefined;

    // ---- abortos
    if (b.getComponent("minecraft:health")?.currentValue <= 0) { S.delete(b.id); return; }
    if (s.fetch && s.mode !== "carry" && s.mode !== "eat" && s.mode !== "lift" && now > s.until) {
        releaseFish(b, s); endCycle(b, s); return;
    }
    if (s.fetch && !owner && s.mode !== "eat") { releaseFish(b, s); endCycle(b, s); return; }

    holdFish(b, s);

    switch (s.mode) {
        /* ---------- planeo hacia el agua tras el lanzamiento ---------- */
        case "search": {
            if (s.boost > 0) {                       // disparo inicial hacia donde miraba el jugador
                s.boost--;
                steer(b, { x: s.view.x * CFG.LAUNCH_SPEED, y: s.view.y * CFG.LAUNCH_SPEED + 0.04, z: s.view.z * CFG.LAUNCH_SPEED }, 0.5);
                setProp(b, "both:ichty_state", 0);
                break;
            }
            s.t++;
            if (s.t % 6 === 0) {
                const prey = findPrey(b, CFG.FETCH_RANGE);
                if (prey) { beginHunt(b, s, prey); break; }
                s.top = waterTop(dim, loc);
            }
            const h = s.dir;
            const targetY = s.top !== undefined ? s.top + 7 : loc.y;
            const vy = clamp((targetY - loc.y) * 0.06, -0.18, 0.12);
            steer(b, { x: h.x * CFG.GLIDE_SPEED, y: vy, z: h.z * CFG.GLIDE_SPEED }, 0.25);
            setProp(b, "both:ichty_state", 0);
            if (owner && dist2d(loc, owner.location) > 70) { endCycle(b, s); }
            break;
        }
        /* ---------- ve al pez: sube aleteando antes de planear ---------- */
        case "rise": {
            s.t++;
            const prey = s.prey;
            if (!valid(prey) || !isPrey(prey)) { if (s.fetch) { s.mode = "search"; s.t = 0; } else giveUp(s); break; }
            const dx = prey.location.x - loc.x, dz = prey.location.z - loc.z, h = Math.hypot(dx, dz) || 1;
            steer(b, { x: dx / h * 0.08, y: 0.3, z: dz / h * 0.08 }, 0.5);
            setProp(b, "both:ichty_state", 0);
            const high = loc.y - s.riseFrom >= CFG.RISE_HEIGHT;
            if (high || s.t > 40) { s.mode = "dive"; s.diveTicks = 0; s.noGlide = !high; s.push = high ? CFG.GLIDE_PUSH_TICKS : 0; }   // sin altura no planea
            break;
        }
        /* ---------- picada ---------- */
        case "dive": {
            s.diveTicks++;
            const prey = s.prey;
            if (!valid(prey) || !isPrey(prey) || s.diveTicks > CFG.HUNT_TIMEOUT) {
                s.prey = undefined;
                if (s.fetch) { s.mode = "search"; s.t = 0; } else giveUp(s);
                break;
            }
            const aim = { x: prey.location.x, y: prey.location.y + 0.45, z: prey.location.z };
            const d = dist(loc, aim);
            // planeo: velocidad progresiva mientras baja
            const sp = clamp(CFG.GLIDE_SPEED + s.diveTicks * 0.012, CFG.GLIDE_SPEED, CFG.DIVE_SPEED);
            const push = s.push > 0 ? CFG.GLIDE_PUSH * (s.push-- / CFG.GLIDE_PUSH_TICKS) : 0;   // empujón al planear
            steer(b, toward(loc, aim, sp + push), push > 0 ? 0.6 : 0.4);
            setProp(b, "both:ichty_state", s.noGlide ? 0 : 2);   // misma animación hasta atrapar o agotar los 5 s
            const near = dist2d(loc, aim) <= CFG.GRAB_RADIUS && Math.abs(loc.y - aim.y) <= CFG.GRAB_HEIGHT;
            if ((d < 1.5 || near) && !grab(b, s)) { if (s.fetch) { s.mode = "search"; s.t = 0; } else giveUp(s); }
            break;
        }
        /* ---------- falló: sale del agua y espera para reintentar ---------- */
        case "retreat": {
            s.t++;
            const wet = isWaterId(blockId(dim, loc.x, loc.y, loc.z));
            const low = wet || isWaterId(blockId(dim, loc.x, loc.y - 2, loc.z));
            const dir = b.getViewDirection();
            steer(b, { x: dir.x * 0.15, y: low || s.t < 14 ? 0.36 : 0.12, z: dir.z * 0.15 }, 0.5);
            setProp(b, "both:ichty_state", 0);
            if ((s.t > 18 && !low) || s.t > 100) {
                cooldowns.set(b.id, now + CFG.RETRY_COOLDOWN);
                endCycle(b, s);
            }
            break;
        }
        /* ---------- vuelo continuo ---------- */
        case "cruise": {
            s.t++;
            if (!canCruise(b)) { land(b); break; }
            if (s.t % 10 === 0 && !isTamed(b) && offeredFood(b)) { land(b); break; }
            let ground, water = false;
            for (let dy = 0; dy <= 16; dy++) {
                const id = blockId(dim, loc.x, loc.y - dy, loc.z);
                if (id && id !== "minecraft:air") { ground = Math.floor(loc.y - dy) + 1; water = isWaterId(id); break; }
            }
            if (s.t > s.length && ground !== undefined && !water) { land(b); break; }   // nunca aterriza en agua
            const wet = isWaterId(blockId(dim, loc.x, loc.y, loc.z));
            let vy = ground === undefined ? -0.04 : clamp((ground + CFG.CRUISE_HEIGHT - loc.y) * 0.08, -0.1, 0.25);
            if (wet) vy = 0.4;
            if (s.t % 50 === 0) s.turn = (Math.random() - 0.5) * 0.05;
            s.yaw += s.turn;
            const o = isTamed(b) ? ownerOf(b) : undefined;
            if (o && o.dimension.id === dim.id && dist2d(loc, o.location) > 8) {
                s.yaw = Math.atan2(o.location.z - loc.z, o.location.x - loc.x);
                vy = Math.max(vy, clamp((o.location.y + 3 - loc.y) * 0.05, -0.1, 0.25));
            }
            if (isSolid(blockId(dim, loc.x + Math.cos(s.yaw) * 2.5, loc.y, loc.z + Math.sin(s.yaw) * 2.5))) {
                s.yaw += 0.25; vy = 0.32;
            }
            steer(b, { x: Math.cos(s.yaw) * CFG.CRUISE_SPEED, y: vy, z: Math.sin(s.yaw) * CFG.CRUISE_SPEED }, 0.3);
            setProp(b, "both:ichty_state", 0);
            break;
        }
        /* ---------- sale del agua con el pez ---------- */
        case "climb": {
            s.t++;
            const up = isWaterId(blockId(dim, loc.x, loc.y, loc.z)) || s.t < 14;
            steer(b, { x: 0, y: up ? 0.34 : 0.12, z: 0 }, 0.4);
            setProp(b, "both:ichty_state", 0);
            if (s.t > 18 && !isWaterId(blockId(dim, loc.x, loc.y, loc.z))) { s.mode = "carry"; s.carryStart = now; }
            break;
        }
        /* ---------- lleva el pez al dueño (follow_owner por IA, sin teleport) ---------- */
        case "carry": {
            if (!fishOf(b, s)) { endCycle(b, s); break; }       // el pez se perdió
            setProp(b, "both:ichty_state", 0);
            if (owner && owner.dimension.id === dim.id) {
                const front = frontOf(owner);
                const goal = { x: front.x, y: owner.location.y + 2, z: front.z };
                const v = toward(loc, goal, clamp(dist(loc, goal) * 0.12, 0.2, 0.55));
                const low = isWaterId(blockId(dim, loc.x, loc.y - 1.5, loc.z));
                const wall = isSolid(blockId(dim, loc.x + v.x * 4, loc.y, loc.z + v.z * 4));
                if (low || wall) v.y = Math.max(v.y, 0.32);
                steer(b, v, 0.4);
                const close = dist2d(loc, owner.location) <= CFG.RELEASE_DIST && Math.abs(loc.y - owner.location.y) < 4;
                if (close || now - s.carryStart > CFG.CARRY_RELEASE_MAX) {
                    releaseFish(b, s, owner);
                    try { dim.playSound("random.pop", loc, { volume: 0.8, pitch: 1.1 }); } catch { }
                    cooldowns.set(b.id, now + CFG.HUNT_COOLDOWN);
                    endCycle(b, s);
                }
            } else { releaseFish(b, s); endCycle(b, s); }
            break;
        }
        /* ---------- sube 3 s con el pez, sin atacarlo ---------- */
        case "lift": {
            s.t++;
            if (!fishOf(b, s)) { endCycle(b, s); break; }
            const wet = isWaterId(blockId(dim, loc.x, loc.y, loc.z));
            const dir = b.getViewDirection();
            steer(b, { x: dir.x * 0.1, y: wet ? 0.34 : 0.14, z: dir.z * 0.1 }, 0.4);
            setProp(b, "both:ichty_state", 0);
            if (s.t >= CFG.LIFT_TICKS) { s.mode = "eat"; s.t = 0; }
            break;
        }
        /* ---------- quieta en el aire, se lo come ---------- */
        case "eat": {
            s.t++;
            steer(b, { x: 0, y: 0.02, z: 0 }, 0.4);
            setProp(b, "both:ichty_state", 0);
            if (s.t === 1) setProp(b, "both:ichty_eating", true);
            if (s.t === CFG.SWALLOW_TICK) {
                const fish = fishOf(b, s);
                try { b.getComponent("minecraft:rideable")?.ejectRiders(); } catch { }
                s.held = undefined;
                if (fish && valid(fish)) { try { fish.remove(); } catch { } }
                try {
                    const hp = b.getComponent("minecraft:health");
                    hp?.setCurrentValue(Math.min(hp.effectiveMax, hp.currentValue + CFG.EAT_HEAL));
                    dim.playSound("random.eat", loc, { volume: 0.8, pitch: 1.2 });
                } catch { }
            }
            if (s.t >= CFG.EATING_TICKS) {
                cooldowns.set(b.id, now + CFG.HUNT_COOLDOWN);
                endCycle(b, s);      // apaga la animación de comer
            }
            break;
        }
    }
}

// Bucle de vuelo (cada tick solo recorre las aves activas)
system.runInterval(() => {
    const now = system.currentTick;
    for (const [id, s] of S) {
        const b = s.bird;
        if (!valid(b)) { S.delete(id); continue; }
        try { tickBird(b, s, now); } catch (e) { S.delete(id); }
    }
}, 1);

/* ---------- pesca libre (salvaje o domesticada sin rider) ---------- */
system.runInterval(() => {
    const now = system.currentTick;
    for (const dimId of DIMS) {
        let birds = [];
        try { birds = world.getDimension(dimId).getEntities({ type: ID }); } catch { continue; }
        for (const b of birds) {
            try {
                if (!valid(b) || isBaby(b) || (S.has(b.id) && S.get(b.id).mode !== "cruise")) continue;
                if (b.getProperty("both:ichty_state") !== 0) { endCycle(b, {}); continue; }   // quedó guiada al recargar
                if (isRiding(b)) continue;                       // posada en el brazo
                if (ridersOf(b).length > 0) continue;            // con rider (pez) no busca peces
                if ((cooldowns.get(b.id) ?? 0) > now) continue;
                const o = isTamed(b) ? ownerOf(b) : undefined;
                if (isTamed(b) && (!o || dist(o.location, b.location) > 40)) continue;
                const prey = findPrey(b, CFG.HUNT_RANGE);
                if (!prey) continue;
                const s = { bird: b, mode: "dive", prey, fetch: false, t: 0, diveTicks: 0 };
                S.set(b.id, s);
                startScripted(b, s);
                beginHunt(b, s, prey);
            } catch { }
        }
    }
}, 20);

/* =====================================================================
   GUANTE: posarse en el brazo
   ===================================================================== */
const ANIM_PERCH = "animation.player.ichtyornis_perch";
const ANIM_STOP = "animation.player.ichtyornis_perch_end";
const ANIM_LAUNCH = "animation.player.ichtyornis_launch";
const posing = new Set();
const animLock = new Set();   // jugadores con la animación de lanzamiento en curso
const winding = new Set();    // jugadores agachándose antes de soltar el ave
const sneakPrev = new Map();

function pose(player, on) {
    try {
        if (on && !posing.has(player.id)) { player.playAnimation(ANIM_PERCH); posing.add(player.id); }
        else if (!on && posing.has(player.id)) { player.playAnimation(ANIM_STOP); posing.delete(player.id); }
    } catch { }
}
function perchedBirds(player) {
    try { return (player.getComponent("minecraft:rideable")?.getRiders() ?? []).filter((r) => r.typeId === ID); }
    catch { return []; }
}

system.runInterval(() => {
    for (const player of world.getAllPlayers()) {
        try {
            const glove = hasGlove(player);
            const perched = perchedBirds(player);

            // sin guante (o agachado) -> se baja
            if (perched.length && !glove) {
                const rideable = player.getComponent("minecraft:rideable");
                for (const b of perched) {
                    try { rideable.ejectRider(b); } catch { }
                    try { b.teleport({ x: b.location.x, y: b.location.y + 0.3, z: b.location.z }); } catch { }
                }
            }
            if (!animLock.has(player.id)) pose(player, glove && perchedBirds(player).length > 0);

            // pide posarse solo si lleva guante
            const birds = player.dimension.getEntities({ type: ID, location: player.location, maxDistance: CFG.PERCH_RANGE });
            for (const b of birds) {
                if (!valid(b) || isBaby(b) || !isTamed(b) || (S.has(b.id) && S.get(b.id).mode !== "cruise")) continue;
                if (b.getDynamicProperty("both:ichty_owner") !== player.id) continue;
                if (ridersOf(b).length > 0) continue;
                const want = glove && perchedBirds(player).length === 0 && !isRiding(b);
                if (want && S.has(b.id)) land(b);
                trig(b, want ? "both:ichty_perch_on" : "both:ichty_perch_off");
            }
        } catch { }
    }
}, 10);

/* ---------- lanzamiento ---------- */
function launch(player, bird, toMob, keepPose = false) {
    const rideable = player.getComponent("minecraft:rideable");
    try { rideable.ejectRider(bird); } catch { }
    if (!keepPose) pose(player, false);
    const view = player.getViewDirection();
    const head = player.getHeadLocation();
    system.run(() => {
        if (!valid(bird) || !valid(player)) return;
        try {
            bird.teleport({ x: head.x + view.x * 1.2, y: head.y + view.y * 1.2 - 0.2, z: head.z + view.z * 1.2 },
                { dimension: player.dimension, facingLocation: { x: head.x + view.x * 8, y: head.y + view.y * 8, z: head.z + view.z * 8 } });
            trig(bird, "both:ichty_perch_off");
            if (toMob) { rest.set(bird.id, system.currentTick + 200); return; }     // ataque normal: la IA (owner_hurt_target) hace el resto
            const h = Math.hypot(view.x, view.z) || 1;
            const s = { bird, mode: "search", fetch: true, ownerId: player.id, dir: { x: view.x / h, z: view.z / h },
                        t: 0, until: system.currentTick + CFG.FETCH_TIME,
                        view: { x: view.x, y: view.y, z: view.z }, boost: CFG.BOOST_TICKS };
            S.set(bird.id, s);
            startScripted(bird, s);            // apaga follow_owner y teleport 30 s
            bird.applyImpulse({ x: view.x * CFG.LAUNCH_POWER, y: Math.max(view.y, 0.05) * CFG.LAUNCH_POWER + 0.15, z: view.z * CFG.LAUNCH_POWER });
            bird.dimension.playSound("mob.ghast.fireball", bird.location, { volume: 0.5, pitch: 1.6 });
        } catch { }
    });
}

function tryLaunch(player, toMob = false) {
    if (!player || player.typeId !== "minecraft:player" || !hasGlove(player)) return;
    const birds = perchedBirds(player);
    if (!birds.length) return;
    launch(player, birds[0], toMob);
}

// Agacharse con el guante y el ave en el brazo: animación de agachado y el ave sale disparada
// hacia donde mira el jugador (ya no se lanza golpeando el aire / bloques / usando el guante).
function startCrouchLaunch(player, bird) {
    const pid = player.id, bid = bird.id;
    winding.add(pid); animLock.add(pid);
    try { player.playAnimation(ANIM_LAUNCH, { blendOutTime: 0.15 }); } catch { }
    system.runTimeout(() => {
        winding.delete(pid);
        if (!valid(player) || !valid(bird)) return;
        const still = perchedBirds(player).find((b) => b.id === bid);
        if (still && hasGlove(player)) launch(player, still, false, true);
    }, CFG.LAUNCH_DELAY);
    system.runTimeout(() => {
        animLock.delete(pid);
        if (valid(player)) pose(player, false);      // deja el brazo en reposo al terminar
    }, CFG.LAUNCH_ANIM_TICKS + 2);
}

system.runInterval(() => {
    for (const player of world.getAllPlayers()) {
        try {
            const sn = player.isSneaking;
            const was = sneakPrev.get(player.id) ?? false;
            sneakPrev.set(player.id, sn);
            if (!sn || was || winding.has(player.id) || !hasGlove(player)) continue;
            const birds = perchedBirds(player);
            if (birds.length) startCrouchLaunch(player, birds[0]);
        } catch { }
    }
}, 2);

// golpear a un mob: el ave se suelta y ataca (owner_hurt_target)
world.afterEvents.entityHitEntity.subscribe(({ damagingEntity, hitEntity }) => {
    if (damagingEntity?.typeId === "minecraft:player") {
        if (perchedBirds(damagingEntity).length && hasGlove(damagingEntity) && hitEntity?.typeId !== ID) tryLaunch(damagingEntity, true);
    } else if (damagingEntity?.typeId === ID) {
        setProp(damagingEntity, "both:ichty_attack", true);
        system.runTimeout(() => { if (valid(damagingEntity)) setProp(damagingEntity, "both:ichty_attack", false); }, 14);
    }
});

/* =====================================================================
   CRÍA: llamada extra al azar, en el suelo, cada 20 s
   ===================================================================== */
const nextCall = new Map();
system.runInterval(() => {
    const now = system.currentTick;
    for (const dimId of DIMS) {
        let babies = [];
        try { babies = world.getDimension(dimId).getEntities({ type: ID }); } catch { continue; }
        for (const b of babies) {
            try {
                if (!valid(b) || !isBaby(b)) continue;
                const due = nextCall.get(b.id) ?? (now + 100 + Math.floor(Math.random() * 200));
                if (due > now) { nextCall.set(b.id, due); continue; }
                nextCall.set(b.id, now + CFG.BABY_CALL_INTERVAL);
                if (!b.isOnGround || isRiding(b) || Math.random() > CFG.BABY_CALL_CHANCE) continue;
                setProp(b, "both:ichty_calling", true);
                b.dimension.playSound("mob.micro.sing", b.location, { volume: 0.8, pitch: 1.5 });
                system.runTimeout(() => { if (valid(b)) setProp(b, "both:ichty_calling", false); }, 52);
            } catch { }
        }
    }
}, 20);

// limpieza de pez ligado a un ave muerta
world.afterEvents.entityDie.subscribe(({ deadEntity }) => {
    if (deadEntity?.typeId !== ID) return;
    S.delete(deadEntity.id); cooldowns.delete(deadEntity.id); nextCall.delete(deadEntity.id);
});

/* =====================================================================
   VUELO CONTINUO: en el agua o en modo aire vuela sin dejarse caer
   ===================================================================== */
const rest = new Map();
const FOOD = new Set(["minecraft:cod", "minecraft:salmon", "minecraft:tropical_fish", "minecraft:pufferfish",
    "minecraft:cooked_cod", "minecraft:cooked_salmon", "both:raw_small_fish_meat", "both:cooked_small_fish_meat",
    "both:raw_medium_fish_meat", "both:cooked_medium_fish_meat"]);
function offeredFood(b) {
    try {
        return b.dimension.getPlayers({ location: b.location, maxDistance: 9 }).some((p) =>
            FOOD.has(p.getComponent("minecraft:equippable")?.getEquipment(EquipmentSlot.Mainhand)?.typeId));
    } catch { return false; }
}
function canCruise(b) {
    if (!valid(b) || isBaby(b) || isRiding(b) || ridersOf(b).some((r) => r.typeId === "minecraft:player")) return false;
    if (b.getProperty("both:ichty_sit") || (rest.get(b.id) ?? 0) > system.currentTick) return false;
    if (b.getComponent("minecraft:leashable")?.isLeashed) return false;
    if (b.getDynamicProperty("both:ichty_owner")) {              // va a posarse en el guante
        const o = ownerOf(b);
        if (o && hasGlove(o) && dist(o.location, b.location) <= CFG.PERCH_RANGE) return false;
    }
    return true;
}
function startCruise(b) {
    if (S.has(b.id) || !canCruise(b)) return false;
    const v = b.getViewDirection();
    trig(b, "both:ichty_cruise_on");
    S.set(b.id, { bird: b, mode: "cruise", fetch: false, t: 0, turn: 0, yaw: Math.atan2(v.z, v.x),
        length: CFG.CRUISE_MIN + Math.random() * (CFG.CRUISE_MAX - CFG.CRUISE_MIN) });
    return true;
}
function land(b) {
    S.delete(b.id);
    trig(b, isTamed(b) ? "both:ichty_land_tamed" : "both:ichty_land");
}

system.runInterval(() => {
    for (const dimId of DIMS) {
        let birds = [];
        try { birds = world.getDimension(dimId).getEntities({ type: ID }); } catch { continue; }
        for (const b of birds) {
            try {
                if (!valid(b) || S.has(b.id) || isBaby(b)) continue;
                const air = b.getProperty("both:ichty_air");
                if (air && b.getProperty("both:ichty_sit")) { land(b); continue; }
                if (!air && isTamed(b) && b.getProperty("both:ichty_sit")) {       // sentada: se queda quieta
                    try { b.addEffect("slowness", 30, { amplifier: 255, showParticles: false }); } catch { }
                    continue;
                }
                if (air || b.isInWater) startCruise(b);
            } catch { }
        }
    }
}, 5);
