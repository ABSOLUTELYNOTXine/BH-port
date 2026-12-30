import { world, system } from "@minecraft/server";

const TAME_CHANCE = 0.7;
// Domesticación (como el Gran Alca): se tira la comida desde TAME_MIN bloques o más (sin agacharse),
// como mucho a TAME_RANGE. Dándosela a mano también doma (el jugador queda como dueño).
const TAME_MIN = 5;
const TAME_RANGE = 16;
const FOOD_RANGE = 10;
const EAT_DIST = 1.5;
const FOODS = new Set([
    "boh:raw_fish_skewers_with_cod", "boh:cooked_fish_skewers_with_cod",
    "boh:raw_fish_skewers_with_tropical_fish", "boh:cooked_fish_skewers_with_tropical_fish",
    "minecraft:cod", "minecraft:salmon", "minecraft:tropical_fish", "minecraft:pufferfish", "minecraft:bone"
]);
const TAME_SOUND = "mob.dunkleo.attack";

world.afterEvents.entityHitEntity.subscribe((event) => {
    const attacker = event.damagingEntity;
    const target = event.hitEntity;

    if (attacker?.typeId === "boh:dunkleosteus") {
        
        if (attacker.getComponent("minecraft:is_baby") || attacker.getComponent("minecraft:ageable")) return;
        
        if (!attacker.isInWater) return;

        if (attacker.hasTag("cooldown_agarre")) return;

        attacker.triggerEvent("boh:start_grab");
        
        system.runTimeout(() => {
            if (!attacker.isValid() || !target.isValid()) return;

            const rideable = attacker.getComponent("minecraft:rideable");
            
            if (rideable && rideable.getRiders().length === 0) {
                try {
                    rideable.addRider(target);
                    
                    attacker.addTag("cooldown_agarre");
                    attacker.addTag("grab_active");

                    let ticks = 0;
                    
                    const grabInterval = system.runInterval(() => {
                        ticks += 20;
                        
                        if (!target.isValid() || !attacker.isValid() || rideable.getRiders().length === 0) {
                            if (attacker.isValid()) {
                                attacker.removeTag("grab_active");
                                attacker.triggerEvent("boh:stop_grab");
                            }
                            system.clearRun(grabInterval);
                            return;
                        }

                        target.applyDamage(3, { cause: "contact", damagingEntity: attacker });

                        if (ticks >= 120) {
                            if (attacker.isValid()) {
                                rideable.ejectRiders();
                                attacker.removeTag("grab_active");
                                attacker.triggerEvent("boh:stop_grab");
                            }
                            system.clearRun(grabInterval);
                        }
                    }, 20);

                    system.runTimeout(() => {
                        if (attacker.isValid()) {
                            attacker.removeTag("cooldown_agarre");
                        }
                    }, 240);

                } catch (error) {
                    console.warn("No se pudo agarrar a la entidad:", error);
                    attacker.triggerEvent("boh:stop_grab");
                }
            } else {
                attacker.triggerEvent("boh:stop_grab");
            }
        }, 1);
    }
});

function isBabyDunkleo(entity) {
    try {
        return entity.hasComponent("minecraft:is_baby") || entity.hasComponent("minecraft:ageable");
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

// Jugador más cercano que esté entre min y radius bloques.
function nearestPlayerBetween(entity, min, radius) {
    try {
        let best, bestDist = Infinity;
        for (const p of entity.dimension.getPlayers({ location: entity.location, maxDistance: radius })) {
            const d = Math.hypot(p.location.x - entity.location.x, p.location.y - entity.location.y, p.location.z - entity.location.z);
            if (d >= min && d < bestDist) { bestDist = d; best = p; }
        }
        return best;
    } catch {
        return undefined;
    }
}

function playMunch(dunkleo) {
    try {
        dunkleo.dimension.playSound(TAME_SOUND, dunkleo.location, { volume: 1, pitch: 1 });
    } catch {}
    try {
        dunkleo.dimension.spawnParticle("minecraft:villager_happy", dunkleo.location);
    } catch {}
}

// Come y lo intenta domar. owner = quien queda como dueño si sale bien.
function ate(dunkleo, owner) {
    try {
        if (isTamed(dunkleo)) return;
        playMunch(dunkleo);
        if (!owner) return;

        if (Math.random() > TAME_CHANCE) {
            owner.onScreenDisplay.setActionBar({ rawtext: [{ translate: "boh.dunkleo.not_trusting" }] });
            return;
        }

        dunkleo.getComponent("minecraft:tameable")?.tame(owner);
        dunkleo.triggerEvent("on_tame");
        dunkleo.dimension.spawnParticle("minecraft:heart_particle", dunkleo.location);
        owner.onScreenDisplay.setActionBar({ rawtext: [{ translate: "boh.dunkleo.tamed" }] });
    } catch (e) {
        console.warn(`[dunkleo] ${e}`);
    }
}

function isWildBaby(d) {
    return isBabyDunkleo(d) && !isTamed(d);
}

// A MANO: darle comida al bebé salvaje con clic derecho.
world.afterEvents.playerInteractWithEntity.subscribe(({ player, target, itemStack }) => {
    try {
        if (target?.typeId !== "boh:dunkleosteus" || !itemStack || !FOODS.has(itemStack.typeId)) return;
        if (!isWildBaby(target)) return;
        let creative = false;
        try { creative = player.getGameMode() === "creative"; } catch { }
        if (!creative) {
            const c = player.getComponent("minecraft:inventory")?.container;
            const slot = player.selectedSlotIndex;
            const cur = c?.getItem(slot);
            if (cur) {
                if (cur.amount > 1) { cur.amount -= 1; c.setItem(slot, cur); } else c.setItem(slot, undefined);
            }
        }
        ate(target, player);
    } catch (e) {
        console.warn(`[dunkleo] ${e}`);
    }
});

// LANZADA: el bebé salvaje va hacia la comida tirada al agua (si hay un jugador a 5+ bloques) y se la come.
function nearestFood(d) {
    let best, bestD = Infinity;
    for (const e of d.dimension.getEntities({ type: "minecraft:item", location: d.location, maxDistance: FOOD_RANGE })) {
        const stack = e.getComponent("minecraft:item")?.itemStack;
        if (!stack || !FOODS.has(stack.typeId)) continue;
        const dd = Math.hypot(e.location.x - d.location.x, e.location.y - d.location.y, e.location.z - d.location.z);
        if (dd < bestD) { best = e; bestD = dd; }
    }
    return best ? { item: best, dist: bestD } : undefined;
}

system.runInterval(() => {
    for (const dimName of ["overworld", "nether", "the_end"]) {
        let list = [];
        try { list = world.getDimension(dimName).getEntities({ type: "boh:dunkleosteus" }); } catch { continue; }
        for (const d of list) {
            try {
                if (!d.isValid() || !d.isInWater || !isWildBaby(d)) continue;
                const owner = nearestPlayerBetween(d, TAME_MIN, TAME_RANGE);
                if (!owner) continue;
                const f = nearestFood(d);
                if (!f) continue;
                const it = f.item, stack = it.getComponent("minecraft:item").itemStack;

                if (f.dist <= EAT_DIST) {
                    const at = it.location;
                    it.remove();
                    if (stack.amount > 1) { stack.amount -= 1; d.dimension.spawnItem(stack, at); }
                    ate(d, owner);
                    continue;
                }
                const dx = it.location.x - d.location.x, dy = it.location.y - d.location.y, dz = it.location.z - d.location.z;
                const L = Math.hypot(dx, dy, dz) || 1, sp = 0.22;
                const v = d.getVelocity();
                d.applyImpulse({ x: (dx / L * sp - v.x) * 0.35, y: (dy / L * sp - v.y) * 0.35, z: (dz / L * sp - v.z) * 0.35 });
                d.setRotation({ x: 0, y: Math.atan2(-dx, dz) * 180 / Math.PI });
            } catch { }
        }
    }
}, 2);
