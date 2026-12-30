import { world, system } from "@minecraft/server";

const ID = "boh:sacabambaspis";
const DIMS = ["overworld", "nether", "the_end"];

// Solo se queda si hay coral vivo cerca (los de huevo o /summon no se tocan)
function hasCoral(e) {
    const l = e.location;
    for (let x = -6; x <= 6; x += 2) for (let z = -6; z <= 6; z += 2) for (let y = -10; y <= 1; y++) {
        try {
            const id = e.dimension.getBlock({ x: Math.floor(l.x) + x, y: Math.floor(l.y) + y, z: Math.floor(l.z) + z })?.typeId;
            if (id && id.includes("coral") && !id.includes("dead_")) return true;
        } catch { }
    }
    return false;
}

world.afterEvents.entitySpawn.subscribe(({ entity }) => {
    try {
        if (entity.typeId !== ID) return;
    } catch { return; }
    system.runTimeout(() => {
        try {
            if (!entity.getProperty("boh:natural")) return;
            if (!hasCoral(entity)) { entity.remove(); return; }
            entity.setProperty("boh:natural", false);
        } catch { }
    }, 2);
});

// Agua más cercana (para saltar hacia ella cuando está varado)
function findWater(e, range = 16) {
    const l = e.location;
    for (let r = 1; r <= range; r++) {
        for (let i = 0; i < 16; i++) {
            const a = i / 16 * Math.PI * 2;
            const x = l.x + Math.cos(a) * r, z = l.z + Math.sin(a) * r;
            for (let dy = 2; dy >= -6; dy--) {
                try {
                    const id = e.dimension.getBlock({ x: Math.floor(x), y: Math.floor(l.y + dy), z: Math.floor(z) })?.typeId;
                    if (id === "minecraft:water" || id === "minecraft:flowing_water") return { x, z };
                } catch { }
            }
        }
    }
    return undefined;
}

// Fuera del agua: saltitos como el pez globo, pero dirigidos al agua más cercana
system.runInterval(() => {
    for (const dim of DIMS) {
        let list = [];
        try { list = world.getDimension(dim).getEntities({ type: ID }); } catch { continue; }
        for (const e of list) {
            try {
                if (e.isInWater || !e.isOnGround) continue;
                const w = findWater(e);
                let x = (Math.random() - 0.5) * 0.12, z = (Math.random() - 0.5) * 0.12;
                if (w) {
                    const dx = w.x - e.location.x, dz = w.z - e.location.z, d = Math.hypot(dx, dz) || 1;
                    x = dx / d * 0.17; z = dz / d * 0.17;
                    e.setRotation({ x: 0, y: Math.atan2(-x, z) * 180 / Math.PI });
                }
                e.applyImpulse({ x, y: 0.28, z });
                e.dimension.playSound("mob.fish.flop", e.location, { volume: 1, pitch: 0.9 + Math.random() * 0.3 });
            } catch { }
        }
    }
}, 10);
