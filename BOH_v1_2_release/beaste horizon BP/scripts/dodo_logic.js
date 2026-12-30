import { world, system, ItemStack } from "@minecraft/server";

// Registro escalable de tameo pasivo por probabilidad (futuras criaturas: añadir entrada).
// food: item que dispara. adultChance/babyChance: 0-1. radius: @p[r].
export const PASSIVE_TAME_REGISTRY = {
    "both:dodo": {
        food: "minecraft:glistering_melon_slice",   // sandía dorada: único ítem que tamea,
        adultChance: 0.15,
        babyChance: 0.3,
        radius: 5
    }
};

const EGG_TYPE = "both:fertile_dodo_egg";
const EGG_HATCH_TICKS = 30 * 20;
const EAT_SOUND = "mob.dodo.eat";

// --- helpers ---------------------------------------------------------------

function nearestPlayer(entity, radius) {
    const players = entity.dimension.getPlayers({ location: entity.location, maxDistance: radius });
    if (!players.length) return undefined;
    let best = players[0];
    let bd = undefined;
    for (const p of players) {
        const dx = p.location.x - entity.location.x;
        const dy = p.location.y - entity.location.y;
        const dz = p.location.z - entity.location.z;
        const d = dx * dx + dy * dy + dz * dz;
        if (bd === undefined || d < bd) {
            bd = d;
            best = p;
        }
    }
    return best;
}

function isBaby(entity) {
    try {
        return entity.hasComponent("minecraft:is_baby");
    } catch {
        return false;
    }
}

function isTamed(entity) {
    try {
        return !!entity.getComponent("minecraft:is_tamed");
    } catch {
        return false;
    }
}

// Bocado simulado estilo MCARK: animacion eat + sonido + migajas (una sola vez).
function playMunch(entity, crumbs = true) {
    try {
        entity.runCommand("playanimation @s eat default 0.2");
    } catch {}
    try {
        entity.dimension.playSound(EAT_SOUND, entity.location, { volume: 1, pitch: 1 });
    } catch {}
    if (!crumbs) return;
    try {
        entity.dimension.spawnParticle("minecraft:egg_destroy_emitter", {
            x: entity.location.x,
            y: entity.location.y + 1.0,
            z: entity.location.z
        });
    } catch {}
}

// Tamea y se asegura de que el grupo "tamed" (on_tame) se aplique y de que el dodo pueda moverse.
function tameDodo(dodo, owner) {
    try {
        const tameable = dodo.getComponent("minecraft:tameable");
        if (tameable && owner) tameable.tame(owner);
    } catch {}
    refreshAfterTame(dodo, true);
}
function refreshAfterTame(dodo, forceEvent) {
    system.runTimeout(() => {
        try {
            if (!dodo.isValid()) return;
            if (forceEvent && !isTamed(dodo)) dodo.triggerEvent("on_tame"); // por si tame() no disparo el evento
        } catch {}
        try {
            dodo.removeEffect("slowness");
        } catch {}
        try {
            dodo.triggerEvent("both:fix_move"); // re-afirma minecraft:movement (adulto/bebe)
        } catch {}
        try {
            dodo.setProperty("both:sit_state", "normal");
        } catch {}
    }, 2);
}

function tryPassiveTame(dodo, owner) {
    const cfg = PASSIVE_TAME_REGISTRY[dodo.typeId];
    if (!cfg) return false;
    const chance = isBaby(dodo) ? cfg.babyChance : cfg.adultChance;
    playMunch(dodo, false); // sin particulas blancas: solo animacion + sonido
    if (Math.random() > chance) return true; // comio pero no tameo
    tameDodo(dodo, owner);
    return true;
}

// 1) Sandía dorada en el suelo: el dodo come UNA (estilo ichthyornis, sin aspiradora).
system.runInterval(() => {
    for (const dimName of ["overworld", "nether", "the_end"]) {
        let dim;
        try {
            dim = world.getDimension(dimName);
        } catch {
            continue;
        }
        let dodos = [];
        try {
            dodos = dim.getEntities({ type: "both:dodo" });
        } catch {
            continue;
        }
        for (const dodo of dodos) {
            if (!dodo.isValid()) continue;
            if (isTamed(dodo)) continue;
            const cfg = PASSIVE_TAME_REGISTRY[dodo.typeId];
            if (!cfg) continue;
            let onGround = true;
            try {
                onGround = dodo.isOnGround ?? true;
            } catch {}
            if (!onGround) continue;
            let foods = [];
            try {
                foods = dim.getEntities({ type: "minecraft:item", location: dodo.location, maxDistance: 2.5 });
            } catch {
                continue;
            }
            for (const item of foods) {
                let stack = undefined;
                try {
                    stack = item.getComponent("minecraft:item")?.itemStack;
                } catch {
                    continue;
                }
                if (!stack || stack.typeId !== cfg.food) continue;
                const owner = nearestPlayer(dodo, cfg.radius);
                if (!owner) continue;
                try {
                    if (stack.amount > 1) {
                        stack.amount -= 1;
                        item.getComponent("minecraft:item").itemStack = stack;
                    } else {
                        item.remove();
                    }
                } catch {}
                tryPassiveTame(dodo, owner);
                break; // un melon por pasada
            }
        }
    }
}, 20);

// 2) Alimentacion a mano (respaldo): sandía dorada en mano sobre dodo salvaje.
world.afterEvents.playerInteractWithEntity.subscribe((ev) => {
    const target = ev.target;
    if (!target || !target.isValid() || target.typeId !== "both:dodo") return;
    if (isTamed(target)) return;
    const cfg = PASSIVE_TAME_REGISTRY[target.typeId];
    if (!cfg) return;
    const player = ev.player;
    if (!player) return;
    const dx = player.location.x - target.location.x;
    const dy = player.location.y - target.location.y;
    const dz = player.location.z - target.location.z;
    if (dx * dx + dy * dy + dz * dz > cfg.radius * cfg.radius) return;
    let mainhand = undefined;
    try {
        mainhand = player.getComponent("minecraft:equippable")?.getEquipment("Mainhand");
    } catch {}
    if (!mainhand || mainhand.typeId !== cfg.food) return;
    if (isBaby(target)) {
        ev.cancel = true;
        try {
            if (mainhand.amount > 1) {
                mainhand.amount -= 1;
                player.getComponent("minecraft:equippable").setEquipment("Mainhand", mainhand);
            } else {
                player.getComponent("minecraft:equippable").setEquipment("Mainhand", undefined);
            }
        } catch {}
        playMunch(target, false);
        if (Math.random() <= cfg.babyChance) tameDodo(target, player);
    } else {
        // Adulto: el tameable vainilla decide con 0.15; aqui solo el bocado (sin migajas blancas).
        playMunch(target, false);
    }
});

// 2b) Escarbar: animacion -> loot -> item en el pico (rightItem) -> bocado.
// Linea de tiempo en ticks desde que empieza la animacion "escarbar" (dura 2.5 s = 50 ticks):
//   0   valida suelo, slowness y animacion escarbar
//   35  sale el loot de dodo/dig y se coloca en la mano (pico)
//   50  termina el escarbado: animacion eat + sonido + migajas (item sigue visible)
//   90  termina eat: se quita el item y se limpia el estado
const DIG_FOODS = ["minecraft:wheat", "minecraft:beetroot", "minecraft:carrot"];
const DIG_GROUND = [
    "minecraft:grass_block", "minecraft:dirt", "minecraft:coarse_dirt",
    "minecraft:rooted_dirt", "minecraft:podzol", "minecraft:farmland", "minecraft:mud"
];
const FLOWER_FOODS = ["minecraft:torchflower_seeds", "minecraft:pitcher_pod"];
const FLOWER_ITEM = "minecraft:glistering_melon_slice";
const DIG_LOOT_TICK = 35;
const DIG_EAT_TICK = 50;
const DIG_END_TICK = 90;
const DIG_MAX_TICKS = 200;

function clearHand(dodo) {
    try {
        dodo.runCommand("item replace entity @s slot.weapon.mainhand with minecraft:air");
    } catch {
        try {
            dodo.getComponent("minecraft:equippable")?.setEquipment("Mainhand", undefined);
        } catch {}
    }
}
function setHand(dodo, typeId) {
    try {
        dodo.runCommand(`item replace entity @s slot.weapon.mainhand with ${typeId} 1`);
        return true;
    } catch {}
    try {
        const eq = dodo.getComponent("minecraft:equippable");
        if (eq) {
            eq.setEquipment("Mainhand", new ItemStack(typeId, 1));
            return true;
        }
    } catch {}
    return false;
}
function abortDig(dodo) {
    try {
        dodo.removeTag("both_digging");
    } catch {}
    try {
        dodo.setProperty("boh:action", "none");
    } catch {}
    try {
        dodo.removeEffect("slowness");
    } catch {}
    let held = false;
    try {
        held = !!dodo.getDynamicProperty("both:dig_held");
    } catch {}
    if (held) clearHand(dodo);
    for (const k of ["both:dig_t0", "both:dig_looted", "both:dig_held", "both:dig_ate", "both:dig_mode", "both:dig_item"]) {
        try {
            dodo.setDynamicProperty(k, undefined);
        } catch {}
    }
}
function groundOk(dim, dodo) {
    try {
        const below = dim.getBlock({
            x: Math.floor(dodo.location.x),
            y: Math.floor(dodo.location.y - 0.1) - 1,
            z: Math.floor(dodo.location.z)
        });
        if (below && DIG_GROUND.includes(below.typeId)) return true;
        // farmland mide 15/16: con floor(y - 0.1) el bloque de los pies ya es la tierra de cultivo
        const feet = dim.getBlock({
            x: Math.floor(dodo.location.x),
            y: Math.floor(dodo.location.y - 0.1),
            z: Math.floor(dodo.location.z)
        });
        return !!feet && feet.typeId === "minecraft:farmland";
    } catch {
        return false;
    }
}
function grabDigLoot(dim, dodo, table, foods) {
    const near = () => {
        try {
            return dim.getEntities({ type: "minecraft:item", location: dodo.location, maxDistance: 2 });
        } catch {
            return [];
        }
    };
    const before = new Set(near().map((i) => i.id));
    try {
        dodo.runCommand(`loot spawn ~ ~ ~ loot "${table}"`);
    } catch {
        return false;
    }
    for (const item of near()) {
        if (before.has(item.id) || !item.isValid()) continue;
        let stack = undefined;
        try {
            stack = item.getComponent("minecraft:item")?.itemStack;
        } catch {
            continue;
        }
        if (!stack || !foods.includes(stack.typeId)) continue;
        const typeId = stack.typeId;
        try {
            item.remove();
        } catch {}
        return setHand(dodo, typeId);
    }
    return false;
}
system.runInterval(() => {
    for (const dimName of ["overworld", "nether", "the_end"]) {
        let dim;
        try {
            dim = world.getDimension(dimName);
        } catch {
            continue;
        }
        let diggers = [];
        try {
            diggers = dim.getEntities({ type: "both:dodo", tags: ["both_digging"] });
        } catch {
            continue;
        }
        for (const dodo of diggers) {
            if (!dodo.isValid()) continue;
            const now = system.currentTick;
            let t0 = undefined;
            try {
                t0 = dodo.getDynamicProperty("both:dig_t0");
            } catch {}
            // Inicio: solo escarba si pisa tierra/cesped/etc.; si no, cancela sin animacion
            if (t0 === undefined || t0 === null) {
                if (!groundOk(dim, dodo)) {
                    abortDig(dodo);
                    continue;
                }
                try {
                    dodo.setDynamicProperty("both:dig_t0", now);
                } catch {}
                try {
                    dodo.runCommand("effect @s slowness 5 2 true");
                } catch {}
                try {
                    dodo.setProperty("boh:action", "escarbar");
                } catch {}
                continue;
            }
            const elapsed = now - t0;
            let inWater = false;
            let onGround = true;
            try {
                inWater = !!dodo.isInWater;
            } catch {}
            try {
                onGround = dodo.isOnGround ?? true;
            } catch {}
            if (elapsed > DIG_MAX_TICKS || inWater || !onGround) {
                abortDig(dodo);
                continue;
            }
            let looted = false;
            let ate = false;
            try {
                looted = !!dodo.getDynamicProperty("both:dig_looted");
            } catch {}
            try {
                ate = !!dodo.getDynamicProperty("both:dig_ate");
            } catch {}
            if (!looted && elapsed >= DIG_LOOT_TICK) {
                try {
                    dodo.setDynamicProperty("both:dig_looted", true);
                } catch {}
                let flowerMode = false;
                try {
                    flowerMode = dodo.getDynamicProperty("both:dig_mode") === "flower";
                } catch {}
                let found = undefined;
                if (flowerMode) {
                    // El item se decide aqui (no depende de loot spawn ni de la mano): siempre sale algo.
                    found = FLOWER_FOODS[Math.floor(Math.random() * FLOWER_FOODS.length)];
                    if (setHand(dodo, found)) {
                        try {
                            dodo.setDynamicProperty("both:dig_held", true);
                        } catch {}
                    }
                } else if (grabDigLoot(dim, dodo, "dodo/dig", DIG_FOODS)) {
                    try {
                        dodo.setDynamicProperty("both:dig_held", true);
                    } catch {}
                } else {
                    abortDig(dodo);
                    continue;
                }
                if (found) {
                    try {
                        dodo.setDynamicProperty("both:dig_item", found);
                    } catch {}
                }
            }
            if (looted && !ate && elapsed >= DIG_EAT_TICK) {
                try {
                    dodo.setDynamicProperty("both:dig_ate", true);
                } catch {}
                let flowerMode = false;
                try {
                    flowerMode = dodo.getDynamicProperty("both:dig_mode") === "flower";
                } catch {}
                if (flowerMode) {
                    // Semillas de flor: no se comen, las suelta al frente como item
                    let typeId = undefined;
                    try {
                        typeId = dodo.getDynamicProperty("both:dig_item");
                    } catch {}
                    if (!typeId) typeId = FLOWER_FOODS[0];
                    clearHand(dodo);
                    try {
                        dodo.setDynamicProperty("both:dig_held", false);
                    } catch {}
                    try {
                        const v = dodo.getViewDirection();
                        const len = Math.hypot(v.x, v.z) || 1;
                        dim.spawnItem(new ItemStack(typeId, 1), {
                            x: dodo.location.x + (v.x / len) * 0.8,
                            y: dodo.location.y + 0.5,
                            z: dodo.location.z + (v.z / len) * 0.8
                        });
                    } catch {
                        try {
                            dim.spawnItem(new ItemStack(typeId, 1), {
                                x: dodo.location.x,
                                y: dodo.location.y + 0.5,
                                z: dodo.location.z
                            });
                        } catch {}
                    }
                    try {
                        dim.playSound("random.pop", dodo.location, { volume: 0.6, pitch: 1.1 });
                    } catch {}
                } else {
                    playMunch(dodo);
                }
            }
            if (ate && elapsed >= DIG_END_TICK) {
                abortDig(dodo);
            }
        }
    }
}, 5);

// 2b-bis) Dodo domado + melon dorado: escarba semillas de flor antorcha / flor jara (no las come).
//     El JSON usa minecraft:interact (grupo tamed) que dispara el evento both:golden_dig; al estar
//     manejada por interact, la interaccion NO activa el "sentarse" vanilla (minecraft:sittable).
function heldSlot(player, typeId) {
    const eq = player.getComponent("minecraft:equippable");
    for (const slot of ["Mainhand", "Offhand"]) {
        try {
            const it = eq?.getEquipment(slot);
            if (it && it.typeId === typeId) return { eq, slot, item: it };
        } catch {}
    }
    return undefined;
}
const lastDigInteract = new Map();
world.afterEvents.dataDrivenEntityTrigger.subscribe((ev) => {
    if (ev.eventId !== "both:golden_dig") return;
    const dodo = ev.entity;
    if (!dodo || !dodo.isValid() || dodo.typeId !== "both:dodo") return;
    if (!isTamed(dodo) || isBaby(dodo)) return;
    const tick = system.currentTick;
    if (lastDigInteract.get(dodo.id) === tick) return;
    lastDigInteract.set(dodo.id, tick);
    if (dodo.hasTag("both_digging")) return;
    // jugador mas cercano que sostiene el melon dorado
    let player = undefined;
    let held = undefined;
    let bd = undefined;
    try {
        for (const p of dodo.dimension.getPlayers({ location: dodo.location, maxDistance: 8 })) {
            const h = heldSlot(p, FLOWER_ITEM);
            if (!h) continue;
            const dx = p.location.x - dodo.location.x;
            const dz = p.location.z - dodo.location.z;
            const d = dx * dx + dz * dz;
            if (bd === undefined || d < bd) {
                bd = d;
                player = p;
                held = h;
            }
        }
    } catch {}
    if (!player || !held) return;
    let sitState = "normal";
    try {
        sitState = dodo.getProperty("both:sit_state") ?? "normal";
    } catch {}
    if (sitState !== "normal") return;
    if (!groundOk(dodo.dimension, dodo)) {
        try {
            player.onScreenDisplay.setActionBar({ rawtext: [{ translate: "boh.dodo.need_ground" }] });
        } catch {}
        return;
    }
    let creative = false;
    try {
        creative = player.getGameMode() === "creative";
    } catch {}
    if (!creative) {
        try {
            const it = held.item;
            if (it.amount > 1) {
                it.amount -= 1;
                held.eq.setEquipment(held.slot, it);
            } else {
                held.eq.setEquipment(held.slot, undefined);
            }
        } catch {}
    }
    try {
        dodo.setDynamicProperty("both:dig_mode", "flower");
    } catch {}
    try {
        dodo.addTag("both_digging");
    } catch {}
});

// Tras domar (evento on_tame del JSON): re-afirma movimiento y quita lentitud residual.
world.afterEvents.dataDrivenEntityTrigger.subscribe((ev) => {
    if (ev.eventId !== "on_tame") return;
    const dodo = ev.entity;
    if (!dodo || !dodo.isValid() || dodo.typeId !== "both:dodo") return;
    refreshAfterTame(dodo, false);
});

// 2c) Cultivos (estilo abeja con flores): el JSON (move_to_block) lo lleva corriendo hasta el cultivo
//     y lo deja picoteando 2 s; al terminar, el evento both:crop_peck_done rompe el cultivo mas cercano.
const CROP_BLOCKS = [
    "minecraft:melon_block",    "minecraft:wheat", "minecraft:carrots", "minecraft:potatoes", "minecraft:beetroot"
];
function mobGriefingOn() {
    try {
        return world.gameRules.mobGriefing !== false;
    } catch {
        return true;
    }
}
world.afterEvents.dataDrivenEntityTrigger.subscribe((ev) => {
    if (ev.eventId !== "both:crop_peck_done") return;
    const dodo = ev.entity;
    if (!dodo || !dodo.isValid() || dodo.typeId !== "both:dodo") return;
    if (isTamed(dodo) || isBaby(dodo)) return;
    if (!mobGriefingOn()) return;
    const dim = dodo.dimension;
    const bx = Math.floor(dodo.location.x);
    const by = Math.floor(dodo.location.y);
    const bz = Math.floor(dodo.location.z);
    let best = undefined;
    let bestD = undefined;
    for (let dx = -2; dx <= 2; dx++) {
        for (let dy = -1; dy <= 1; dy++) {
            for (let dz = -2; dz <= 2; dz++) {
                let block = undefined;
                try {
                    block = dim.getBlock({ x: bx + dx, y: by + dy, z: bz + dz });
                } catch {
                    continue;
                }
                if (!block || !CROP_BLOCKS.includes(block.typeId)) continue;
                const d = dx * dx + dy * dy + dz * dz;
                if (bestD === undefined || d < bestD) {
                    bestD = d;
                    best = { x: bx + dx, y: by + dy, z: bz + dz };
                }
            }
        }
    }
    if (!best) return;
    try {
        dim.runCommand(`setblock ${best.x} ${best.y} ${best.z} air destroy`);
    } catch {}
});

// 3) Plumas al recibir daño (equivale al timeline sangrado_generico_dodo de MCARK).
const lastFeather = new Map();
world.afterEvents.entityHurt.subscribe((ev) => {
    const e = ev.hurtEntity;
    if (!e || !e.isValid() || e.typeId !== "both:dodo") return;
    const now = Date.now();
    if (now - (lastFeather.get(e.id) ?? 0) < 500) return;
    lastFeather.set(e.id, now);
    try {
        e.dimension.spawnParticle("both:dodo_feather", e.location);
    } catch {}
});

// 4) Huevo fertil 30s: etapas 0-3 y eclosion a bebe + plumas.
system.runInterval(() => {
    for (const dimName of ["overworld", "nether", "the_end"]) {
        let dim;
        try {
            dim = world.getDimension(dimName);
        } catch {
            continue;
        }
        let eggs = [];
        try {
            eggs = dim.getEntities({ type: EGG_TYPE });
        } catch {
            continue;
        }
        for (const egg of eggs) {
            if (!egg.isValid()) continue;
            let age = 0;
            try {
                age = egg.getDynamicProperty("both:egg_age") ?? 0;
            } catch {}
            age += 20;
            try {
                egg.setDynamicProperty("both:egg_age", age);
            } catch {}
            const stage = Math.floor((age / EGG_HATCH_TICKS) * 4);
            try {
                if (stage >= 1) egg.triggerEvent("both:stage_1");
                if (stage >= 2) egg.triggerEvent("both:stage_2");
                if (stage >= 3) egg.triggerEvent("both:stage_3");
            } catch {}
            if (age >= EGG_HATCH_TICKS) {
                try {
                    const baby = dim.spawnEntity("both:dodo", egg.location);
                    baby.triggerEvent("both:egg_hatched");
                } catch {}
                try {
                    dim.spawnParticle("both:dodo_feather", egg.location);
                } catch {}
                try {
                    egg.remove();
                } catch {}
            }
        }
    }
}, 20);

// Red de seguridad para dodos domados: quita cualquier estado que los deje con velocidad 0
// (lentitud del escarbado, baile, sueno/siesta atascados) cuando NO estan escarbando.
function unstickDodo(dodo) {
    try {
        const ef = dodo.getEffect("slowness");
        if (ef && ef.amplifier === 2) dodo.removeEffect("slowness");
    } catch {}
    let sit = "normal";
    try {
        sit = dodo.getProperty("both:sit_state") ?? "normal";
    } catch {}
    let sleeping = false;
    try {
        sleeping = dodo.isSleeping === true;
    } catch {}
    if (sit === "dormido" || sleeping) {
        try {
            dodo.triggerEvent("both:wake_up");
        } catch {}
        try {
            dodo.setProperty("both:sit_state", "normal");
        } catch {}
        if (sleeping) {
            // Siesta vanilla (behavior.nap) atascada: reinicia los comportamientos de tierra
            try {
                dodo.triggerEvent("both:dodo_in_water");
            } catch {}
            system.runTimeout(() => {
                try {
                    if (dodo.isValid()) dodo.triggerEvent("both:dodo_on_land");
                } catch {}
            }, 2);
        }
    }
}

// 5) Refuerzo sleep: cancela si hay agua / aire / tame (red con JSON) + sit_state.
system.runInterval(() => {
    for (const dimName of ["overworld", "nether", "the_end"]) {
        let dim;
        try {
            dim = world.getDimension(dimName);
        } catch {
            continue;
        }
        let dodos = [];
        try {
            dodos = dim.getEntities({ type: "both:dodo" });
        } catch {
            continue;
        }
        for (const dodo of dodos) {
            if (!dodo.isValid()) continue;
            if (isTamed(dodo) && !dodo.hasTag("both_digging")) unstickDodo(dodo);
            let sitState = "normal";
            try {
                sitState = dodo.getProperty("both:sit_state") ?? "normal";
            } catch {}
            if (sitState === "dormido") {
                let wake = false;
                try {
                    const block = dim.getBlock({
                        x: Math.floor(dodo.location.x),
                        y: Math.floor(dodo.location.y),
                        z: Math.floor(dodo.location.z)
                    });
                    if (block && (block.typeId === "minecraft:water" || block.typeId === "minecraft:flowing_water")) wake = true;
                } catch {}
                try {
                    if (dodo.isOnGround === false) wake = true;
                } catch {}
                if (isTamed(dodo)) wake = true;
                if (wake) {
                    try {
                        dodo.triggerEvent("both:wake_up");
                    } catch {}
                    try {
                        dodo.setProperty("both:sit_state", "normal");
                    } catch {}
                }
            }
        }
    }
}, 40);

// 6) Danza: la maneja scripts/dino_dance.js (propiedad boh:can_dance + controller.animation.dance).
//    El dodo solo declara la propiedad, la animacion de baile y los eventos boh:on_dance / boh:on_undance.

// 7) Caída estilo pollo / planeo: baja despacio y sin daño (el aleteo "plans" lo hace el resource pack).
//    NUNCA en el agua: la caída lenta los hacía rebotar y quedarse flotando como mosquitos.
system.runInterval(() => {
    for (const dimName of ["overworld", "nether", "the_end"]) {
        try {
            for (const dodo of world.getDimension(dimName).getEntities({ type: "both:dodo" })) {
                try {
                    let wet = false;
                    try {
                        wet = !!dodo.getProperty("boh:wet") || !!dodo.isInWater;
                    } catch {}
                    if (wet) {
                        dodo.removeEffect("slow_falling");
                        continue;
                    }
                    if (dodo.isOnGround || dodo.getVelocity().y > -0.12) continue;
                    dodo.addEffect("slow_falling", 10, { showParticles: false });
                } catch {}
            }
        } catch {}
    }
}, 2);

// 8) "Mojado" + flotación controlada por script.
//    - boh:wet es una propiedad estable (se apaga 1 s después de salir del agua).
//    - Al cambiar, cambia también el grupo de componentes (both:in_water / both:on_land) una sola vez,
//      en lugar de parpadear con is_in_water.
//    - En el agua NO hay behavior.float (rebotaba como mosquito): el script mantiene al dodo a ras de
//      la superficie con una velocidad vertical suave.
const dodoWet = new Map(); // id -> { wet, dry, t }
const DODO_DRY_TICKS = 20;
const DODO_SUBMERGE = 0.3; // cuánto de su cuerpo queda bajo la superficie
function dodoWaterAt(dim, x, y, z) {
    try {
        const b = dim.getBlock({ x: Math.floor(x), y: Math.floor(y), z: Math.floor(z) });
        return b?.typeId === "minecraft:water" || b?.typeId === "minecraft:flowing_water";
    } catch {
        return false;
    }
}
// Altura aproximada de la superficie del agua en la columna del dodo (undefined si no hay agua cerca)
function dodoSurface(dim, x, y, z) {
    const by = Math.floor(y + 0.4);
    let found = null;
    for (let i = 0; i < 4; i++) {
        if (dodoWaterAt(dim, x, by - i, z)) {
            found = by - i;
            break;
        }
    }
    if (found === null) return undefined;
    let top = found;
    for (let i = 0; i < 12 && dodoWaterAt(dim, x, top + 1, z); i++) top++;
    return top + 0.88;
}
system.runInterval(() => {
    for (const dimName of ["overworld", "nether", "the_end"]) {
        let dim;
        try {
            dim = world.getDimension(dimName);
        } catch {
            continue;
        }
        let dodos = [];
        try {
            dodos = dim.getEntities({ type: "both:dodo" });
        } catch {
            continue;
        }
        for (const dodo of dodos) {
            try {
                const { x, y, z } = dodo.location;
                let now = false;
                try {
                    now = !!dodo.isInWater;
                } catch {}
                if (!now) {
                    for (const dy of [-0.7, -0.2, 0.1, 0.4, 0.8]) {
                        if (dodoWaterAt(dim, x, y + dy, z)) {
                            now = true;
                            break;
                        }
                    }
                }
                let st = dodoWet.get(dodo.id);
                if (!st) {
                    st = { wet: now, dry: 0, t: 0 };
                    dodoWet.set(dodo.id, st);
                    dodo.setProperty("boh:wet", now);
                    dodo.triggerEvent(now ? "both:dodo_in_water" : "both:dodo_on_land");
                    continue;
                }
                if (now) {
                    st.dry = 0;
                    if (!st.wet) {
                        st.wet = true;
                        dodo.setProperty("boh:wet", true);
                        dodo.triggerEvent("both:dodo_in_water");
                    }
                } else if (st.wet) {
                    st.dry += 2;
                    if (st.dry >= DODO_DRY_TICKS) {
                        st.wet = false;
                        dodo.setProperty("boh:wet", false);
                        dodo.triggerEvent("both:dodo_on_land");
                    }
                }
                // Reafirma el grupo de agua de vez en cuando (la red de seguridad de la siesta lo reinicia)
                if (st.wet) {
                    st.t += 2;
                    if (st.t >= 40) {
                        st.t = 0;
                        dodo.triggerEvent("both:dodo_in_water");
                    }
                }
            } catch {}
        }
    }
}, 2);

// Flotación suave: mantiene al dodo a ras de la superficie sin rebotes.
system.runInterval(() => {
    for (const dimName of ["overworld", "nether", "the_end"]) {
        let dim;
        try {
            dim = world.getDimension(dimName);
        } catch {
            continue;
        }
        let dodos = [];
        try {
            dodos = dim.getEntities({ type: "both:dodo" });
        } catch {
            continue;
        }
        for (const dodo of dodos) {
            try {
                const st = dodoWet.get(dodo.id);
                if (!st || !st.wet) continue;
                const { x, y, z } = dodo.location;
                const surf = dodoSurface(dim, x, y, z);
                if (surf === undefined || y > surf + 0.5) continue;
                const v = dodo.getVelocity();
                if (v.y > 0.15) continue; // deja pasar los saltos para salir a la orilla
                const dy = surf - DODO_SUBMERGE - y;
                let vy = 0.025 + dy * 0.3; // 0.025 compensa la gravedad y el arrastre del agua
                vy = Math.max(-0.08, Math.min(0.08, vy));
                if (Math.abs(dy) < 0.02) vy = 0.025;
                dodo.clearVelocity();
                dodo.applyImpulse({ x: v.x, y: vy, z: v.z });
            } catch {}
        }
    }
}, 1);
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => dodoWet.delete(removedEntityId));
