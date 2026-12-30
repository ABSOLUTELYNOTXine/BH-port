import { world, system, ItemStack } from "@minecraft/server";

world.afterEvents.playerInteractWithEntity.subscribe((event) => {
    const player = event.player;
    const target = event.target;

    if (target.typeId !== "boh:slovenicus") return;

    const equippable = player.getComponent("minecraft:equippable");
    if (!equippable) return;

    const heldItem = equippable.getEquipment("Mainhand");
    if (!heldItem) return;

    if (heldItem.typeId === "minecraft:potion") {
        const potionComponent = heldItem.getComponent("minecraft:potion");
        if (potionComponent) {
            const effectId = potionComponent.potionEffectType?.id;
            const isWaterBottle = (effectId === undefined || effectId === "water" || effectId === "minecraft:water");
            if (!isWaterBottle) return;
        }

        player.dimension.playSound("bucket.fill_fish", target.location);

        const variantComp = target.getComponent("minecraft:variant");
        const variant = variantComp ? variantComp.value : 0;

        const healthComp = target.getComponent("minecraft:health");
        const health = healthComp ? healthComp.currentValue : 6;

        const isBaby = target.getComponent("minecraft:is_baby") !== undefined;

        target.remove();

        const frask = new ItemStack("boh:slovenicus_frask", 1);
        frask.setDynamicProperty("boh:variant", variant);
        frask.setDynamicProperty("boh:health", health);
        frask.setDynamicProperty("boh:is_baby", isBaby);

        const inventory = player.getComponent("minecraft:inventory");
        if (inventory) {
            const container = inventory.container;
            if (heldItem.amount > 1) {
                heldItem.amount -= 1;
                equippable.setEquipment("Mainhand", heldItem);
                container.addItem(frask);
            } else {
                equippable.setEquipment("Mainhand", frask);
            }
        }
    }
});


const SlovenicusFraskComponent = {
    onUseOn(event) {
        const player = event.source;
        const block = event.block;
        const blockFace = event.blockFace;
        const itemStack = event.itemStack;

        const variant = itemStack.getDynamicProperty("boh:variant") ?? 0;
        const health = itemStack.getDynamicProperty("boh:health") ?? 6;
        const isBaby = itemStack.getDynamicProperty("boh:is_baby") ?? false;

        let spawnLoc = { x: block.x + 0.5, y: block.y + 1.1, z: block.z + 0.5 };
        if (blockFace === "Down") {
            spawnLoc.y = block.y - 0.9;
        }

        const slovenicus = player.dimension.spawnEntity("boh:slovenicus", spawnLoc);

        const healthComp = slovenicus.getComponent("minecraft:health");
        if (healthComp) {
            healthComp.setCurrentValue(health);
        }

        if (isBaby) {
            slovenicus.triggerEvent("boh:set_baby");
        } else {
            slovenicus.triggerEvent("boh:set_adult");
        }

        slovenicus.triggerEvent(`boh:set_variant_${variant}`);

        player.dimension.playSound("bucket.empty_fish", spawnLoc);

        const emptyBottle = new ItemStack("minecraft:potion", 1);
        const equippable = player.getComponent("minecraft:equippable");
        if (equippable) {
            const mainHand = equippable.getEquipment("Mainhand");
            if (mainHand && mainHand.typeId === "boh:slovenicus_frask") {
                if (mainHand.amount > 1) {
                    mainHand.amount -= 1;
                    equippable.setEquipment("Mainhand", mainHand);
                    
                    const inventory = player.getComponent("minecraft:inventory");
                    if (inventory) {
                        inventory.container.addItem(emptyBottle);
                    }
                } else {
                    equippable.setEquipment("Mainhand", emptyBottle);
                }
            }
        }
    }
};

world.beforeEvents.worldInitialize.subscribe((event) => {
    event.itemComponentRegistry.registerCustomComponent("boh:slovenicus_frask_comp", SlovenicusFraskComponent);
});