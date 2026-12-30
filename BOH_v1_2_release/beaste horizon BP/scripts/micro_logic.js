import { world, system } from "@minecraft/server";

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
            const rideable = player.getComponent("minecraft:rideable");
            if (rideable) {
                const riders = rideable.getRiders();
                const micros = riders.filter(r => r.typeId === "both:microraptor");
                
                if (micros.length > 0) {
                    rideable.ejectRiders();
                    const viewDir = player.getViewDirection();
                    
                    for (const micro of micros) {
                        if (micro.isValid()) {
                            micro.teleport({
                                x: player.location.x - viewDir.x * 1.5,
                                y: player.location.y,
                                z: player.location.z - viewDir.z * 1.5
                            });
                        }
                    }
                }
            }
        }
    }

    const dimensions = ["overworld", "nether", "the_end"];
    for (const dimName of dimensions) {
        try {
            const dimension = world.getDimension(dimName);
            const micros = dimension.getEntities({ type: "both:microraptor" });
            
            for (const micro of micros) {
                if (!micro.isValid()) continue;

                if (micro.hasComponent("minecraft:is_baby") || micro.hasComponent("minecraft:behavior.follow_parent")) {
                    continue;
                }

                const ridingComp = micro.getComponent("minecraft:riding");
                const isRiding = (ridingComp && ridingComp.entityRidingOn !== undefined);
                
                if (!isRiding) {
                    const vel = micro.getVelocity();

                    if (vel.y < -0.01) {

                        let inLiquid = false;
                        try {
                            const loc = micro.location;
                            const blockAt = dimension.getBlock({ x: Math.floor(loc.x), y: Math.floor(loc.y), z: Math.floor(loc.z) });
                            if (blockAt && (blockAt.typeId.includes("water") || blockAt.typeId.includes("lava"))) {
                                inLiquid = true;
                            }
                        } catch(e) {}

                        if (inLiquid) continue;

                        let isMidAir = false;
                        if (micro.isOnGround !== undefined) {
                            isMidAir = !micro.isOnGround;
                        } else {
                            try {
                                const loc = micro.location;
                                const blockBelow = dimension.getBlock({ x: Math.floor(loc.x), y: Math.floor(loc.y - 0.2), z: Math.floor(loc.z) });
                                if (blockBelow) {
                                    const id = blockBelow.typeId;
                                    if (id === "minecraft:air" || id.includes("water") || id.includes("lava") || id.includes("leaves")) {
                                        isMidAir = true;
                                    }
                                }
                            } catch(e) {}
                        }

                        if (isMidAir) {
                            const viewDir = micro.getViewDirection();
                            
                            const currentSpeed = Math.sqrt(vel.x * vel.x + vel.z * vel.z);
                            const maxGlideSpeed = 0.35; 
                            
                            if (currentSpeed < maxGlideSpeed) {
                                micro.applyImpulse({
                                    x: viewDir.x * 0.04,
                                    y: 0,
                                    z: viewDir.z * 0.04
                                });
                            }
                        }
                    }
                }
            }
        } catch (e) {}
    }
}, 1);