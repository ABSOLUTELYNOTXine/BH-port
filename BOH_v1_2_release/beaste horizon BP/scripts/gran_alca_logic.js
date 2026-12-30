import { world, system, ItemStack } from "@minecraft/server";

/* GRAN ALCA (both:gran_alca): alarma por rugido, huida al agua, salto y planeo,
   deslizamiento en hielo, sueño nocturno, domesticación lanzando pescado desde 5+ bloques (sin agacharse).
   Sentar / levantar: agachado + interactuar (solo el dueño). Interactuar normal abre el inventario. */

const ID = "both:gran_alca";
const CFG = {
    TAME_CHANCE: 1 / 6,      // la mitad que el lobo vanilla (1/3)
    TAME_MIN: 5,             // el jugador debe estar al menos a esta distancia (no hace falta agacharse)
    TAME_RANGE: 16,          // y como mucho a esta
    FOOD_RANGE: 8,
    STRONG_HP: 20,           // vida máxima mayor a esto = enemigo fuerte, huye
    LOW_HP: 10,              // con poca vida también huye
    SEE_RANGE: 12,           // ve amenazas de frente
    FEEL_RANGE: 4,           // las nota aunque estén detrás
    ALARM_RANGE: 24,         // alcance del rugido
    FLEE_TICKS: 200,
    WATER_RANGE: 16,
    JUMP_RANGE: 6,
    EXIT_RANGE: 20,          // busca orilla para salir del agua
    HUNT_RANGE: 16,          // detecta peces
    DIVE_RANGE: 9,           // distancia desde la que se lanza
    HUNT_COOLDOWN: 600,      // 30 s
    JUMP_COOLDOWN: 600,
    FALL_SPEED: -0.16,       // velocidad máxima de caída al planear
};
const FISH = new Set(["minecraft:cod", "minecraft:salmon", "minecraft:tropical_fish", "minecraft:pufferfish",
    "minecraft:cooked_cod", "minecraft:cooked_salmon", "both:raw_small_fish_meat", "both:cooked_small_fish_meat",
    "both:raw_medium_fish_meat", "both:cooked_medium_fish_meat"]);
const PREDATORS = new Set(["minecraft:polar_bear", "minecraft:wolf", "both:maip", "both:majungasaurus",
    "boh:hutaraptor", "both:stenonichus", "both:thylacine"]);
const ICE = new Set(["minecraft:ice", "minecraft:packed_ice", "minecraft:blue_ice", "minecraft:frosted_ice"]);

const S = new Map();   // id -> estado

const valid = (e) => { try { return typeof e?.isValid === "function" ? e.isValid() : !!e?.isValid; } catch { return false; } };
const has = (e, c) => { try { return !!e.getComponent(c); } catch { return false; } };
const isBaby = (e) => has(e, "minecraft:is_baby");
const isTamed = (e) => has(e, "minecraft:is_tamed");
const prop = (e, k) => { try { return e.getProperty(k); } catch { return undefined; } };
const setProp = (e, k, v) => { try { e.setProperty(k, v); } catch { } };
const trig = (e, ev) => { try { e.triggerEvent(ev); } catch { } };
const hp = (e) => { try { return e.getComponent("minecraft:health"); } catch { return undefined; } };
const dist2d = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const block = (dim, x, y, z) => { try { return dim.getBlock({ x: Math.floor(x), y: Math.floor(y), z: Math.floor(z) })?.typeId; } catch { return undefined; } };
const isWater = (id) => id === "minecraft:water" || id === "minecraft:flowing_water";
const isOpen = (id) => id === "minecraft:air" || isWater(id);
const sound = (e, id, volume = 1, pitch = 1) => { try { e.dimension.playSound(id, e.location, { volume, pitch }); } catch { } };
const particle = (e, id, dy = 0.8) => { try { e.dimension.spawnParticle(id, { x: e.location.x, y: e.location.y + dy, z: e.location.z }); } catch { } };
const freeze = (e, ticks) => { try { e.addEffect("slowness", ticks, { amplifier: 255, showParticles: false }); } catch { } };
const unfreeze = (e) => { try { e.removeEffect("slowness"); } catch { } };

function state(b) {
    let s = S.get(b.id);
    if (!s) { s = { bird: b, jumpCd: 0, slideCd: 0, hurtAt: -999 }; S.set(b.id, s); }
    s.bird = b;
    return s;
}

/* ---------- movimiento ---------- */
function push(b, x, z, y, gain = 0.5) {
    try {
        const v = b.getVelocity();
        b.applyImpulse({ x: (x - v.x) * gain, y: y === undefined ? 0 : y - v.y, z: (z - v.z) * gain });
        if (Math.hypot(x, z) > 0.02) b.setRotation({ x: 0, y: Math.atan2(-x, z) * 180 / Math.PI });
    } catch { }
}

function walkTo(b, goal, speed) {
    const l = b.location, d = dist2d(l, goal) || 1;
    const x = (goal.x - l.x) / d * speed, z = (goal.z - l.z) / d * speed;
    let y, gain = 0.5;
    const ahead = block(b.dimension, l.x + x * 4, l.y + 0.1, l.z + z * 4);
    const blocked = ahead && !isOpen(ahead) && !ahead.includes("snow_layer");
    if (b.isInWater) {
        // nadando: sube o baja con suavidad hacia la cota del objetivo (nunca el impulso de salto de 0.42)
        gain = 0.25;
        y = blocked ? 0.14 : Math.max(-0.06, Math.min(0.1, ((goal.y ?? l.y) - l.y) * 0.12));
    } else if (b.isOnGround && blocked) y = 0.42;
    push(b, x, z, y, gain);
}

function findWater(b, range, deep = false) {
    const l = b.location, dim = b.dimension;
    for (let r = 2; r <= range; r += 1) {
        for (let i = 0; i < 16; i++) {
            const a = i / 16 * Math.PI * 2;
            const x = l.x + Math.cos(a) * r, z = l.z + Math.sin(a) * r;
            for (let dy = 0; dy >= -5; dy--) {
                if (isWater(block(dim, x, l.y + dy, z)) && block(dim, x, l.y + dy + 1, z) === "minecraft:air"
                    && (!deep || (r >= 3 && isWater(block(dim, x, l.y + dy - 1, z))))) {
                    return { x: Math.floor(x) + 0.5, y: Math.floor(l.y + dy) + 1, z: Math.floor(z) + 0.5 };
                }
            }
        }
    }
    return undefined;
}

/* ---------- salto + planeo: arco limpio, el script fija la velocidad completa cada tick ---------- */
function fly(b, x, y, z) {
    try {
        const v = b.getVelocity();
        b.applyImpulse({ x: x - v.x, y: y - v.y, z: z - v.z });
        if (Math.hypot(x, z) > 0.02) b.setRotation({ x: 0, y: Math.atan2(-x, z) * 180 / Math.PI });
    } catch { }
}

function splash(b) {
    sound(b, "random.splash", 0.8, 0.9);
    particle(b, "minecraft:water_splash_particle_manual", 0.5);
}

const JUMP = { WIND: 5, RISE: 8, GLIDE: 10, MAX: 70 };   // ticks: preparación, ascenso, deslizamiento bajo el agua, tope

function startJump(b, s, water) {
    if (isBaby(b) || s.jump || s.hunt || !b.isOnGround || b.isInWater) return;
    s.slide = undefined; setProp(b, "both:alca_slide", false);
    s.jump = { t: 0, goal: water };
    s.jumpCd = system.currentTick + CFG.JUMP_COOLDOWN;
    setProp(b, "both:alca_dive", false);
    setProp(b, "both:alca_jump", true);               // la animación de salto empieza ya; el cuerpo despega tras JUMP.WIND
}

function endJump(b, s) {
    s.jump = undefined;
    setProp(b, "both:alca_jump", false);
    setProp(b, "both:alca_dive", false);
    unfreeze(b);
}

/* toca el agua: cierra el salto al instante (nunca queda la pose de salto dentro del agua) y pasa a nadar */
function jumpHitsWater(b, s, j) {
    j.wetAt = j.t;
    setProp(b, "both:alca_jump", false);
    setProp(b, "both:alca_dive", true);               // pose de zambullida hasta que el cliente pase a nadar
    if (!s.wet) enterWater(b, s);
    splash(b);
}

function tickJump(b, s) {
    const j = s.jump, l = b.location;
    j.t++;
    freeze(b, 5);                                     // la IA no interfiere en el vuelo
    if (j.t > JUMP.MAX) { endJump(b, s); return; }
    const gx = j.goal.x - l.x, gz = j.goal.z - l.z, flat = Math.hypot(gx, gz) || 1;

    if (j.t <= JUMP.WIND) {                           // agacha y mira al agua mientras la animación arranca
        try { b.setRotation({ x: 0, y: Math.atan2(-gx, gz) * 180 / Math.PI }); } catch { }
        return;
    }
    if (j.fly === undefined) {                        // despegue: velocidad horizontal ajustada a la distancia
        j.fly = j.t;
        j.dx = gx / flat; j.dz = gz / flat;
        j.hs = Math.max(0.2, Math.min(0.42, flat / 16));
        sound(b, "mob.parrot.fly", 1, 0.6);
    }
    const k = j.t - j.fly;

    if (j.wetAt === undefined && b.isInWater && k >= 3) jumpHitsWater(b, s, j);

    if (j.wetAt !== undefined) {                      // ya en el agua: conserva el impulso y se zambulle un poco
        const w = j.t - j.wetAt, sp = 0.4 * Math.max(0, 1 - w / JUMP.GLIDE);
        fly(b, j.dx * sp, w < 6 ? -0.02 - 0.1 * (1 - w / 6) : 0, j.dz * sp);
        if (w >= JUMP.GLIDE) endJump(b, s);
        return;
    }
    if (k < JUMP.RISE) {                              // sube
        fly(b, j.dx * j.hs, 0.45 - k * 0.055, j.dz * j.hs);
        return;
    }
    if (k === JUMP.RISE) { setProp(b, "both:alca_jump", false); setProp(b, "both:alca_dive", true); }
    const kk = k - JUMP.RISE;                         // cae en picada hacia el agua
    const speed = Math.min(0.6, 0.34 + kk * 0.025) + Math.max(0, 1 - kk / 8) * 0.2;
    const gy = j.goal.y - 1 - l.y;
    const d = Math.hypot(gx, gy, gz) || 1;
    const hs = Math.min(speed * 0.6, flat * 0.5 + 0.08);   // no sobrepasa el objetivo
    let vy = Math.min(-0.12, gy / d * speed);
    const below = block(b.dimension, l.x + j.dx * 0.8, l.y - 0.4, l.z + j.dz * 0.8);
    if (below && !isOpen(below)) vy = 0.1;            // aún sobre la orilla: la libra
    fly(b, gx / flat * hs, vy, gz / flat * hs);
    if (b.isOnGround && kk > 2) endJump(b, s);        // cayó en tierra: la animación pasa a "land"
}

/* ---------- en el agua: nada y sale a la orilla con la IA vanilla (con anti-atasco) ---------- */
function enterWater(b, s) {
    s.wet = { until: system.currentTick + 200 + Math.random() * 300, exiting: false, chk: 0, stuck: 0 };
    trig(b, "both:alca_water");
}

function leaveWater(b, s) {
    s.wet = undefined;
    trig(b, "both:alca_land");
    s.jumpCd = Math.max(s.jumpCd, system.currentTick + CFG.JUMP_COOLDOWN);   // no vuelve a saltar enseguida
    s.huntCd = Math.max(s.huntCd ?? 0, system.currentTick + 200);
}

/* orilla cercana: bloque sólido con aire encima */
function findShore(b, range) {
    const l = b.location, dim = b.dimension;
    for (let r = 1; r <= range; r++) {
        for (let i = 0; i < 16; i++) {
            const a = i / 16 * Math.PI * 2;
            const x = l.x + Math.cos(a) * r, z = l.z + Math.sin(a) * r;
            for (let dy = 2; dy >= -3; dy--) {
                const id = block(dim, x, l.y + dy, z);
                if (id && !isOpen(id) && !id.includes("lava") && block(dim, x, l.y + dy + 1, z) === "minecraft:air") {
                    return { x: Math.floor(x) + 0.5, y: Math.floor(l.y + dy) + 1, z: Math.floor(z) + 0.5 };
                }
            }
        }
    }
    return undefined;
}

/* red de seguridad al estilo vanilla: en aguas libres recorta cualquier impulso vertical brusco (rebote en la superficie).
   Junto a una orilla no actúa, para que pueda trepar al salir. */
function calmSurface(b, w) {
    if (w.exiting || w.nudge) return;
    const v = b.getVelocity();
    if (v.y <= 0.22) return;
    const l = b.location, h = Math.hypot(v.x, v.z) || 1;
    const ahead = block(b.dimension, l.x + v.x / h, l.y + 0.5, l.z + v.z / h);
    if (ahead && !isOpen(ahead)) return;
    try { b.applyImpulse({ x: 0, y: 0.22 - v.y, z: 0 }); } catch { }
}

function tickSwim(b, s) {
    if (!s.wet) { if (b.isInWater) enterWater(b, s); return; }
    if (!b.isInWater && b.isOnGround) { leaveWater(b, s); return; }
    const w = s.wet, now = system.currentTick, time = world.getTimeOfDay();
    if (!w.exiting && !s.flee && (now > w.until || (time >= 13000 && time <= 23000))) {
        w.exiting = true;
        trig(b, "both:alca_exit");
    }
    if (prop(b, "both:alca_sit") || s.eating || s.roaring) return;
    if (b.isInWater) calmSurface(b, w);

    // anti-atasco: si flota casi sin moverse, la empujamos hacia agua más profunda o hacia la orilla
    if (++w.chk >= 20) {
        w.chk = 0;
        const l = b.location;
        const moved = w.last ? dist2d(l, w.last) : 99;
        w.last = { x: l.x, z: l.z };
        w.stuck = moved < 0.6 ? w.stuck + 1 : 0;
        if (w.stuck >= 2 && !w.nudge) {                // ~2 s sin avanzar
            const toShore = w.exiting || s.flee || w.stuck >= 4;
            const goal = toShore ? findShore(b, CFG.EXIT_RANGE) : findWater(b, 10, true);
            if (goal) {
                w.nudge = { goal, until: now + 40 };
                if (toShore && !w.exiting) { w.exiting = true; trig(b, "both:alca_exit"); }
            }
        }
    }
    if (w.nudge) {
        if (now > w.nudge.until || dist2d(b.location, w.nudge.goal) < 1) { w.nudge = undefined; w.stuck = 0; }
        else walkTo(b, w.nudge.goal, 0.2);
    }
}

/* ---------- deslizamiento ---------- */
const onIce = (b) => ICE.has(block(b.dimension, b.location.x, b.location.y - 0.4, b.location.z));

function startSlide(b, s, dir) {
    if (s.slide || s.jump) return;
    const v = dir ?? b.getViewDirection();
    const h = Math.hypot(v.x, v.z) || 1;
    s.slide = { t: 0, max: 40 + Math.floor(Math.random() * 30), x: v.x / h, z: v.z / h, off: 0 };
    s.slideCd = system.currentTick + 100;
    setProp(b, "both:alca_slide", true);
}

function tickSlide(b, s) {
    const g = s.slide, l = b.location;
    g.t++;
    g.off = onIce(b) ? 0 : g.off + 1;
    const speed = 0.42 * (1 - g.t / g.max) + 0.14;
    const ahead = block(b.dimension, l.x + g.x * 1.2, l.y + 0.2, l.z + g.z * 1.2);
    if (g.t > g.max || g.off > 5 || b.isInWater || (ahead && !isOpen(ahead) && !ahead.includes("snow_layer"))) {
        s.slide = undefined;
        setProp(b, "both:alca_slide", false);
        return;
    }
    push(b, g.x * speed, g.z * speed, undefined, 0.7);
    if (g.t % 5 === 0) particle(b, "minecraft:snowflake_particle", 0.2);
}

/* ---------- caza de peces: se acerca, se lanza inclinada con empuje y lo mata ---------- */
const PREY_DENY = new Set(["boh:dunkleosteus", "boh:pleciosaurus", "boh:archelon", "boh:diplocaulus"]);

function isPrey(f) {
    if (!valid(f) || PREY_DENY.has(f.typeId) || f.hasTag("ichty_taken") || !f.isInWater) return false;
    const h = hp(f);
    return !h || (h.currentValue > 0 && h.effectiveMax <= 12);
}

function findPrey(b) {
    let best, bestD = CFG.HUNT_RANGE;
    for (const f of b.dimension.getEntities({ location: b.location, maxDistance: CFG.HUNT_RANGE, families: ["fish"] })) {
        const d = dist2d(b.location, f.location);
        if (d < bestD && b.location.y - f.location.y > -3 && isPrey(f)) { best = f; bestD = d; }
    }
    return best;
}

function cancelHunt(b, s) {
    if (!s.hunt) return;
    s.hunt = undefined;
    s.huntCd = system.currentTick + CFG.HUNT_COOLDOWN;
    setProp(b, "both:alca_dive", false);
    unfreeze(b);
}

function tickHunt(b, s) {
    const h = s.hunt, prey = h.prey, l = b.location;
    h.t++;
    if (h.t > 160 || !isPrey(prey)) { cancelHunt(b, s); return; }
    const to = prey.location;
    const dx = to.x - l.x, dy = to.y - l.y, dz = to.z - l.z;
    const flat = Math.hypot(dx, dz) || 1, d = Math.hypot(dx, dy, dz) || 1;
    if (!h.dive) {                                     // se acerca hasta tener el pez a tiro
        if (flat > CFG.DIVE_RANGE) { walkTo(b, to, 0.22); return; }
        if (!b.isInWater && !b.isOnGround) return;
        h.dive = h.t;
        setProp(b, "both:alca_dive", true);
        h.land = !b.isInWater;
        sound(b, "random.splash", 0.6, 1.3);
    }
    freeze(b, 5);
    const k = h.t - h.dive;
    if (h.land && k <= 7 && !b.isInWater) {            // desde tierra: primero sube
        fly(b, dx / flat * 0.32, 0.45 - k * 0.055, dz / flat * 0.32);
    } else {                                           // se lanza inclinada con empuje
        const boost = Math.max(0, 1 - k / 10) * 0.25;
        const speed = Math.min(0.55, 0.3 + k * 0.012) + boost;
        fly(b, dx / d * speed, dy / d * speed, dz / d * speed);
        if (k % 4 === 0 && b.isInWater) particle(b, "minecraft:basic_bubble_particle_manual", 0.5);
    }
    if (d < 1.4) {                                     // atrapa y mata al pez
        particle(prey, "minecraft:critical_hit_emitter", 0.2);
        try { prey.remove(); } catch { }
        sound(b, "random.eat", 0.9, 1.1);
        const own = hp(b);
        try { own?.setCurrentValue(Math.min(own.effectiveMax, own.currentValue + 4)); } catch { }
        cancelHunt(b, s);
        s.eating = true;
        setProp(b, "both:alca_eating", true);
        system.runTimeout(() => {
            s.eating = false;
            if (valid(b)) setProp(b, "both:alca_eating", false);
        }, 30);
    }
}

/* ---------- alarma y huida ---------- */
function wake(b) {
    if (prop(b, "both:alca_sleep")) { setProp(b, "both:alca_sleep", false); unfreeze(b); }
}

function flee(b, from) {
    const s = state(b);
    cancelHunt(b, s);
    if (s.jump) endJump(b, s);
    wake(b);
    s.food = undefined;
    s.flee = { until: system.currentTick + CFG.FLEE_TICKS, from: { ...from }, water: undefined, panic: false, t: 0 };
}

function setPanic(b, s, on) {
    if (s.flee.panic === on) return;
    s.flee.panic = on;
    trig(b, on ? "both:alca_flee_on" : "both:alca_flee_off");
}

function tickFlee(b, s) {
    const f = s.flee;
    if (system.currentTick > f.until) {
        setPanic(b, s, false);
        s.flee = undefined;
        return;
    }
    if (s.jump) return;
    if (f.t++ % 20 === 0) f.water = b.isInWater ? undefined : (findWater(b, CFG.WATER_RANGE, true) ?? findWater(b, CFG.WATER_RANGE));
    if (b.isInWater || s.wet) { setPanic(b, s, true); return; }    // huye nadando (panic vanilla)
    if (s.slide) return;
    if (f.water) {
        setPanic(b, s, false);
        if (!isBaby(b) && b.isOnGround && dist2d(b.location, f.water) <= CFG.JUMP_RANGE) { startJump(b, s, f.water); return; }
        walkTo(b, f.water, 0.28);
        if (onIce(b) && system.currentTick > s.slideCd) {
            startSlide(b, s, { x: f.water.x - b.location.x, z: f.water.z - b.location.z });
        }
    } else {
        setPanic(b, s, true);                          // sin agua: corre
    }
}

function roar(b, threatPos) {
    const s = state(b);
    if (s.roaring || s.flee) return;
    cancelHunt(b, s);
    s.roaring = true;
    wake(b);
    s.food = undefined;
    setProp(b, "both:alca_roar", true);
    freeze(b, 25);
    sound(b, "mob.gran_alca.roar", 2, 1);
    const from = { ...threatPos };
    system.runTimeout(() => {                          // los demás solo reaccionan si oyen el rugido
        if (!valid(b)) return;
        for (const o of b.dimension.getEntities({ type: ID, location: b.location, maxDistance: CFG.ALARM_RANGE })) {
            if (o.id !== b.id && !isTamed(o) && !state(o).roaring) flee(o, from);
        }
    }, 10);
    system.runTimeout(() => {
        s.roaring = false;
        if (!valid(b)) return;
        setProp(b, "both:alca_roar", false);
        unfreeze(b);
        flee(b, from);
    }, 26);
}

function findThreat(b) {
    const view = b.getViewDirection();
    for (const e of b.dimension.getEntities({ location: b.location, maxDistance: CFG.SEE_RANGE, excludeTypes: [ID] })) {
        try {
            let bad = PREDATORS.has(e.typeId) && !isTamed(e);
            if (!bad) bad = e.matches({ families: ["monster"] }) && !isTamed(e);
            if (!bad) continue;
            const dx = e.location.x - b.location.x, dz = e.location.z - b.location.z;
            const d = Math.hypot(dx, dz) || 1;
            if (d <= CFG.FEEL_RANGE || (dx * view.x + dz * view.z) / d > -0.2) return e;
        } catch { }
    }
    return undefined;
}

/* ---------- comida y domesticación ---------- */
function findFish(b) {
    let best, bestD = Infinity;
    for (const e of b.dimension.getEntities({ type: "minecraft:item", location: b.location, maxDistance: CFG.FOOD_RANGE })) {
        const stack = e.getComponent("minecraft:item")?.itemStack;
        if (!stack || !FISH.has(stack.typeId)) continue;
        const d = dist2d(b.location, e.location);
        if (d < bestD) { best = e; bestD = d; }
    }
    return best;
}

function eat(b, s, item) {
    const stack = item.getComponent("minecraft:item")?.itemStack;
    if (!stack) return;
    const at = item.location;
    item.remove();
    if (stack.amount > 1) { stack.amount -= 1; b.dimension.spawnItem(stack, at); }
    s.food = undefined;
    s.eating = true;
    setProp(b, "both:alca_eating", true);
    freeze(b, 30);
    system.runTimeout(() => {
        s.eating = false;
        if (!valid(b)) return;
        setProp(b, "both:alca_eating", false);
        sound(b, "random.eat", 0.9, 0.9);
        const h = hp(b);
        try { h?.setCurrentValue(Math.min(h.effectiveMax, h.currentValue + 4)); } catch { }
        if (!isTamed(b)) tryTame(b);
    }, 30);
}

function tryTame(b) {
    let owner;
    let best = Infinity;
    for (const p of b.dimension.getPlayers({ location: b.location, maxDistance: CFG.TAME_RANGE })) {
        const d = Math.hypot(p.location.x - b.location.x, p.location.y - b.location.y, p.location.z - b.location.z);
        if (d >= CFG.TAME_MIN && d < best) { owner = p; best = d; }
    }
    if (!owner) return;
    if (Math.random() >= CFG.TAME_CHANCE) { particle(b, "minecraft:basic_smoke_particle", 1.8); return; }
    try {
        b.getComponent("minecraft:tameable")?.tame(owner);
        b.triggerEvent("both:alca_on_tame");
        b.setDynamicProperty("both:alca_owner", owner.id);
        particle(b, "minecraft:heart_particle", 1.8);
    } catch (e) { console.warn(`[gran_alca] ${e}`); }
}

/* ---------- seguir al dueño (por script, no depende del follow_owner del JSON) ---------- */
const FOLLOW = { START: 6, STOP: 3, TELEPORT: 24, SPEED: 0.16 };

function ownerOf(b) {
    const id = b.getDynamicProperty("both:alca_owner");
    if (id) return world.getAllPlayers().find((p) => p.id === id);
    // domesticada sin dueño guardado: adopta al jugador más cercano para que pueda seguirlo
    if (!isTamed(b)) return undefined;
    let best, bd = Infinity;
    for (const p of b.dimension.getPlayers({ location: b.location, maxDistance: 48 })) {
        const d = ownerDist(b, p);
        if (d < bd) { best = p; bd = d; }
    }
    if (best) { try { b.setDynamicProperty("both:alca_owner", best.id); } catch { } }
    return best;
}

function ownerDist(b, o) {
    return Math.hypot(o.location.x - b.location.x, o.location.y - b.location.y, o.location.z - b.location.z);
}

function followOwner(b, s) {
    if (!isTamed(b) || prop(b, "both:alca_sit") || prop(b, "both:alca_sleep")) { s.following = false; return; }
    const o = ownerOf(b);
    if (!o || !valid(o)) { s.following = false; return; }
    try {
        if (o.dimension.id !== b.dimension.id) { b.teleport(o.location, { dimension: o.dimension }); return; }
        const d = ownerDist(b, o);
        if (d > FOLLOW.TELEPORT) { b.teleport({ x: o.location.x + 1, y: o.location.y, z: o.location.z + 1 }); s.following = false; return; }
        if (!s.following && d > FOLLOW.START) s.following = true;
        if (s.following && d <= FOLLOW.STOP) s.following = false;
        if (s.following) walkTo(b, o.location, FOLLOW.SPEED);
    } catch { }
}

/* ---------- sentar agachado: solo el dueño puede ---------- */
try {
    world.beforeEvents.playerInteractWithEntity?.subscribe((ev) => {
        const { player, target } = ev;
        if (target?.typeId !== ID || !player?.isSneaking || !isTamed(target)) return;
        const owner = target.getDynamicProperty("both:alca_owner");
        if (owner && owner !== player.id) ev.cancel = true;
    });
} catch { }

/* ---------- cerebro (cada 10 ticks) ---------- */
function canSleep(b, s, now) {
    const t = world.getTimeOfDay();
    if (t < 13000 || t > 23000 || b.dimension.id !== "minecraft:overworld") return false;
    if (s.flee || s.jump || s.slide || s.roaring || s.eating || b.isInWater || !b.isOnGround) return false;
    if (now - s.hurtAt < 300) return false;
    if (isTamed(b)) return false;          // la domesticada nunca se duerme: solo se queda quieta sentada
    return true;
}

function think(b, now) {
    const s = state(b);
    if (s.jump || s.roaring || s.eating) return;
    const sleeping = prop(b, "both:alca_sleep");

    // llamado ocasional (cada 10-25 s), nunca dormida
    s.callAt ??= now + Math.floor(Math.random() * 300);
    if (!sleeping && !s.flee && now >= s.callAt) {
        s.callAt = now + 200 + Math.floor(Math.random() * 300);
        sound(b, "mob.gran_alca.idle", 1.2, isBaby(b) ? 1.6 : 0.95 + Math.random() * 0.1);
    }

    // limpia estados que hayan quedado tras recargar el mundo
    if (!s.ready) {
        s.ready = true;
        for (const k of ["both:alca_jump", "both:alca_slide", "both:alca_eating", "both:alca_roar", "both:alca_dive"]) setProp(b, k, false);
        trig(b, "both:alca_flee_off");
        if (!s.wet) trig(b, "both:alca_land");
    }
    if (prop(b, "both:alca_sit")) {                    // sentada: ni camina, ni salta, ni huye
        s.food = undefined; s.flee = undefined;
        cancelHunt(b, s);
        freeze(b, 30);                                 // se queda quieta mientras esté sentada
        if (canSleep(b, s, now)) { setProp(b, "both:alca_sleep", true); freeze(b, 30); }
        else wake(b);
        return;
    }

    // solo las despiertas y salvajes vigilan
    if (!sleeping && !s.flee && !isTamed(b)) {
        const threat = findThreat(b);
        if (threat) { roar(b, threat.location); return; }
    }
    if (s.flee || s.hunt) return;

    const h = hp(b);
    const hungry = !isTamed(b);
    if (hungry && !sleeping) {
        const fish = findFish(b);
        s.food = fish;
        if (fish) return;
    }

    if (canSleep(b, s, now)) {
        if (!sleeping) setProp(b, "both:alca_sleep", true);
        freeze(b, 30);
        return;
    }
    if (sleeping) { wake(b); return; }

    if (s.slide) return;
    if (!isBaby(b) && now >= (s.huntCd ?? 0) && (b.isOnGround || b.isInWater) && !isTamed(b)) {
        const prey = findPrey(b);
        if (prey) { s.hunt = { prey, t: 0 }; return; }
    }
    const v = b.getVelocity();
    if (b.isOnGround && now > s.slideCd && Math.hypot(v.x, v.z) > 0.03 && onIce(b) && Math.random() < 0.3) {
        startSlide(b, s, v);
        return;
    }
    if (!isBaby(b) && !b.isInWater && b.isOnGround && now > s.jumpCd && Math.random() < 0.1) {
        const water = findWater(b, CFG.JUMP_RANGE, true);
        if (water) startJump(b, s, water);
    }
}

system.runInterval(() => {
    const now = system.currentTick;
    for (const dimId of ["overworld", "nether", "the_end"]) {
        let list = [];
        try { list = world.getDimension(dimId).getEntities({ type: ID }); } catch { continue; }
        for (const b of list) { try { if (valid(b)) think(b, now); } catch { } }
    }
}, 10);

system.runInterval(() => {
    for (const [id, s] of S) {
        const b = s.bird;
        if (!valid(b)) { S.delete(id); continue; }
        try {
            if (s.flee) tickFlee(b, s);
            if (s.jump) tickJump(b, s);
            else if (!s.hunt) tickSwim(b, s);
            if (s.slide) tickSlide(b, s);
            if (s.hunt) tickHunt(b, s);
            if (isTamed(b) ? (!s.jump && !s.slide) : false) followOwner(b, s);
            if (s.food && !s.flee) {
                if (!valid(s.food)) s.food = undefined;
                else if (dist2d(b.location, s.food.location) <= 1.2) eat(b, s, s.food);
                else if (!s.wet) walkTo(b, s.food.location, 0.16);
            }
        } catch { }
    }
}, 1);

/* ---------- golpes ---------- */
world.afterEvents.entityHurt.subscribe(({ hurtEntity: b, damageSource }) => {
    if (b?.typeId !== ID) return;
    const attacker = damageSource.damagingEntity;
    particle(b, "both:gran_alca_feather", 1);
    try {
        const s = state(b);
        s.hurtAt = system.currentTick;
        s.food = undefined;
        wake(b);
        if (!attacker || attacker.id === b.getDynamicProperty("both:alca_owner")) return;
        const strong = (hp(attacker)?.effectiveMax ?? 0) > CFG.STRONG_HP;
        const weakSelf = (hp(b)?.currentValue ?? 0) < CFG.LOW_HP;
        if (!(strong || weakSelf || isBaby(b))) return;   // enemigo débil: se defiende (IA)
        if (prop(b, "both:alca_sit")) return;
        if (isTamed(b)) return;               // domesticada: no huye, sigue a su dueño
        roar(b, attacker.location);
    } catch { }
}, { entityTypes: [ID] });

world.afterEvents.entityDie.subscribe(({ deadEntity }) => {
    if (deadEntity?.typeId !== ID) return;
    particle(deadEntity, "both:gran_alca_feather", 0.8);
    S.delete(deadEntity.id);
}, { entityTypes: [ID] });
