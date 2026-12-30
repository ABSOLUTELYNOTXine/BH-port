import { world } from "@minecraft/server";

world.afterEvents.entityHitEntity.subscribe(({ damagingEntity: player, hitEntity }) => {
    if (player.typeId != "minecraft:player") return;

    const heldItem = player.getComponent("equippable")?.getEquipment("Mainhand");
    if (heldItem?.typeId == "boh:lambeosaurus_axe") hitEntity?.runCommand("function axe_hit");


})