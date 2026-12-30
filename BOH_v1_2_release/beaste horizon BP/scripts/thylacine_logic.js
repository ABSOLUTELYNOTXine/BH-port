import { world, system } from "@minecraft/server";

const TILACINO = "both:thylacine";
const TAG_COLERA = "colera_tilacino";
const TAG_PRESA = "presa_tilacino"; // mobs que NO son más grandes que el tilacino

// [adulto es pequeño, cría es pequeña] (hitbox máx. 0.7 ancho x 0.9 alto)
const TAMANOS = {
  "both:gallimimus": [false, true],
  "both:ara_erythrocephala": [true, true],
  "both:ara_erythrocephala_egg": [true, true],
  "boh:archelon": [false, true],
  "boh:baluar": [false, true],
  "both:horseshoe_crab": [false, true],
  "boh:diplocaulus": [false, true],
  "both:dodo": [true, true],
  "both:dodo_egg": [true, true],
  "both:fertile_dodo_egg": [true, true],
  "both:gallimimus_egg": [true, true],
  "both:huehuecanauhtlus_egg": [true, true],
  "both:ichtyornis": [true, true],
  "both:ichtyornis_egg": [true, true],
  "boh:lambeosaurus": [false, true],
  "boh:lambeosaurus_egg": [true, true],
  "both:maip": [false, true],
  "both:maip_egg": [true, true],
  "both:microraptor": [true, true],
  "both:microraptor_egg": [true, true],
  "boh:palaeoniscum": [true, true],
  "boh:hutaraptor": [false, true],
  "boh:hutaraptor_egg": [true, true],
  "both:sabertooth_salmon": [false, true],
  "boh:slovenicus": [true, true],
  "both:stenonichus": [false, true],
  "both:stenonichus_egg": [true, true],
  "boh:thoracopterus": [true, true],
  "both:thylacine": [true, true],
  "both:postosuchus": [false, true],
  "both:postosuchus_egg": [true, true],
  // vanilla
  "minecraft:chicken": [true, true],
  "minecraft:rabbit": [true, true],
  "minecraft:cat": [true, true],
  "minecraft:ocelot": [true, true],
  "minecraft:fox": [true, true],
  "minecraft:wolf": [true, true],
  "minecraft:parrot": [true, true],
  "minecraft:bat": [true, true],
  "minecraft:bee": [true, true],
  "minecraft:frog": [true, true],
  "minecraft:tadpole": [true, true],
  "minecraft:cod": [true, true],
  "minecraft:salmon": [true, true],
  "minecraft:tropicalfish": [true, true],
  "minecraft:pufferfish": [true, true],
  "minecraft:silverfish": [true, true],
  "minecraft:endermite": [true, true],
  "minecraft:cave_spider": [true, true],
  "minecraft:axolotl": [true, true],
  "minecraft:allay": [true, true],
  "minecraft:armadillo": [true, true],
  "minecraft:sheep": [false, true],
  "minecraft:pig": [false, true],
  "minecraft:cow": [false, true],
  "minecraft:mooshroom": [false, true],
  "minecraft:goat": [false, true],
  "minecraft:panda": [false, true],
  "minecraft:llama": [false, true],
  "minecraft:trader_llama": [false, true],
  "minecraft:turtle": [false, true],
  "minecraft:donkey": [false, true],
  "minecraft:mule": [false, true],
  "minecraft:horse": [false, true]
};

// ---------- Marcar presas pequeñas ----------
function marcar(entity) {
  try {
    const t = TAMANOS[entity.typeId];
    if (!t) return;
    const cria = entity.getComponent("minecraft:is_baby") !== undefined;
    if (t[cria ? 1 : 0]) entity.addTag(TAG_PRESA);
    else if (entity.hasTag(TAG_PRESA)) entity.removeTag(TAG_PRESA);
  } catch {}
}

world.afterEvents.entitySpawn.subscribe(({ entity }) => system.run(() => marcar(entity)));
world.afterEvents.entityLoad.subscribe(({ entity }) => system.run(() => marcar(entity)));

// Repaso periódico (crías que crecen y mobs ya presentes)
system.runInterval(() => {
  for (const id of ["overworld", "nether", "the_end"]) {
    for (const entity of world.getDimension(id).getEntities()) marcar(entity);
  }
}, 100);

// ---------- Aullido y cólera ----------
const ultimoAullido = new Map();

world.afterEvents.entityHurt.subscribe(({ hurtEntity, damageSource }) => {
  if (!hurtEntity?.isValid() || hurtEntity.typeId !== TILACINO) return;

  const domesticado = hurtEntity.getComponent("minecraft:is_tamed") !== undefined;
  const atacante = damageSource.damagingEntity;
  // Un tilacino domesticado nunca marca a jugadores (podría ser su dueño)
  if (atacante?.isValid() && atacante.typeId !== TILACINO && !(domesticado && atacante.typeId === "minecraft:player")) {
    atacante.addTag(TAG_COLERA);
  }

  const ahora = system.currentTick;
  if (ahora - (ultimoAullido.get(hurtEntity.id) ?? -100) < 40) return;
  ultimoAullido.set(hurtEntity.id, ahora);

  const { dimension, location } = hurtEntity;
  system.runTimeout(() => {
    // Si ya está en la animación de rugido, esa animación reproduce el sonido
    if (hurtEntity.isValid() && hurtEntity.getComponent("minecraft:mark_variant")?.value === 1) return;
    dimension.playSound("mob.thyla.roar", location, { volume: 1.5 });
  }, 2);
});

// La cólera termina cuando el objetivo muere (los jugadores conservan tags al reaparecer)
world.afterEvents.entityDie.subscribe(({ deadEntity }) => {
  try {
    ultimoAullido.delete(deadEntity.id);
    deadEntity.removeTag(TAG_COLERA);
  } catch {}
});
