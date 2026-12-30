import { world, system, BlockComponentTypes } from "@minecraft/server";


const DEBUG = false;

const DANCE_PROPERTY = "boh:can_dance";
const INTERVAL_TICKS = 10;
const MAX_CHUNK_FAILS = 6;
const RADIUS = 7;

const jukeboxesActivos = new Map();

function debug(mensaje) {
  if (DEBUG) console.warn(`[JukeboxDebug] ${mensaje}`);
}

world.afterEvents.playerInteractWithBlock.subscribe(({ block }) => {
  if (!block || block.typeId !== "minecraft:jukebox") return;

  const recordPlayer = block.getComponent(BlockComponentTypes.RecordPlayer);
  if (!recordPlayer) return;

  const key = getBlockKey(block);
  const { dimension, location } = block;

  const reproduciendo = recordPlayer.isPlaying();
  debug(`Interacción ${key} | playing=${reproduciendo}`);

  if (!reproduciendo) {
    limpiarJukebox(key);
    return;
  }

  if (jukeboxesActivos.has(key)) return;

  const entidadesTrackeadas = new Map();
  aplicarEstadoBaile(dimension, location, entidadesTrackeadas, true);

  let chunkFailCount = 0;

  const intervalId = system.runInterval(() => {
    if (!dimension.isChunkLoaded(location)) {
      if (++chunkFailCount >= MAX_CHUNK_FAILS) limpiarJukebox(key);
      return;
    }

    chunkFailCount = 0;

    if (block.typeId !== "minecraft:jukebox" || !recordPlayer.isPlaying()) {
      limpiarJukebox(key);
      return;
    }

    aplicarEstadoBaile(dimension, location, entidadesTrackeadas, true);
  }, INTERVAL_TICKS);

  jukeboxesActivos.set(key, {
    intervalId,
    entidades: entidadesTrackeadas,
    location,
    dimension
  });
});

function aplicarEstadoBaile(dimension, location, entidadesTrackeadas, estado) {
  const cercanas = dimension.getEntities({ location, maxDistance: RADIUS });

  const idsActuales = new Set();

  for (const entidad of cercanas) {
    if (!entidad.isValid) continue;

    const id = entidad.id;
    idsActuales.add(id);

    if (entidadesTrackeadas.has(id)) continue;

    try {
      if (entidad.getProperty(DANCE_PROPERTY) !== undefined) {
        entidad.setProperty(DANCE_PROPERTY, estado);
        entidadesTrackeadas.set(id, entidad);
      }
    } catch {}
  }

  for (const [id, entidad] of entidadesTrackeadas) {
    if (idsActuales.has(id)) continue;

    if (entidad.isValid) {
      try { entidad.setProperty(DANCE_PROPERTY, false); } catch {}
    }
    entidadesTrackeadas.delete(id);
  }
}

function limpiarJukebox(key) {
  const data = jukeboxesActivos.get(key);
  if (!data) return;

  system.clearRun(data.intervalId);

  for (const entidad of data.entidades.values()) {
    if (entidad.isValid) {
      try { entidad.setProperty(DANCE_PROPERTY, false); } catch {}
    }
  }

  jukeboxesActivos.delete(key);
}

function getBlockKey(block) {
  const { x, y, z } = block.location;
  return `${block.dimension.id}:${x}:${y}:${z}`;
}

world.afterEvents.entityLoad.subscribe(({ entity }) => {
  try {
    if (entity.getProperty(DANCE_PROPERTY) === true) {
      entity.resetProperty(DANCE_PROPERTY);
    }
  } catch {}
});