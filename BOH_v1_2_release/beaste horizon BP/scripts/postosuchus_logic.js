import { world, system, GameMode } from "@minecraft/server";

const POSTO = "both:postosuchus";
const PRESA = "presa_postosuchus";
const DIMS = ["overworld", "nether", "the_end"];

// Adultos iguales o más grandes que el Postosuchus: no son presa.
const GRANDES = new Set([
  POSTO, "boh:archelon", "boh:dunkleosteus", "boh:pleciosaurus", "both:gallimimus",
  "both:gran_alca", "both:huehuecanauhtlus", "boh:lambeosaurus", "both:maip", "both:majungasaurus", "boh:hutaraptor",
  "minecraft:iron_golem", "minecraft:ravager", "minecraft:warden", "minecraft:wither", "minecraft:ender_dragon",
  "minecraft:ghast", "minecraft:happy_ghast", "minecraft:elder_guardian", "minecraft:enderman", "minecraft:sniffer",
  "minecraft:camel", "minecraft:hoglin", "minecraft:zoglin", "minecraft:horse", "minecraft:donkey", "minecraft:mule",
  "minecraft:llama", "minecraft:trader_llama", "minecraft:polar_bear", "minecraft:panda"
]);

const SIN_SANGRE = new Set([
  "minecraft:skeleton", "minecraft:wither_skeleton", "minecraft:stray", "minecraft:bogged", "minecraft:skeleton_horse",
  "minecraft:iron_golem", "minecraft:snow_golem", "minecraft:vex", "minecraft:allay", "minecraft:breeze",
  "minecraft:guardian", "minecraft:elder_guardian", "minecraft:copper_golem", "minecraft:creaking"
]);

const valido = (e) => { try { return typeof e?.isValid === "function" ? e.isValid() : !!e?.isValid; } catch { return false; } };
const esCria = (e) => e.getComponent("minecraft:is_baby") !== undefined;

// ---------- Presas ----------
function marcar(e) {
  try {
    if (e.typeId === "minecraft:player" || !e.getComponent("minecraft:movement")) return;
    if (GRANDES.has(e.typeId) && !esCria(e)) e.removeTag(PRESA);
    else if (e.typeId !== POSTO) e.addTag(PRESA);
  } catch {}
}
world.afterEvents.entitySpawn.subscribe(({ entity }) => system.run(() => marcar(entity)));
world.afterEvents.entityLoad.subscribe(({ entity }) => system.run(() => marcar(entity)));
system.runInterval(() => {
  for (const id of DIMS) for (const e of world.getDimension(id).getEntities()) marcar(e);
}, 100);

function buscarPresa(posto) {
  const { dimension, location } = posto;
  const cerca = dimension.getEntities({ location, maxDistance: 18, tags: [PRESA] });
  const jugadores = dimension.getPlayers({ location, maxDistance: 18 })
    .filter((p) => p.getGameMode() !== GameMode.creative && p.getGameMode() !== GameMode.spectator);
  let mejor, d = Infinity;
  for (const e of [...cerca, ...jugadores]) {
    const dist = Math.hypot(e.location.x - location.x, e.location.y - location.y, e.location.z - location.z);
    if (dist < d) { d = dist; mejor = e; }
  }
  return mejor;
}

// ---------- Agua ----------
function esAgua(dim, x, y, z) {
  const b = dim.getBlock({ x, y, z });
  return b?.typeId === "minecraft:water" || b?.typeId === "minecraft:flowing_water";
}
// Altura de la superficie del agua bajo el Postosuchus, o undefined si no hay
function superficie(e) {
  const { x, y, z } = e.location;
  let by = Math.floor(y - 0.3);
  if (esAgua(e.dimension, x, by, z)) {
    for (let i = 0; i < 2 && esAgua(e.dimension, x, by + 1, z); i++) by++;
    if (esAgua(e.dimension, x, by + 1, z)) return undefined;
    by += 1;
  } else if (!esAgua(e.dimension, x, by - 1, z)) return undefined;
  return Math.abs(y - by) < 1.3 ? by : undefined;
}
// Salpicadura grande (vanilla) alrededor de las patas, más alta y dispersa
function salpicarGrande(e, cantidad) {
  const { x, y, z } = e.location;
  for (let i = 0; i < cantidad; i++) {
    try {
      e.dimension.spawnParticle("minecraft:water_splash_particle", {
        x: x + (Math.random() - 0.5) * 1.6, y: y + 0.1 + Math.random() * 0.4, z: z + (Math.random() - 0.5) * 1.6
      });
    } catch {}
  }
}
// Estela: gotas hacia atrás, a lo largo de la dirección contraria al avance
function estela(e) {
  try {
    const v = e.getViewDirection();
    const { x, y, z } = e.location;
    for (let i = 1; i <= 4; i++) {
      for (let k = 0; k < 3; k++) {
        e.dimension.spawnParticle("minecraft:water_splash_particle_manual", {
          x: x - v.x * i * 0.7 + (Math.random() - 0.5) * 1.2,
          y: y + Math.random() * 0.5,
          z: z - v.z * i * 0.7 + (Math.random() - 0.5) * 1.2
        });
      }
    }
  } catch {}
}
function salpicar(e, cantidad, radio, altura) {
  const { x, y, z } = e.location;
  for (let i = 0; i < cantidad; i++) {
    e.dimension.spawnParticle("minecraft:water_splash_particle_manual", {
      x: x + (Math.random() - 0.5) * radio, y: y + Math.random() * altura, z: z + (Math.random() - 0.5) * radio
    });
  }
}

// ---------- Estado de cada Postosuchus ----------
const estados = new Map();

function actualizar(e) {
  const t = system.currentTick;
  let s = estados.get(e.id);
  if (!s) {
    s = { roarHasta: 0, shakeHasta: 0, proximoRoar: 0, herido: -1000, mojado: false, presa: undefined };
    estados.set(e.id, s);
    // Limpia estados que quedaron a medias al recargar el mundo
    if (["sleep", "roar", "shake"].some((n) => e.getProperty(`both:posto_${n}`))) e.triggerEvent("both:calm");
    e.setProperty("both:posto_water", false);
    return;
  }
  const dormido = e.getProperty("both:posto_sleep");
  const cria = esCria(e);

  if ((s.roarHasta && t >= s.roarHasta) || (s.shakeHasta && t >= s.shakeHasta)) {
    s.roarHasta = 0;
    s.shakeHasta = 0;
    e.triggerEvent("both:calm");
    return;
  }
  const ocupado = s.roarHasta > 0 || s.shakeHasta > 0;
  if (s.shakeHasta && t % 2 === 0) salpicar(e, cria ? 3 : 8, cria ? 0.8 : 2, cria ? 0.5 : 1.3);

  // Siesta: de poco antes a poco después del mediodía (6000)
  if (t % 10 === 0) {
    const hora = world.getTimeOfDay();
    const siesta = hora >= 5200 && hora < 6800 && t - s.herido > 400;
    if (dormido && (!siesta || e.isInWater)) e.triggerEvent("both:calm");
    else if (!dormido && siesta && !ocupado && e.isOnGround && !e.isInWater) {
      s.presa = undefined;
      e.triggerEvent("both:sleep");
      return;
    }
  }
  if (dormido) return;

  // Avistar enemigo y rugir
  if (!cria && t % 10 === 0) {
    const antes = valido(s.presa);
    s.presa = buscarPresa(e);
    if (s.presa && !antes && !ocupado && t >= s.proximoRoar && e.isOnGround && !e.isInWater) {
      s.roarHasta = t + 55;
      s.proximoRoar = t + 600;
      e.triggerEvent("both:start_roar");
      e.dimension.playSound("mob.posto.roar", e.location, { volume: 1.8 });
      return;
    }
  }

  // Correr sobre el agua mientras caza
  let corriendo = false;
  if (!cria && !ocupado && valido(s.presa)) {
    const y = superficie(e);
    const dx = s.presa.location.x - e.location.x;
    const dz = s.presa.location.z - e.location.z;
    const dist = Math.hypot(dx, dz);
    if (y !== undefined && dist > 2 && s.presa.location.y > y - 1.5) {
      corriendo = true;
      e.setRotation({ x: 0, y: Math.atan2(-dx, dz) * 180 / Math.PI });
      e.clearVelocity();
      e.applyImpulse({
        x: (dx / dist) * 0.3,
        y: Math.max(-0.2, Math.min(0.35, (y + 0.05 - e.location.y) * 0.5)),
        z: (dz / dist) * 0.3
      });
      // Muchas gotas de agua al correr sobre la superficie (cada tick) + salpicadura grande
      salpicar(e, 16, 1.8, 0.7);
      salpicarGrande(e, 2);
      if (t % 3 === 0) estela(e);
    }
  }
  if (!corriendo && !ocupado && (e.isInWater || superficie(e) !== undefined)) {
    try {
      const vel = e.getVelocity();
      if (Math.hypot(vel.x, vel.z) > 0.1) salpicar(e, cria ? 4 : 10, cria ? 0.8 : 1.6, cria ? 0.3 : 0.6);
    } catch {}
  }
  if (e.getProperty("both:posto_water") !== corriendo) e.setProperty("both:posto_water", corriendo);

  // Sacudirse al salir del agua
  if (e.isInWater && !corriendo) s.mojado = true;
  else if (s.mojado && e.isOnGround && !e.isInWater && !corriendo && !ocupado) {
    s.mojado = false;
    s.shakeHasta = t + 30;
    e.triggerEvent("both:start_shake");
  }
}

system.runInterval(() => {
  for (const id of DIMS) {
    for (const e of world.getDimension(id).getEntities({ type: POSTO })) {
      try { actualizar(e); } catch {}
    }
  }
}, 1);

world.afterEvents.entityHurt.subscribe(({ hurtEntity }) => {
  try {
    if (hurtEntity.typeId !== POSTO) return;
    const s = estados.get(hurtEntity.id);
    if (s) s.herido = system.currentTick;
    if (hurtEntity.getProperty("both:posto_sleep")) hurtEntity.triggerEvent("both:calm");
  } catch {}
});

// ---------- Sangrado ----------
const sangrando = new Map();

function sangre(typeId) {
  if (typeId.includes("spider") || typeId === "minecraft:creeper" || typeId === "minecraft:slime") return "boh:blood_green";
  if (["minecraft:shulker", "minecraft:endermite"].includes(typeId)) return "boh:blood_purple";
  if (typeId === "minecraft:magma_cube") return "boh:blood_orange";
  return "boh:blood";
}
function gotear(e) {
  const { x, y, z } = e.location;
  e.dimension.spawnParticle(sangre(e.typeId), {
    x: x + (Math.random() - 0.5) * 0.4, y: y + 0.5 + (Math.random() - 0.5) * 0.4, z: z + (Math.random() - 0.5) * 0.4
  });
}

world.afterEvents.entityHitEntity.subscribe(({ damagingEntity, hitEntity }) => {
  try {
    if (damagingEntity?.typeId !== POSTO || !valido(hitEntity) || SIN_SANGRE.has(hitEntity.typeId)) return;
    sangrando.set(hitEntity.id, { e: hitEntity, ticks: 100 });
    for (let i = 0; i < 3; i++) gotear(hitEntity);
  } catch {}
});

system.runInterval(() => {
  for (const [id, d] of sangrando) {
    try {
      if (!valido(d.e) || d.e.getComponent("minecraft:health")?.currentValue <= 0) { sangrando.delete(id); continue; }
      if (d.ticks % 20 === 0) { d.e.applyDamage(1); gotear(d.e); }
      if (--d.ticks <= 0) sangrando.delete(id);
    } catch { sangrando.delete(id); }
  }
}, 1);

world.afterEvents.entityDie.subscribe(({ deadEntity }) => {
  try { sangrando.delete(deadEntity.id); estados.delete(deadEntity.id); } catch {}
});
