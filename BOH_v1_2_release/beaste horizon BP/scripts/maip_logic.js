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
        return "both:blood_green"; 
    }
    if (typeId === "minecraft:enderman" || typeId === "minecraft:shulker" || typeId === "minecraft:wither" || typeId === "minecraft:endermite") {
        return "both:blood_purple";
    }
    if (typeId === "minecraft:magma_cube") {
        return "both:blood_orange";
    }
    if (typeId === "minecraft:warden" || typeId === "both:horseshoe_crab") {
        return "both:blood_blue";
    }
    if (typeId === "minecraft:sulfur_cube") {
        return "both:blood_yellow";
    }
    return "both:blood";
}

system.runInterval(() => {
    const dimensions = ["overworld", "nether", "the_end"];
    
    for (const dimId of dimensions) {
        try {
            const dimension = world.getDimension(dimId);
            const raptors = dimension.getEntities({ type: "both:maip" });
            
            for (const raptor of raptors) {
                try {
                    const isRaptorValid = (typeof raptor.isValid === "function") ? raptor.isValid() : raptor.isValid;
                    if (!raptor || !isRaptorValid) continue;
                    
                    const isTamed = raptor.getComponent("minecraft:is_tamed");
                    const isBaby = raptor.getComponent("minecraft:is_baby");
                    const healthComp = raptor.getComponent("minecraft:health");
                    
                    if (healthComp && !isTamed && !isBaby) {
                        if (healthComp.currentValue <= 30) {
                            if (!raptor.hasTag("knocked_out")) {
                                raptor.addTag("knocked_out");
                                raptor.triggerEvent("both:knockout");
                            }
                        }
                    }

                } catch (e) {}
            }
        } catch (error) {}
    }
}, 5); 

const bleedingEntities = new Map();

world.afterEvents.entityHitEntity.subscribe((event) => {
    const { damagingEntity, hitEntity } = event;
    if (!damagingEntity || !hitEntity) return;
    
    if (nonBleedingTypes.has(hitEntity.typeId)) return;
    
    let shouldBleed = false;
    
    if (damagingEntity.typeId === "both:maip") {
        shouldBleed = true;
    }
    
    if (damagingEntity.typeId === "minecraft:player") {
        const equippable = damagingEntity.getComponent("minecraft:equippable");
        if (equippable) {
            const mainHand = equippable.getEquipment(EquipmentSlot.Mainhand);
            if (mainHand && mainHand.typeId === "both:clawed_glove") {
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
        } catch (e) {}
    }
});

system.runInterval(() => {
    for (const [id, data] of bleedingEntities.entries()) {
        const { entity, ticksLeft } = data;
        
        try {
            const isEntityValid = (typeof entity.isValid === "function") ? entity.isValid() : entity.isValid;
            const health = entity.getComponent("minecraft:health");

            if (!entity || !isEntityValid || (health && health.currentValue <= 0)) {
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

// Enfriamiento del rugido: 10 s
const roarSince = new Map();
system.runInterval(() => {
    for (const id of ["overworld", "nether", "the_end"]) {
        try {
            for (const maip of world.getDimension(id).getEntities({ type: "both:maip" })) {
                if (!maip.getProperty("both:roar_cd")) { roarSince.delete(maip.id); continue; }
                const since = roarSince.get(maip.id);
                if (since === undefined) roarSince.set(maip.id, system.currentTick);
                else if (system.currentTick - since >= 180) maip.setProperty("both:roar_cd", false);
            }
        } catch { }
    }
}, 20);
