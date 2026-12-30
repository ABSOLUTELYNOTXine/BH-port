import { world, system, EquipmentSlot } from "@minecraft/server";

// ─────────────────────────────────────────────────────────────
//  Gallimimus (both:gallimimus)
//   1) Susto  -> entierra la cabeza (suelo blando) o corre (suelo duro)
//   2) Montura -> con una pluma en la mano el Gallimimus corre
//   3) Rugido ocasional (animación) cuando está quieto
//  Los eventos/grupos de componentes viven en entities/galli.json
// ─────────────────────────────────────────────────────────────

const GALLI_ID = "both:gallimimus";
const FEATHER_ID = "boh:gallimimus_feather";
const DIMENSIONS = ["overworld", "nether", "the_end"];

// Familias que cuentan como depredador (los que asustan al Gallimimus)
const PREDATOR_FAMILIES = ["carnivore", "giganotosaurus", "tyrannosaurus", "predator"];

const SCARE_RADIUS = 9;              // bloques: un depredador así de cerca lo asusta
const SCAN_INTERVAL_TICKS = 10;      // cada cuánto se buscan depredadores
const BURY_COOLDOWN_TICKS = 200;     // 10 s sin volver a enterrar tras un susto
const ROAR_CHECK_TICKS = 100;
const ROAR_CHANCE = 0.02;

// Solo estos bloques cuentan como suelo blando donde puede enterrar la cabeza.
// Piedra, deepslate, ladrillos, madera, arenisca, etc. NO están: ahí solo huye.
const SOFT_GROUND = new Set([
  "minecraft:grass_block",
  "minecraft:dirt",
  "minecraft:coarse_dirt",
  "minecraft:rooted_dirt",
  "minecraft:podzol",
  "minecraft:mycelium",
  "minecraft:dirt_with_roots",
  "minecraft:grass_path",
  "minecraft:dirt_path",
  "minecraft:farmland",
  "minecraft:sand",
  "minecraft:red_sand",
  "minecraft:gravel",
  "minecraft:clay",
  "minecraft:mud",
  "minecraft:moss_block",
  "minecraft:pale_moss_block",
  "minecraft:soul_sand",
  "minecraft:soul_soil",
  "minecraft:snow",
  "minecraft:snow_layer",
]);

const cooldowns = new Map();     // entityId -> tick hasta el que no puede volver a enterrar
const runningMounts = new Map(); // entityId -> true mientras corre con la pluma
const fallPeak = new Map();      // entityId -> Y más alta desde que dejó el suelo
const revisados = new Set();     // ya se les limpió un aleteo atascado de antes
const flapping = new Set();      // entityIds que están haciendo la animación de aleteo

const FLAP_MIN_FALL = 3;         // bloques de caída para empezar a aletear
const FALL_CHECK_TICKS = 2;

// ───────────── utilidades ─────────────

function getDim(name) {
  try { return world.getDimension(name); } catch { return undefined; }
}

function isAlive(entity) {
  try {
    const hp = entity.getComponent("minecraft:health");
    return !hp || hp.currentValue > 0;
  } catch { return false; }
}

function isBuried(entity) {
  try {
    return entity.getComponent("minecraft:type_family")?.hasTypeFamily("galli_buried") === true;
  } catch { return false; }
}

function isFleeing(entity) {
  try {
    return entity.getComponent("minecraft:mark_variant")?.value === 3;
  } catch { return false; }
}

function hasRider(entity) {
  try {
    const riders = entity.getComponent("minecraft:rideable")?.getRiders();
    return !!riders && riders.length > 0;
  } catch { return false; }
}

function standingOnSoftGround(entity) {
  try {
    const { x, y, z } = entity.location;
    const block = entity.dimension.getBlock({
      x: Math.floor(x),
      y: Math.floor(y - 0.1),
      z: Math.floor(z),
    });
    return !!block && SOFT_GROUND.has(block.typeId);
  } catch { return false; }
}

// ¿El atacante está detrás del Gallimimus? (más de ~100° respecto a hacia dónde mira)
function isBehind(galli, attacker) {
  try {
    const view = galli.getViewDirection();
    const dx = attacker.location.x - galli.location.x;
    const dz = attacker.location.z - galli.location.z;
    const dist = Math.hypot(dx, dz);
    const viewLen = Math.hypot(view.x, view.z);
    if (dist < 0.001 || viewLen < 0.001) return false;
    const dot = (view.x * dx + view.z * dz) / (viewLen * dist);
    return dot < -0.2;
  } catch { return false; }
}

// ───────────── acciones (alerta / sacudida / rugido) ─────────────
// Se activan con la propiedad galli:action (el controlador del cliente las reproduce
// por encima de caminar/nadar/ocultarse). Un "token" evita que un reinicio viejo corte uno nuevo.
const actionTokens = new Map();
function currentAction(galli) {
  try { return galli.getProperty("galli:action") ?? "none"; } catch { return "none"; }
}
function setAction(galli, name, ticks) {
  try {
    const id = galli.id;
    const token = (actionTokens.get(id) ?? 0) + 1;
    actionTokens.set(id, token);
    galli.setProperty("galli:action", name);
    system.runTimeout(() => {
      try {
        if (actionTokens.get(id) === token && isAlive(galli)) galli.setProperty("galli:action", "none");
      } catch {}
    }, ticks);
    return true;
  } catch { return false; }
}
function isWet(galli) {
  try { return !!galli.getProperty("galli:wet"); } catch { return false; }
}

// ───────────── agua: propiedad "mojado" estable + sacudida al salir ─────────────
const SHAKE_TICKS = 44;             // ~2.17 s, lo que dura la animación
const SHAKE_MIN_WET_TICKS = 20;     // tiene que haber estado 1 s en el agua
const WET_DRY_TICKS = 10;           // retardo para que no parpadee en la superficie
const wetState = new Map();         // entityId -> { wet, wetT, dry, pending, pendingUntil }

function waterAt(dim, x, y, z) {
  try {
    const b = dim.getBlock({ x: Math.floor(x), y: Math.floor(y), z: Math.floor(z) });
    return b?.typeId === "minecraft:water" || b?.typeId === "minecraft:flowing_water";
  } catch { return false; }
}

function startShake(galli) {
  if (!setAction(galli, "shake", SHAKE_TICKS)) return;
  let n = 0;
  const h = system.runInterval(() => {
    try {
      if (!isAlive(galli) || n >= SHAKE_TICKS / 2 || currentAction(galli) !== "shake") throw 0;
      const { x, y, z } = galli.location;
      for (let i = 0; i < 6; i++) {
        galli.dimension.spawnParticle("minecraft:water_splash_particle_manual", {
          x: x + (Math.random() - 0.5) * 2.2, y: y + 0.4 + Math.random() * 1.9, z: z + (Math.random() - 0.5) * 2.2
        });
      }
    } catch {
      system.clearRun(h);
      return;
    }
    n++;
  }, 2);
}

system.runInterval(() => {
  const tick = system.currentTick;
  for (const dimName of DIMENSIONS) {
    const dim = getDim(dimName);
    if (!dim) continue;
    let gallis;
    try { gallis = dim.getEntities({ type: GALLI_ID }); } catch { continue; }
    for (const galli of gallis) {
      try {
        const id = galli.id;
        const { x, y, z } = galli.location;
        const now = galli.isInWater || waterAt(dim, x, y + 0.3, z);
        let st = wetState.get(id);
        if (!st) {
          st = { wet: isWet(galli), wetT: 0, dry: 0, pending: false, pendingUntil: 0 };
          wetState.set(id, st);
        }
        if (now) {
          st.dry = 0;
          st.wetT += 2;
          if (!st.wet) { st.wet = true; galli.setProperty("galli:wet", true); }
        } else if (st.wet) {
          st.dry += 2;
          if (st.dry >= WET_DRY_TICKS) {
            st.wet = false;
            galli.setProperty("galli:wet", false);
            if (st.wetT >= SHAKE_MIN_WET_TICKS) { st.pending = true; st.pendingUntil = tick + 80; }
            st.wetT = 0;
          }
        }
        if (st.pending && !st.wet) {
          if (tick > st.pendingUntil) { st.pending = false; continue; }
          if (!galli.isOnGround) continue;   // espera a pisar tierra firme
          st.pending = false;
          if (galli.hasComponent("minecraft:is_baby") || isBuried(galli) || hasRider(galli) || isFleeing(galli)) continue;
          if (currentAction(galli) === "shake") continue;
          startShake(galli);
        }
      } catch {}
    }
  }
}, 2);

// ───────────── susto ─────────────

function scare(galli) {
  const tick = system.currentTick;
  try {
    if (!isAlive(galli)) return;
    if (isBuried(galli) || hasRider(galli)) return;
    if ((cooldowns.get(galli.id) ?? 0) > tick) return;

    cooldowns.set(galli.id, tick + BURY_COOLDOWN_TICKS);

    const canBury = !galli.hasComponent("minecraft:is_baby") && !galli.isInWater && galli.isOnGround && standingOnSoftGround(galli);

    if (canBury) {
      galli.triggerEvent("galli:bury_head");
      try { galli.dimension.playSound("dig.gravel", galli.location); } catch {}
    } else {
      // Suelo duro (piedra, etc.) o agua: no puede enterrar la cabeza, solo huye
      galli.triggerEvent("galli:flee_after_attack");
    }
  } catch {}
}

// Contraataque: al recibir un golpe, el Gallimimus responde UNA vez y luego huye.
// (El JSON hace el resto: se detiene 0.7 s -> galli:start_panic_escape -> corre.)
const COUNTER_DAMAGE = 6;          // mismo daño que su minecraft:attack
const COUNTER_DELAY_TICKS = 6;     // para que coincida con la animación de ataque
const COUNTER_REACH = 4;           // bloques: si el atacante ya está lejos, no llega
const countering = new Set();      // entityIds que ya están en su contraataque

world.afterEvents.entityHurt.subscribe((event) => {
  const galli = event.hurtEntity;
  if (!galli || galli.typeId !== GALLI_ID) return;
  const attacker = event.damageSource?.damagingEntity;
  if (!attacker || attacker.typeId === GALLI_ID) return;
  if (event.damageSource.cause !== "entityAttack") return;
  if (isBuried(galli) || isFleeing(galli)) return;               // enterrado o ya huyendo: no contraataca
  if (galli.hasComponent("minecraft:is_baby") || galli.hasComponent("minecraft:is_tamed")) return;
  if (hasRider(galli) || countering.has(galli.id)) return;

  const id = galli.id;
  countering.add(id);

  system.runTimeout(() => {
    countering.delete(id);
    try {
      if (!isAlive(galli) || isBuried(galli)) return;
      try { galli.playAnimation("animation.gallimimus.attack", { blendOutTime: 0.2 }); } catch {}
      const a = galli.location, b = attacker.location;
      if (Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z) <= COUNTER_REACH) {
        attacker.applyDamage(COUNTER_DAMAGE, { cause: "entityAttack", damagingEntity: galli });
      }
    } catch {}
  }, COUNTER_DELAY_TICKS);
});

// Depredador cerca -> susto
system.runInterval(() => {
  for (const dimName of DIMENSIONS) {
    const dim = getDim(dimName);
    if (!dim) continue;

    let gallis;
    try { gallis = dim.getEntities({ type: GALLI_ID }); } catch { continue; }
    if (!gallis.length) continue;

    const predators = [];
    for (const family of PREDATOR_FAMILIES) {
      try {
        for (const p of dim.getEntities({ families: [family] })) {
          if (p.hasComponent("minecraft:is_tamed")) continue; // los domados no asustan
          predators.push(p);
        }
      } catch {}
    }
    if (!predators.length) continue;

    const r2 = SCARE_RADIUS * SCARE_RADIUS;
    for (const galli of gallis) {
      if (isBuried(galli) || isFleeing(galli) || isWet(galli)) continue;   // nunca se oculta en el agua
      const gl = galli.location;
      for (const p of predators) {
        const pl = p.location;
        const dx = pl.x - gl.x, dy = pl.y - gl.y, dz = pl.z - gl.z;
        if (dx * dx + dy * dy + dz * dz <= r2) {
          scare(galli);
          break;
        }
      }
    }
  }
}, SCAN_INTERVAL_TICKS);

// Al sacar la cabeza, pequeño cooldown para que no se vuelva a enterrar en bucle
world.afterEvents.dataDrivenEntityTrigger.subscribe((event) => {
  const { entity, eventId } = event;
  if (!entity || entity.typeId !== GALLI_ID) return;

  if (eventId === "galli:unbury_head" || eventId === "galli:panic_unbury") {
    cooldowns.set(entity.id, system.currentTick + BURY_COOLDOWN_TICKS);
    try { entity.dimension.playSound("dig.grass", entity.location); } catch {}
  } else if (eventId === "galli:on_dismount" || eventId === "galli:on_unsaddled") {
    runningMounts.delete(entity.id);
  }
});

world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => {
  cooldowns.delete(removedEntityId);
  runningMounts.delete(removedEntityId);
  fallPeak.delete(removedEntityId);
  flapping.delete(removedEntityId);
  revisados.delete(removedEntityId);
  countering.delete(removedEntityId);
  wetState.delete(removedEntityId);
  actionTokens.delete(removedEntityId);
});

// ───────────── montura: pluma en la mano = corre ─────────────

function isHoldingFeather(player) {
  try {
    const eq = player.getComponent("minecraft:equippable");
    if (!eq) return false;
    return eq.getEquipment(EquipmentSlot.Mainhand)?.typeId === FEATHER_ID
        || eq.getEquipment(EquipmentSlot.Offhand)?.typeId === FEATHER_ID;
  } catch { return false; }
}

system.runInterval(() => {
  for (const player of world.getAllPlayers()) {
    try {
      const mount = player.getComponent("minecraft:riding")?.entityRidingOn;
      if (!mount || mount.typeId !== GALLI_ID) continue;

      // Sin daño de caída para quien lo monta (el Gallimimus ya es inmune por damage_sensor)
      player.addEffect("slow_falling", 10, { amplifier: 0, showParticles: false });

      const wantsRun = isHoldingFeather(player);
      const running = runningMounts.has(mount.id);

      if (wantsRun && !running) {
        mount.triggerEvent("galli:run_start");
        runningMounts.set(mount.id, true);
      } else if (!wantsRun && running) {
        mount.triggerEvent("galli:run_stop");
        runningMounts.delete(mount.id);
      }
    } catch {}
  }
}, 4);

// ───────────── rugido ocasional (solo animación) ─────────────

system.runInterval(() => {
  for (const dimName of DIMENSIONS) {
    const dim = getDim(dimName);
    if (!dim) continue;

    let gallis;
    try { gallis = dim.getEntities({ type: GALLI_ID }); } catch { continue; }

    for (const galli of gallis) {
      try {
        if (Math.random() > ROAR_CHANCE) continue;
        if (galli.hasComponent("minecraft:is_baby")) continue;
        if (isBuried(galli) || isFleeing(galli) || hasRider(galli)) continue;
        if (galli.isInWater || galli.isSleeping) continue;

        const v = galli.getVelocity();
        if (Math.hypot(v.x, v.z) > 0.02) continue;

        if (isWet(galli) || currentAction(galli) !== "none") continue;
        setAction(galli, "roar", 40);
      } catch {}
    }
  }
}, ROAR_CHECK_TICKS);


// ───────────── aleteo al caer desde 3+ bloques ─────────────

function setFlap(galli, on) {
  const id = galli.id;
  if (on && !flapping.has(id)) {
    flapping.add(id);
    galli.triggerEvent("galli:flap_start");
  } else if (!on && (flapping.has(id) || !revisados.has(id))) {
    revisados.add(id);
    flapping.delete(id);
    galli.triggerEvent("galli:flap_stop");
  }
}

system.runInterval(() => {
  for (const dimName of DIMENSIONS) {
    const dim = getDim(dimName);
    if (!dim) continue;

    let gallis;
    try { gallis = dim.getEntities({ type: GALLI_ID }); } catch { continue; }

    for (const galli of gallis) {
      try {
        const id = galli.id;
        const y = galli.location.y;

        // En el suelo o en el agua: se acaba la caída y el aleteo
        if (galli.isOnGround || galli.isInWater) {
          fallPeak.delete(id);
          setFlap(galli, false);
          continue;
        }

        // En el aire: recuerda el punto más alto y mide cuánto ha caído
        const peak = Math.max(fallPeak.get(id) ?? y, y);
        fallPeak.set(id, peak);

        if (galli.getVelocity().y < 0 && peak - y >= FLAP_MIN_FALL) {
          setFlap(galli, true);
          galli.addEffect("slow_falling", 10, { showParticles: false }); // baja aleteando, sin daño
        }
      } catch {}
    }
  }
}, FALL_CHECK_TICKS);
