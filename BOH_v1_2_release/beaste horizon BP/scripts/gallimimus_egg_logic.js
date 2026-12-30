import { world, system } from "@minecraft/server";

// ─────────────────────────────────────────────────────────────
//  Huevo de Gallimimus (both:gallimimus_egg)
//   Igual que el huevo de baluar: se agrieta por etapas (0 -> 1 -> 2)
//   y en la última eclosiona un Gallimimus bebé.
//   Sobre musgo avanza 4 veces más rápido (0.4 vs 0.1 en el baluar).
//   La etapa vive en minecraft:variant (grupos galli_egg:stage_1/2 del JSON).
// ─────────────────────────────────────────────────────────────

const EGG_ID = "both:gallimimus_egg";
const GALLI_ID = "both:gallimimus";
const DIMENSIONS = ["overworld", "nether", "the_end"];

const CHECK_INTERVAL_TICKS = 20;   // se evalúa 1 vez por segundo
const ADVANCE_CHANCE = 0.0125;     // ~80 s por etapa de media (~4 min en total)
const MOSS_MULTIPLIER = 4;         // sobre musgo: ~20 s por etapa
const LAST_STAGE = 2;

function getDim(name) {
  try { return world.getDimension(name); } catch { return undefined; }
}

function isOnMoss(egg) {
  try {
    const { x, y, z } = egg.location;
    const below = egg.dimension.getBlock({ x: Math.floor(x), y: Math.floor(y - 0.1), z: Math.floor(z) });
    return below?.typeId === "minecraft:moss_block";
  } catch { return false; }
}

function getStage(egg) {
  try { return egg.getComponent("minecraft:variant")?.value ?? 0; } catch { return 0; }
}

function crack(egg, nextStage) {
  egg.triggerEvent(`galli_egg:stage_${nextStage}`);
  const { x, y, z } = egg.location;
  try { egg.dimension.playSound("block.turtle_egg.crack", egg.location); } catch {}
  try { egg.dimension.spawnParticle("minecraft:crop_growth_emitter", { x, y: y + 0.3, z }); } catch {}
}

function hatch(egg) {
  const dim = egg.dimension;
  const loc = egg.location;
  try { dim.playSound("block.turtle_egg.drop", loc); } catch {}
  try { dim.spawnParticle("minecraft:crop_growth_emitter", { x: loc.x, y: loc.y + 0.3, z: loc.z }); } catch {}
  try {
    dim.spawnEntity(`${GALLI_ID}<minecraft:entity_born>`, loc);
  } catch {
    // Respaldo por comando, igual que el baluar
    try { dim.runCommand(`summon ${GALLI_ID} ${loc.x} ${loc.y} ${loc.z} 0 0 minecraft:entity_born`); } catch {}
  }
  egg.remove();
}

system.runInterval(() => {
  for (const dimName of DIMENSIONS) {
    const dim = getDim(dimName);
    if (!dim) continue;

    let eggs;
    try { eggs = dim.getEntities({ type: EGG_ID }); } catch { continue; }

    for (const egg of eggs) {
      try {
        const chance = ADVANCE_CHANCE * (isOnMoss(egg) ? MOSS_MULTIPLIER : 1);
        if (Math.random() > chance) continue;

        const stage = getStage(egg);
        if (stage < LAST_STAGE) crack(egg, stage + 1);
        else hatch(egg);
      } catch {}
    }
  }
}, CHECK_INTERVAL_TICKS);
