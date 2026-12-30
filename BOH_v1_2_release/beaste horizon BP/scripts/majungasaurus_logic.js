import { world, system } from "@minecraft/server";

// Cola cruda: comerla provoca náuseas (15 s).
world.afterEvents.itemCompleteUse.subscribe(({ itemStack, source }) => {
    if (itemStack?.typeId !== "both:majungasaurus_tail") return;
    try { source.addEffect("nausea", 300, { amplifier: 0, showParticles: true }); } catch {}
});

// TAMEO POR PICKUP (como el Pegomastax de McArk):
// el BP recoge la carne -> el controller bp_food la detecta en la boca ->
// come -> "scriptevent boh:majunga_ate" -> aquí se suma progreso.
const MEAT = new Set(["both:raw_big_beast_meat", "both:cooked_big_beast_meat", "both:raw_medium_beast_meat", "both:cooked_medium_beast_meat", "both:raw_small_beast_meat", "both:cooked_small_beast_meat", "boh:raw_lambeosaurus_meat", "boh:cooked_lambeosaurus_meat", "boh:raw_baluar_thigh", "boh:cooked_baluar_thigh", "minecraft:beef", "minecraft:cooked_beef", "minecraft:porkchop", "minecraft:cooked_porkchop", "minecraft:mutton", "minecraft:cooked_mutton", "minecraft:chicken", "minecraft:cooked_chicken", "minecraft:rabbit", "minecraft:cooked_rabbit", "minecraft:rotten_flesh"]);
const EAT_HEAL = 6;
const OWNER_RADIUS = 16;
const PROGRESS = "boh:tame_progress";
// Tameo desactivado de momento. Poner en true para reactivarlo.
const TAMING_ENABLED = false;

function isTamed(e) {
    return !!e.getComponent("minecraft:is_tamed");
}

function trigger(e, name) {
    try {
        if (e?.typeId === "both:majungasaurus") e.triggerEvent(name);
    } catch {}
}

system.afterEvents.scriptEventReceive.subscribe(({ id, sourceEntity: m }) => {
    if (id !== "boh:majunga_ate" || !m) return;
    try {
        const hp = m.getComponent("minecraft:health");
        hp?.setCurrentValue(Math.min(hp.effectiveMax, hp.currentValue + EAT_HEAL));
        if (!TAMING_ENABLED || isTamed(m)) return;

        const players = m.dimension.getPlayers({ location: m.location, maxDistance: OWNER_RADIUS });
        if (players.length === 0) return;

        // Solo suma progreso el jugador AGACHADO más cercano dentro del rango.
        let player;
        let bestDist = Infinity;
        for (const p of players) {
            if (!p.isSneaking) continue;
            const d = (p.location.x - m.location.x) ** 2 + (p.location.y - m.location.y) ** 2 + (p.location.z - m.location.z) ** 2;
            if (d < bestDist) {
                bestDist = d;
                player = p;
            }
        }
        if (!player) {
            // Nadie agachado: no suma; se avisa al jugador más cercano.
            const near = m.dimension.getPlayers({ location: m.location, maxDistance: OWNER_RADIUS, closest: 1 })[0];
            near?.onScreenDisplay.setActionBar({ rawtext: [{ translate: "boh.majunga.crouch_hint" }] });
            return;
        }

        const total = Math.min(100, (m.getDynamicProperty(PROGRESS) ?? 0) + 25);
        m.setDynamicProperty(PROGRESS, total);
        player.onScreenDisplay.setActionBar({ rawtext: [{ translate: "boh.majunga.taming", with: [`${total}`] }] });
        if (total < 100) return;

        m.getComponent("minecraft:tameable")?.tame(player);
        m.triggerEvent("both:majunga_on_tame");
        m.dimension.spawnParticle("minecraft:heart_particle", { ...m.location, y: m.location.y + 3 });
    } catch (e) {
        console.warn(`[majunga] ${e}`);
    }
});

// El sigilo se pierde al atacar o recibir daño; dormido, primero se levanta.
world.afterEvents.entityHitEntity.subscribe(({ damagingEntity }) => trigger(damagingEntity, "both:majunga_end_stalk"));
world.afterEvents.entityHurt.subscribe(({ hurtEntity }) => {
    trigger(hurtEntity, "both:majunga_end_stalk");
    trigger(hurtEntity, "both:majunga_day_wake");
    trigger(hurtEntity, "both:majunga_tamed_wake_hurt");
});

// Animación de comer al alimentar a mano a uno domesticado.
world.afterEvents.playerInteractWithEntity.subscribe(({ target, beforeItemStack }) => {
    try {
        if (target?.typeId !== "both:majungasaurus" || !isTamed(target)) return;
        if (!beforeItemStack || !MEAT.has(beforeItemStack.typeId)) return;
        if (target.getComponent("minecraft:mark_variant")?.value !== 0) return;
        target.triggerEvent("both:majunga_eat_start");
    } catch {}
});

// PELEA ENTRE MAJUNGASAURIOS (salvajes)
// Los targets propios del JSON a veces no se disparan entre ellos (estados de sigilo, rugido,
// comida...). Este empujón los hace pelear siempre: cada 2 s, cada majungasaurio salvaje
// despierto provoca al salvaje más cercano que esté en su radio (48 de noche, 12 de día).
// El provocado lo ataca de vuelta por hurt_by_target y de ahí siguen solos.
const MAJ_ID = "both:majungasaurus";
const FIGHT_CHECK_TICKS = 40;
const FIGHT_COOLDOWN_TICKS = 300;
const FIGHT_RANGE_NIGHT = 48;
const FIGHT_RANGE_DAY = 12;
const fightUntil = new Map();

function majMark(e) {
    try { return e.getComponent("minecraft:mark_variant")?.value ?? 0; } catch { return 0; }
}

system.runInterval(() => {
    const now = system.currentTick;
    const isDay = world.getTimeOfDay() < 12000;
    const range = isDay ? FIGHT_RANGE_DAY : FIGHT_RANGE_NIGHT;
    for (const dimId of ["overworld", "nether", "the_end"]) {
        let list;
        try { list = world.getDimension(dimId).getEntities({ type: MAJ_ID }); } catch { continue; }
        if (list.length < 2) continue;
        const wild = list.filter((e) => { try { return e.isValid && !isTamed(e); } catch { return false; } });
        for (const a of wild) {
            try {
                if ((fightUntil.get(a.id) ?? 0) > now) continue;
                const ma = majMark(a);
                if (ma !== 0 && ma !== 2) continue; // dormido, rugiendo, comiendo, levantándose...
                let best, bd = range * range;
                for (const b of wild) {
                    if (b.id === a.id || (fightUntil.get(b.id) ?? 0) > now) continue;
                    if (majMark(b) === 3 || b.isInWater || !b.isOnGround) continue;
                    const dx = a.location.x - b.location.x, dy = a.location.y - b.location.y, dz = a.location.z - b.location.z;
                    const d = dx * dx + dy * dy + dz * dz;
                    if (d < bd) { bd = d; best = b; }
                }
                if (!best) continue;
                fightUntil.set(a.id, now + FIGHT_COOLDOWN_TICKS);
                fightUntil.set(best.id, now + FIGHT_COOLDOWN_TICKS);
                trigger(a, "both:majunga_end_stalk");
                best.applyDamage(1, { cause: "entityAttack", damagingEntity: a });
            } catch {}
        }
    }
}, FIGHT_CHECK_TICKS);

world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => fightUntil.delete(removedEntityId));
