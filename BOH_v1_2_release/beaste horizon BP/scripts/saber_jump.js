import { world, system, EquipmentSlot } from "@minecraft/server";

const cooldowns = new Map();

system.runInterval(() => {
    const dimensions = ["overworld", "nether", "the_end"];
    const currentTick = system.currentTick;

    for (const dimName of dimensions) {
        let dim;
        try {
            dim = world.getDimension(dimName);
        } catch (e) { continue; }

        const salmonList = dim.getEntities({ type: "both:sabertooth_salmon" });

        for (const entity of salmonList) {
            if (!entity.isValid() || !entity.isInWater) continue;
            
            if (entity.target) continue;

            let isBusy = false;
            const loc = entity.location;

            const nearbyPlayers = dim.getPlayers({ location: loc, maxDistance: 10 });
            for (const player of nearbyPlayers) {
                const equippable = player.getComponent("minecraft:equippable");
                if (equippable) {
                    const mainhand = equippable.getEquipment(EquipmentSlot.Mainhand);
                    const offhand = equippable.getEquipment(EquipmentSlot.Offhand);
                    
                    const isFavoriteItem = (item) => item?.typeId === "minecraft:rotten_flesh" || item?.typeId === "minecraft:bone";
                    
                    if (isFavoriteItem(mainhand) || isFavoriteItem(offhand)) {
                        isBusy = true;
                        break;
                    }
                }
            }

            if (!isBusy) {
                const nearbySalmons = dim.getEntities({ type: "both:sabertooth_salmon", location: loc, maxDistance: 2.5 });
                if (nearbySalmons.length > 1) {
                    isBusy = true;
                }
            }

            if (isBusy) continue;

            const entityId = entity.id;
            const nextAllowedTick = cooldowns.get(entityId) || 0;
            
            if (currentTick < nextAllowedTick) {
                continue; 
            }

            const x = Math.floor(loc.x);
            const y = Math.floor(loc.y);
            const z = Math.floor(loc.z);
            
            const maxSearchDistance = 4; 
            let isNearSurface = false;

            for (let i = 1; i <= maxSearchDistance; i++) {
                try {
                    const blockAbove = dim.getBlock({ x, y: y + i, z });
                    if (blockAbove && blockAbove.typeId === "minecraft:air") {
                        isNearSurface = true;
                        break;
                    }
                } catch (e) {}
            }

            if (isNearSurface) {
                const velocity = entity.getVelocity();
                
                if (velocity.y < 0.3) {
                    const viewDir = entity.getViewDirection();
                    
                    try {
                        entity.applyImpulse({ 
                            x: viewDir.x * 1.15, 
                            y: 1.5, 
                            z: viewDir.z * 1.15 
                        });
                    } catch (e) {}

                    cooldowns.set(entityId, currentTick + 200);
                }
            }
        }
    }
}, 20);