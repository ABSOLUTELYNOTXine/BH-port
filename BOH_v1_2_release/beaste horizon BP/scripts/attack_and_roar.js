import { world, system, EquipmentSlot } from '@minecraft/server';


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

const bleedingEntities = new Map();

function applyBleed(hitEntity, damagingEntity) {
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
}

world.afterEvents.entityHitEntity.subscribe((event) => {
    applyBleed(event.hitEntity, event.damagingEntity);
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