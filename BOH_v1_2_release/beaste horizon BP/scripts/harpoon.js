import { world, system } from "@minecraft/server";

world.afterEvents.entityHurt.subscribe((event) => {
    const damageSource = event.damageSource;
    const attacker = damageSource.damagingEntity;

    if (!attacker || attacker.typeId !== "minecraft:player") return;

    const inventoryComponent = attacker.getComponent("inventory");
    const container = inventoryComponent?.container;
    if (!container) return;

    const heldItem = container.getItem(attacker.selectedSlotIndex);

    if (heldItem && heldItem.typeId === "both:sabertooth_harpoon") {
        let isWet = false;

        const blockBelow = attacker.dimension.getBlock(attacker.location);
        const blockAtEyes = attacker.dimension.getBlock({ 
            x: attacker.location.x, 
            y: attacker.location.y + 1, 
            z: attacker.location.z 
        });

        if (
            (blockBelow && blockBelow.typeId.includes("water")) || 
            (blockAtEyes && blockAtEyes.typeId.includes("water")) ||
            attacker.isSwimming
        ) {
            isWet = true;
        }

        try {
            if (attacker.dimension.isRaining) {
                const topBlock = attacker.dimension.getTopmostBlock(
                    { x: Math.floor(attacker.location.x), z: Math.floor(attacker.location.z) }
                );
                if (topBlock && topBlock.y <= attacker.location.y) {
                    isWet = true;
                }
            }
        } catch (e) {}

        if (isWet) {
            const extraDamage = 4.0;
            const currentHealth = event.hurtEntity.getComponent("health");
            
            if (currentHealth) {
                const newHealth = Math.max(0, currentHealth.currentValue - extraDamage);
                currentHealth.setCurrentValue(newHealth);
                attacker.dimension.spawnParticle("both:salmon_curse", event.hurtEntity.location);
            }
        }
    }
});