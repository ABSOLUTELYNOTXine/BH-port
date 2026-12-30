import { world, system, EntityDamageCause } from "@minecraft/server";

world.afterEvents.itemUse.subscribe((event) => {
    const player = event.source;
    const itemStack = event.itemStack;

    if (itemStack.typeId === "both:ara_erythrocephala_feather") {
        system.run(() => {
            const rideable = player.getComponent("minecraft:rideable");
            if (!rideable) return;
            const riders = rideable.getRiders();
            const erythro = riders.find(r => r.typeId === "both:ara_erythrocephala" && !r.hasComponent("minecraft:is_baby"));

            if (erythro && erythro.isValid()) {
                rideable.ejectRiders();
                const viewDir = player.getViewDirection();
                const dim = player.dimension;

                const spawnLoc = {
                    x: player.location.x + viewDir.x * 1.5,
                    y: player.location.y + 1.0,
                    z: player.location.z + viewDir.z * 1.5
                };
                
                try {
                    erythro.teleport(spawnLoc, { dimension: dim });
                } catch (e) {}

                try {
                    erythro.setProperty("both:is_missile", true);
                } catch (e) {}

                try {
                    dim.playSound("mob.ghast.fireball", spawnLoc, { volume: 1.0, pitch: 1.2 });
                } catch (e) {}

                let missileDamage = 2;
                try {
                    const armorVal = erythro.getProperty("both:ara_armor");
                    if (armorVal === 1) missileDamage = 4;
                    else if (armorVal === 2) missileDamage = 6;
                    else if (armorVal === 3) missileDamage = 8;
                    else if (armorVal === 4) missileDamage = 10;
                    else if (armorVal === 5) missileDamage = 14;
                } catch (e) {}

                try {
                    erythro.applyImpulse({
                        x: viewDir.x * 1.8,
                        y: viewDir.y * 1.0 + 0.3,
                        z: viewDir.z * 1.8
                    });
                } catch (e) {}

                let ticks = 0;
                let hasHit = false;

                const missileInterval = system.runInterval(() => {
                    ticks++;
                    if (!erythro.isValid() || ticks > 120) {
                        try { erythro.setProperty("both:is_missile", false); } catch(e) {}
                        system.clearRun(missileInterval);
                        return;
                    }

                    let erythroLoc;
                    try {
                        erythroLoc = erythro.location;
                        if (!hasHit) {
                            dim.spawnParticle("both:ara_trail", erythroLoc);
                        }
                    } catch (e) {
                        system.clearRun(missileInterval);
                        return;
                    }

                    if (!hasHit) {
                        try {
                            const entitiesAround = dim.getEntities({ location: erythroLoc, maxDistance: 1.5 });
                            for (const target of entitiesAround) {
                                if (target.id !== player.id && target.id !== erythro.id) {
                                    target.applyDamage(missileDamage, {
                                        cause: EntityDamageCause.entityAttack,
                                        damagingEntity: player
                                    });
                                    hasHit = true;
                                    break;
                                }
                            }
                        } catch (e) {}

                        try {
                            const block = dim.getBlock({ x: Math.floor(erythroLoc.x), y: Math.floor(erythroLoc.y), z: Math.floor(erythroLoc.z) });
                            if (block && !block.isAir && block.typeId !== "minecraft:water" && block.typeId !== "minecraft:lava") {
                                hasHit = true;
                            }
                        } catch (e) {}
                    }

                    if (hasHit || ticks > 20) {
                        try {
                            erythro.setProperty("both:is_missile", false);
                        } catch (e) {}

                        try {
                            const pLoc = player.location;
                            const dx = pLoc.x - erythroLoc.x;
                            const dy = pLoc.y - erythroLoc.y;
                            const dz = pLoc.z - erythroLoc.z;
                            const dist = Math.sqrt(dx*dx + dy*dy + dz*dz);

                            if (dist < 2.0) {
                                system.clearRun(missileInterval);
                            } else {
                                erythro.applyImpulse({
                                    x: (dx / dist) * 0.1,
                                    y: (dy / dist) * 0.1 + 0.03,
                                    z: (dz / dist) * 0.1
                                });
                            }
                        } catch (e) {
                            system.clearRun(missileInterval);
                        }
                    }
                }, 1);
            }
        });
    }
});

system.runInterval(() => {
    for (const player of world.getAllPlayers()) {
        let isDeepInWater = false;
        try {
            const block = player.dimension.getBlock({
                x: Math.floor(player.location.x),
                y: Math.floor(player.location.y + 1),
                z: Math.floor(player.location.z)
            });
            if (block && (block.typeId === "minecraft:water" || block.typeId === "minecraft:flowing_water")) {
                isDeepInWater = true;
            }
        } catch (e) {}

        if (player.isSneaking || isDeepInWater) {
            try {
                const rideable = player.getComponent("minecraft:rideable");
                if (rideable) {
                    const riders = rideable.getRiders();
                    const erythros = riders.filter(r => r.typeId === "both:ara_erythrocephala");
                    
                    if (erythros.length > 0) {
                        rideable.ejectRiders();
                        const viewDir = player.getViewDirection();
                        
                        for (const erythro of erythros) {
                            if (erythro.isValid()) {
                                erythro.teleport({
                                    x: player.location.x - viewDir.x * 1.5,
                                    y: player.location.y,
                                    z: player.location.z - viewDir.z * 1.5
                                });
                            }
                        }
                    }
                }
            } catch (e) {}
        }
    }
}, 1);