import { world, system, ItemStack } from "@minecraft/server";
import { PAGINAS, IDIOMAS, INICIO, VISTAS } from "./libro_datos";

// Flujo: golpe -> damage_sensor (sin daño) -> evento -> tag -> este script
const ITEM = "boh:libro_guia_item";
const DIMENSIONES = ["overworld", "nether", "the_end"];
const TAGS_IDIOMA = IDIOMAS.map((codigo) => "boh_idioma_" + codigo);
const golpes = new Map();
// Corrige la puntería: súbelo si aún tienes que mirar por encima del botón; bájalo si es por debajo
const AJUSTE_Y = 24;
// Lo que dura la animación de caída antes de soltar el ítem (la animación "caer" dura 16 ticks)
const TICKS_CAIDA = 16;

const libros = () => DIMENSIONES.flatMap((id) => world.getDimension(id).getEntities({ type: "boh:libro_guia" }));

function cercanos(libro, max) {
  return libro.dimension.getPlayers({ location: libro.location, maxDistance: max, closest: 8 });
}

// Primer jugador cercano que esté mirando un botón: { jugador, sel }
function mirando(libro) {
  for (const jugador of cercanos(libro, 8)) {
    const sel = botonMirado(jugador, libro);
    if (sel) return { jugador, sel };
  }
  return undefined;
}

function irA(libro, pagina) {
  libro.setProperty("boh:pagina", pagina);
  libro.dimension.playSound("item.book.page_turn", libro.location);
  try { libro.runCommand("playanimation @s animation.libro_guia.pasar"); } catch {}
}

function pulsar(libro, jugador, accion) {
  const idioma = IDIOMAS.indexOf(accion);
  if (idioma >= 0) {
    libro.setProperty("boh:idioma", idioma);
    for (const tag of [...TAGS_IDIOMA, "boh_idioma_es", "boh_idioma_en"]) jugador.removeTag(tag);
    jugador.addTag(TAGS_IDIOMA[idioma]);
    libro.dimension.playSound("random.click", libro.location);
    return;
  }
  libro.dimension.playSound("random.click", libro.location);
  irA(libro, accion === "menu" ? 0 : INICIO[accion]);
}

function golpear(libro, paso) {
  if (libro.getProperty("boh:caido")) return;
  const pagina = libro.getProperty("boh:pagina");
  // Mirando un botón: se pulsa el botón, no se pasa la página
  const m = mirando(libro);
  if (m) {
    golpes.delete(libro.id);
    pulsar(libro, m.jugador, PAGINAS[pagina].botones[m.sel - 1][1]);
    return;
  }
  const ahora = system.currentTick;
  const lista = (golpes.get(libro.id) ?? []).filter((g) => ahora - g.tick <= 16);
  lista.push({ tick: ahora, pagina });

  if (lista.length >= 3) {
    golpes.delete(libro.id);
    libro.setProperty("boh:pagina", lista[0].pagina);
    libro.setProperty("boh:caido", true);
    libro.dimension.playSound("random.anvil_land", libro.location, { volume: 0.4, pitch: 1.4 });
    // Cuando termina de caer se suelta como ítem (se puede volver a colocar)
    system.runTimeout(() => soltar(libro), TICKS_CAIDA);
    return;
  }
  golpes.set(libro.id, lista);
  irA(libro, (pagina + paso + PAGINAS.length) % PAGINAS.length);
}

function dar(jugador) {
  const item = new ItemStack(ITEM, 1);
  const sobra = jugador.getComponent("inventory")?.container?.addItem(item);
  if (sobra) jugador.dimension.spawnItem(sobra, jugador.location);
}

// El libro cae por los golpes: desaparece la entidad y queda el ítem en el suelo
function soltar(libro) {
  try {
    const dim = libro.dimension;
    const pos = { x: libro.location.x, y: libro.location.y + 0.3, z: libro.location.z };
    libro.remove();
    limpiar(libro.id);
    dim.spawnItem(new ItemStack(ITEM, 1), pos);
    dim.playSound("random.pop", pos);
  } catch {}
}

function recoger(libro) {
  const jugador = cercanos(libro, 8).find((j) => j.isSneaking);
  if (!jugador) return;
  dar(jugador);
  libro.dimension.playSound("random.pop", libro.location);
  limpiar(libro.id);
  libro.remove();
}

// Primera vez que el jugador entra al mundo: recibe el libro
world.afterEvents.playerSpawn.subscribe(({ player, initialSpawn }) => {
  if (!initialSpawn || player.getDynamicProperty("boh:libro_dado")) return;
  system.runTimeout(() => {
    try {
      if (player.getDynamicProperty("boh:libro_dado")) return;
      dar(player);
      player.setDynamicProperty("boh:libro_dado", true);
    } catch {}
  }, 40);
});

// Al colocar el libro toma el idioma guardado del jugador más cercano (inglés si no eligió)
function iniciar(libro) {
  if (libro.getDynamicProperty("boh:iniciado2")) return;
  const jugador = cercanos(libro, 32)[0];
  if (!jugador) return;
  let idioma = TAGS_IDIOMA.findIndex((tag) => jugador.hasTag(tag));
  // Etiquetas de la versión anterior (solo español/inglés)
  if (idioma < 0) idioma = jugador.hasTag("boh_idioma_es") ? IDIOMAS.indexOf("es_ES") : 0;
  libro.setProperty("boh:idioma", idioma);
  libro.setDynamicProperty("boh:iniciado2", true);
}

system.runInterval(() => {
  for (const libro of libros()) {
    try {
      iniciar(libro);
      if (libro.removeTag("boh_libro_rec")) { recoger(libro); continue; }
      if (libro.removeTag("boh_libro_sig")) golpear(libro, 1);
      if (libro.removeTag("boh_libro_ant")) golpear(libro, -1);
    } catch {}
  }
}, 1);

// Textura de la página y marco del botón mirado
system.runInterval(() => {
  for (const libro of libros()) {
    try {
      const info = PAGINAS[libro.getProperty("boh:pagina")];
      const sel = libro.getProperty("boh:caido") ? 0 : mirando(libro)?.sel ?? 0;
      const tex = libro.getProperty("boh:idioma") * PAGINAS.length + libro.getProperty("boh:pagina");
      const marco = sel ? info.botones[sel - 1][2] : 0;
      if (libro.getProperty("boh:sel") !== marco) libro.setProperty("boh:sel", marco);
      if (libro.getProperty("boh:tex") !== tex) libro.setProperty("boh:tex", tex);
    } catch {}
  }
}, 2);

// Qué botón mira el jugador: cruza su mirada con el plano inclinado del libro
// y elige el botón MÁS CERCANO a ese punto (no hace falta acertar justo encima).
const ANG = 22 * Math.PI / 180;
const punto = (a, b) => a.x * b.x + a.y * b.y + a.z * b.z;

// Tamaño de la página del libro en píxeles de textura (256 x 160 = 60 x 37.5 unidades del modelo)
const PAG_W = 256, PAG_H = 160;
// Qué tan lejos del botón (en píxeles de textura) todavía cuenta como mirarlo:
// crece con la distancia al libro, porque a más distancia cuesta más apuntar.
const TOL_BASE = 6, TOL_DIST = 1.2, TOL_MAX = 13;
// Cuánto se puede salir de la página y seguir eligiendo el botón más cercano
const MARGEN_PAG = 10;
// El botón que ya estaba marcado se mantiene si no hay otro claramente más cerca (evita parpadeo)
const VENTAJA_PREVIO = 3;
const previo = new Map();

const limpiar = (libroId) => {
  for (const k of [...previo.keys()]) if (k.startsWith(libroId + "|")) previo.delete(k);
};

// Distancia (px) del punto al rectángulo del botón; 0 si está dentro
const distRect = (tx, ty, [a, b, c, d]) => Math.hypot(Math.max(a - tx, 0, tx - c), Math.max(b - ty, 0, ty - d));

function botonMirado(jugador, libro) {
  const ojo = jugador.getHeadLocation(), dir = jugador.getViewDirection(), o = libro.location;
  const dx = ojo.x - o.x, dz = ojo.z - o.z, l = Math.hypot(dx, dz);
  const clave = libro.id + "|" + jugador.id;
  if (l < 0.2 || l > 8) { previo.delete(clave); return 0; }
  const n = { x: dx / l, z: dz / l };
  const m = { x: n.x * Math.cos(ANG), y: Math.sin(ANG), z: n.z * Math.cos(ANG) };
  const arriba = { x: -n.x * Math.sin(ANG), y: Math.cos(ANG), z: -n.z * Math.sin(ANG) };
  const derecha = { x: n.z, y: 0, z: -n.x };
  const piv = { x: o.x, y: o.y + 3 / 16, z: o.z };
  const den = punto(dir, m);
  if (den >= 0) { previo.delete(clave); return 0; }
  const t = (punto({ x: piv.x - ojo.x, y: piv.y - ojo.y, z: piv.z - ojo.z }, m) + 2 / 16) / den;
  if (t <= 0) { previo.delete(clave); return 0; }
  const h = { x: ojo.x + dir.x * t - piv.x, y: ojo.y + dir.y * t - piv.y, z: ojo.z + dir.z * t - piv.z };
  const tx = (punto(h, derecha) * 16 + 30) / 60 * PAG_W;
  const ty = (39.5 - punto(h, arriba) * 16) / 37.5 * PAG_H - AJUSTE_Y;
  // Mirando fuera del libro: nada seleccionado
  if (tx < -MARGEN_PAG || tx > PAG_W + MARGEN_PAG || ty < -MARGEN_PAG || ty > PAG_H + MARGEN_PAG) {
    previo.delete(clave);
    return 0;
  }
  const botones = PAGINAS[libro.getProperty("boh:pagina")].botones;
  const tol = Math.min(TOL_MAX, TOL_BASE + TOL_DIST * l);
  let mejor = 0, dMejor = Infinity, dPrevio = Infinity;
  const ant = previo.get(clave) ?? 0;
  botones.forEach(([r], i) => {
    const d = distRect(tx, ty, r);
    // Si dos botones empatan (por ejemplo ambos con la mirada dentro), gana el de centro más cercano
    const desempate = Math.hypot((r[0] + r[2]) / 2 - tx, (r[1] + r[3]) / 2 - ty) * 0.001;
    if (d + desempate < dMejor) { dMejor = d + desempate; mejor = i + 1; }
    if (i + 1 === ant) dPrevio = d;
  });
  let sel = dMejor <= tol ? mejor : 0;
  if (sel && ant && ant !== sel && dPrevio <= tol && dPrevio <= dMejor + VENTAJA_PREVIO) sel = ant;
  if (sel) previo.set(clave, sel); else previo.delete(clave);
  return sel;
}

// Cuántos ticks dura cada vista (variantes y crías, alternadas)
const TICKS_VISTA = 40;
const inicio = new Map();

// Modelo aplanado que acompaña a cada libro
system.runInterval(() => {
  for (const id of DIMENSIONES) {
    const dim = world.getDimension(id);
    const lista = dim.getEntities({ type: "boh:libro_guia" });
    const modelos = new Map();
    for (const m of dim.getEntities({ type: "boh:guia_modelo" })) {
      const dueno = m.getDynamicProperty("boh:libro");
      if (!lista.some((l) => l.id === dueno) || modelos.has(dueno)) m.remove();
      else modelos.set(dueno, m);
    }
    for (const libro of lista) {
      try {
        let m = modelos.get(libro.id);
        if (!m) {
          m = dim.spawnEntity("boh:guia_modelo", libro.location);
          m.setDynamicProperty("boh:libro", libro.id);
        }
        m.teleport(libro.location);
        const pagina = libro.getProperty("boh:pagina");
        const mob = PAGINAS[pagina].modelo;
        if (mob >= 0) {
          let i = inicio.get(m.id);
          if (!i || i.pagina !== pagina) inicio.set(m.id, (i = { pagina, tick: system.currentTick }));
          m.setProperty("boh:mob", mob);
          m.setProperty("boh:var", Math.floor((system.currentTick - i.tick) / TICKS_VISTA) % VISTAS[mob]);
        }
        m.setProperty("boh:ver", mob >= 0 && !libro.getProperty("boh:caido"));
      } catch {}
    }
  }
}, 2);
