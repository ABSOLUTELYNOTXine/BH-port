import { world, system } from "@minecraft/server";

/*
 * ATAQUE Y RUGIDO DEL JINETE
 *
 * Flujo (todo en el JSON de la entidad, el script solo lee el tag):
 *   Jugador golpea (click izq.) -> damage_sensor (la montura no recibe daño)
 *     -> evento "boh:rider_attack" -> tag "boh_rider_hit" -> este script
 *   Jugador interactúa (click der.) -> interact (cooldown 10 s, solo con jinete)
 *     -> evento "boh:rider_roar"   -> tag "boh_rider_roar" -> este script
 *
 * El damage_sensor e interact filtran por el tag "boh_riding_dino" que este
 * script pone al jugador mientras monta un dino de la tabla (igual que McArk).
 * Para que el golpe llegue a la montura, el rideable tiene "rider_can_interact"
 * y mientras hay jinete se activa el grupo "boh:rider_hitbox" (custom_hit_test
 * más alto, sin tocar la colisión física); al desmontar se quita.
 *
 * Para agregar un dino montable: añadirlo a RIDER_ATTACKS y aplicarle los
 * mismos 4 cambios en su JSON (ver cualquiera de los 5 ya hechos).
 *
 * Campos de ataque:
 *   range      radio en bloques desde la montura
 *   damage     daño (2 = 1 corazón)
 *   cooldown   segundos entre ataques
 *   arc        ángulo frontal (grados) en el que se golpea; 360 = alrededor
 *   effect     efecto al enemigo o null: { id, duration (ticks), amplifier }
 *              ej.: { id: "slowness", duration: 60, amplifier: 1 }
 *   animation  animación que se reproduce al atacar (o null)
 *   attackEvent evento de la entidad al atacar (o null)
 * Campos de rugido (roar: null si el dino no ruge):
 *   event      evento de la entidad que dispara el rugido (o null)
 *   animation  animación a reproducir (o null)
 *   sound      sonido a reproducir (o null)
 *   cooldown   (opcional) segundos de cooldown interno del rugido. Si se define,
 *              el interact del JSON NO lleva "cooldown": el botón siempre se ve
 *              y, mientras dura el cooldown, el toque se ignora (decorativo).
 */
const RIDER_ATTACKS = {
    "both:gallimimus": {
        range: 3, damage: 5, cooldown: 0.8, arc: 120, effect: null,
        animation: "animation.gallimimus.attack", attackEvent: null,
        roar: { event: null, animation: "animation.gallimimus.scream", sound: "mob.gallimimus.roar", cooldown: 10 }
    },
    "both:huehuecanauhtlus": {
        range: 5, damage: 20, cooldown: 1, arc: 120, effect: null,
        animation: "animation.huehuecanauhtlus.attack", attackEvent: null,
        roar: { event: "both:start_roar", animation: null, sound: null, cooldown: 10 }
    },
    "boh:lambeosaurus": {
        range: 5, damage: 18, cooldown: 1.5, arc: 120, effect: null,
        animation: "animation.lambeosaurus.attack1", attackEvent: "controlled_attack",
        roar: { event: "boh:start_roar", animation: null, sound: null, cooldown: 10 }
    },
    "both:maip": {
        range: 7, damage: 18, bleed: true, cooldown: 1, arc: 120, effect: null,
        animation: "animation.maip.attack", attackEvent: "controlled_attack",
        roar: { event: "both:start_roar", animation: null, sound: null, cooldown: 10 }
    },
    "boh:hutaraptor": {
        range: 5, damage: 16, bleed: true, cooldown: 1, arc: 120, effect: null,
        animation: "animation.hutaraptor.attack", attackEvent: "controlled_attack",
        roar: { event: null, animation: "animation.hutaraptor.roar", sound: null, cooldown: 10 }
    }
};

const HIT_TAG = "boh_rider_hit";
const ROAR_TAG = "boh_rider_roar";
const RIDING_TAG = "boh_riding_dino";
const HIT_PLAYERS = false;

const nextAttackTick = new Map();
const nextRoarTick = new Map();

function isValid(entity) {
    return typeof entity.isValid === "function" ? entity.isValid() : entity.isValid;
}

function isValidTarget(target, dino, rider) {
    if (!isValid(target) || target.id === dino.id || target.id === rider.id) return false;
    if (!HIT_PLAYERS && target.typeId === "minecraft:player") return false;
    if (!target.getComponent("minecraft:health")) return false;
    if (target.getComponent("minecraft:is_tamed")) return false;
    return true;
}

function riderAttack(dino, rider, cfg) {
    const now = system.currentTick;
    if (now < (nextAttackTick.get(dino.id) ?? 0)) return;
    nextAttackTick.set(dino.id, now + Math.round(cfg.cooldown * 20));

    if (cfg.attackEvent) { try { dino.triggerEvent(cfg.attackEvent); } catch (e) {} }
    if (cfg.animation) { try { dino.playAnimation(cfg.animation); } catch (e) {} }

    const view = rider.getViewDirection();
    const len = Math.hypot(view.x, view.z) || 1;
    const dir = { x: view.x / len, z: view.z / len };
    const minDot = Math.cos((cfg.arc / 2) * Math.PI / 180);
    const origin = dino.location;

    for (const target of dino.dimension.getEntities({ location: origin, maxDistance: cfg.range })) {
        if (!isValidTarget(target, dino, rider)) continue;

        const dx = target.location.x - origin.x;
        const dz = target.location.z - origin.z;
        const dist = Math.hypot(dx, dz);
        if (dist > 0.3 && (dx * dir.x + dz * dir.z) / dist < minDot) continue;

        try {
            target.applyDamage(cfg.damage, { cause: "entityAttack", damagingEntity: rider });
            if (cfg.bleed) startBleed(target);
            if (cfg.effect) {
                target.addEffect(cfg.effect.id, cfg.effect.duration, { amplifier: cfg.effect.amplifier ?? 0 });
            }
        } catch (e) {}
    }
}

// Sangrado: 1 de daño por segundo durante 5 s.
const BLEEDLESS = new Set([
    "minecraft:skeleton", "minecraft:wither_skeleton", "minecraft:stray", "minecraft:bogged",
    "minecraft:skeleton_horse", "minecraft:iron_golem", "minecraft:snow_golem", "minecraft:vex",
    "minecraft:allay", "minecraft:breeze", "minecraft:guardian", "minecraft:elder_guardian",
    "minecraft:copper_golem", "minecraft:creaking"
]);
const bleeding = new Map();

function bloodDrop(target) {
    const id = target.typeId;
    let particle = "boh:blood";
    if (id.includes("spider") || id === "minecraft:creeper" || id === "minecraft:slime") particle = "boh:blood_green";
    else if (["minecraft:enderman", "minecraft:shulker", "minecraft:wither", "minecraft:endermite"].includes(id)) particle = "boh:blood_purple";
    else if (id === "minecraft:magma_cube") particle = "boh:blood_orange";
    else if (id === "minecraft:warden") particle = "boh:blood_blue";
    const { x, y, z } = target.location;
    target.dimension.spawnParticle(particle, { x, y: y + 0.5, z });
}

function startBleed(target) {
    try {
        if (!isValid(target) || BLEEDLESS.has(target.typeId)) return;
        bleeding.set(target.id, { target, ticks: 100 });
        bloodDrop(target);
    } catch (e) {}
}

system.runInterval(() => {
    for (const [id, data] of bleeding) {
        try {
            if (!isValid(data.target) || data.target.getComponent("minecraft:health")?.currentValue <= 0) {
                bleeding.delete(id);
                continue;
            }
            data.ticks--;
            if (data.ticks % 20 === 0) {
                data.target.applyDamage(1);
                bloodDrop(data.target);
            }
            if (data.ticks <= 0) bleeding.delete(id);
        } catch (e) {
            bleeding.delete(id);
        }
    }
}, 1);

function riderRoar(dino, roar) {
    if (!roar) return;
    if (roar.cooldown) {
        const now = system.currentTick;
        if (now < (nextRoarTick.get(dino.id) ?? 0)) return; // en cooldown: el botón queda decorativo
        nextRoarTick.set(dino.id, now + Math.round(roar.cooldown * 20));
    }
    if (roar.event) { try { dino.triggerEvent(roar.event); } catch (e) {} }
    if (roar.animation) { try { dino.playAnimation(roar.animation); } catch (e) {} }
    if (roar.sound) { try { dino.dimension.playSound(roar.sound, dino.location); } catch (e) {} }
}

system.runInterval(() => {
    for (const player of world.getAllPlayers()) {
        const mount = player.getComponent("minecraft:riding")?.entityRidingOn;
        const cfg = mount && isValid(mount) ? RIDER_ATTACKS[mount.typeId] : undefined;

        if (!cfg) {
            if (player.hasTag(RIDING_TAG)) player.removeTag(RIDING_TAG);
            continue;
        }
        if (!player.hasTag(RIDING_TAG)) player.addTag(RIDING_TAG);

        if (mount.hasTag(HIT_TAG)) {
            mount.removeTag(HIT_TAG);
            riderAttack(mount, player, cfg);
        }
        if (mount.hasTag(ROAR_TAG)) {
            mount.removeTag(ROAR_TAG);
            riderRoar(mount, cfg.roar);
        }
    }
}, 1);

world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => {
    nextAttackTick.delete(removedEntityId);
    nextRoarTick.delete(removedEntityId);
});
