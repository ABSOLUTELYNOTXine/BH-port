import { world, system, EquipmentSlot } from "@minecraft/server";


const nonBleedingTypes = new Set([
    "minecraft:skeleton",
    "minecraft:wither_skeleton",
    "minecraft:stray",
    "minecraft:bogged",
    "minecraft:skeleton_horse",
    "minecraft:iron_golem",
    "minecraft:snow_golem",
    "minecraft:vex",
    "minecraft:allay",
    "minecraft:breeze",
    "minecraft:guardian",
    "minecraft:elder_guardian",
    "minecraft:copper_golem",
    "minecraft:creaking"
]);

function getBloodParticle(typeId) {
    if (typeId.includes("spider") || typeId === "minecraft:creeper" || typeId === "minecraft:slime") {
        return "boh:blood_green"; 
    }
    if (typeId === "minecraft:enderman" || typeId === "minecraft:shulker" || typeId === "minecraft:wither" || typeId === "minecraft:endermite") {
        return "boh:blood_purple";
    }
    if (typeId === "minecraft:magma_cube") {
        return "boh:blood_orange";
    }
    if (typeId === "minecraft:warden") {
        return "boh:blood_blue";
    }
    if (typeId === "minecraft:sulfur_cube") {
        return "boh:blood_yellow";
    }
    return "boh:blood";
}


const activeGliders = new Set();

system.runInterval(() => {
    const dimensions = ["overworld", "nether", "the_end"];
    const glidersThisTick = new Set();
    
    for (const dimId of dimensions) {
        try {
            const dimension = world.getDimension(dimId);
            const raptors = dimension.getEntities({ type: "boh:hutaraptor" });
            
            for (const raptor of raptors) {
                try {
                    const isRaptorValid = (typeof raptor.isValid === "function") ? raptor.isValid() : raptor.isValid;
                    if (!raptor || !isRaptorValid) continue;
                    
                    let isGliding = false;
                    
                    const blockAtRaptor = dimension.getBlock(raptor.location);
                    const isInLiquid = raptor.isInWater || (blockAtRaptor && blockAtRaptor.isLiquid);

                    if (!raptor.isOnGround && !isInLiquid) {
                        const velocity = raptor.getVelocity();
                        if (velocity.y < -0.1) {
                            const rideable = raptor.getComponent("minecraft:rideable");
                            if (rideable) {
                                const riders = rideable.getRiders();
                                const playerRider = riders?.find(r => r.typeId === "minecraft:player");
                                
                                if (playerRider && playerRider.isJumping) {
                                    isGliding = true;
                                    
                                    const viewDir = playerRider.getViewDirection();
                                    const horizontalSpeed = 0.35;
                                    
                                    const glideFallSpeed = -0.22; 
                                    
                                    raptor.clearVelocity();
                                    raptor.applyImpulse({
                                        x: viewDir.x * horizontalSpeed,
                                        y: glideFallSpeed,
                                        z: viewDir.z * horizontalSpeed
                                    });
                                    
                                    const loc = raptor.location;
                                    dimension.spawnParticle("minecraft:snowflake_particle", {
                                        x: loc.x + (Math.random() - 0.5),
                                        y: loc.y + 0.1,
                                        z: loc.z + (Math.random() - 0.5)
                                    });
                                }
                            }
                        }
                    }
                    
                    if (isGliding) {
                        glidersThisTick.add(raptor.id);
                        if (!activeGliders.has(raptor.id)) {
                            raptor.triggerEvent("boh:start_gliding");
                            activeGliders.add(raptor.id);
                        }
                    } else {
                        if (activeGliders.has(raptor.id)) {
                            raptor.triggerEvent("boh:stop_gliding");
                            activeGliders.delete(raptor.id);
                        }
                    }
                } catch (e) {
                }
            }
        } catch (error) {
        }
    }
    
    for (const id of activeGliders) {
        if (!glidersThisTick.has(id)) {
            activeGliders.delete(id);
        }
    }
}, 1);


const bleedingEntities = new Map();

world.afterEvents.entityHitEntity.subscribe((event) => {
    const { damagingEntity, hitEntity } = event;
    if (!damagingEntity || !hitEntity) return;
    
    if (nonBleedingTypes.has(hitEntity.typeId)) return;
    
    let shouldBleed = false;
    
    if (damagingEntity.typeId === "boh:hutaraptor") {
        shouldBleed = true;
    }
    
    if (damagingEntity.typeId === "minecraft:player") {
        const equippable = damagingEntity.getComponent("minecraft:equippable");
        if (equippable) {
            const mainHand = equippable.getEquipment(EquipmentSlot.Mainhand);
            if (mainHand && mainHand.typeId === "boh:hutaraptor_dagger") {
                shouldBleed = true;
            }
        }
    }
    
    if (shouldBleed) {
        bleedingEntities.set(hitEntity.id, {
            entity: hitEntity,
            ticksLeft: 100
        });
        
        try {
            const loc = hitEntity.location;
            const dimension = hitEntity.dimension;
            const bloodParticle = getBloodParticle(hitEntity.typeId);
            
            for (let i = 0; i < 3; i++) {
                dimension.spawnParticle(bloodParticle, {
                    x: loc.x + (Math.random() - 0.5) * 0.3,
                    y: loc.y + 0.5 + (Math.random() - 0.5) * 0.3,
                    z: loc.z + (Math.random() - 0.5) * 0.3
                });
            }
        } catch (e) {
        }
    }
});

system.runInterval(() => {
    for (const [id, data] of bleedingEntities.entries()) {
        const { entity, ticksLeft } = data;
        
        try {
            const isEntityValid = (typeof entity.isValid === "function") ? entity.isValid() : entity.isValid;
            if (!entity || !isEntityValid) {
                bleedingEntities.delete(id);
                continue;
            }
            
            if (ticksLeft % 20 === 0) {
                entity.applyDamage(1);
                
                const loc = entity.location;
                const dimension = entity.dimension;
                const bloodParticle = getBloodParticle(entity.typeId);
                
                dimension.spawnParticle(bloodParticle, {
                    x: loc.x + (Math.random() - 0.5) * 0.4,
                    y: loc.y + 0.5 + (Math.random() - 0.5) * 0.4,
                    z: loc.z + (Math.random() - 0.5) * 0.4
                });
            }
            
            data.ticksLeft--;
            
            if (data.ticksLeft <= 0) {
                bleedingEntities.delete(id);
            }
        } catch (error) {
            bleedingEntities.delete(id);
        }
    }
}, 1);