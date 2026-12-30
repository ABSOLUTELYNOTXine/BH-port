import { world, system, ItemStack } from "@minecraft/server";

const CONFIGURACION_MOBS = {
    "boh:dunkleosteus": {
        bucketItemId: "boh:dunkleosteus_bucket",
        onlyBaby: true,
        placesWater: true,
        spawnEventBaby: "boh:set_baby",
        spawnEventAdult: "boh:set_adult" 
    },
    "boh:diplocaulus": {
        bucketItemId: "boh:diplocaulus_bucket",
        onlyBaby: false,
        placesWater: true,
        spawnEventBaby: "boh:set_baby",
        spawnEventAdult: "boh:set_adult"
    },
    "boh:sacabambaspis": {
        bucketItemId: "boh:sacabambaspis_bucket",
        onlyBaby: false,
        placesWater: true
    },
    "boh:palaeoniscum": {
        bucketItemId: "boh:palaeoniscum_bucket",
        onlyBaby: false,
        placesWater: true,
        spawnEventBaby: "boh:set_baby",
        spawnEventAdult: "boh:set_adult"
    }
};

const BALDE_AGUA = "minecraft:water_bucket";
const BALDE_VACIO = "minecraft:bucket";

const PROPIEDAD_DATOS = "boh:stored_entity_data";
const PROPIEDAD_USADO = "boh:bucket_used";

const BLOQUES_REEMPLAZABLES = new Set([
    "minecraft:air", "minecraft:water", "minecraft:flowing_water", "minecraft:lava", "minecraft:flowing_lava",
    "minecraft:poppy", "minecraft:dandelion", "minecraft:blue_orchid", "minecraft:allium", "minecraft:azure_bluet",
    "minecraft:red_tulip", "minecraft:orange_tulip", "minecraft:white_tulip", "minecraft:pink_tulip", "minecraft:oxeye_daisy",
    "minecraft:cornflower", "minecraft:lily_of_the_valley", "minecraft:wither_rose", "minecraft:sunflower", "minecraft:lilac",
    "minecraft:rose_bush", "minecraft:peony", "minecraft:spore_blossom", "minecraft:pink_petals", "minecraft:short_grass",
    "minecraft:tall_grass", "minecraft:fern", "minecraft:large_fern", "minecraft:deadbush", "minecraft:hanging_roots",
    "minecraft:glow_lichen", "minecraft:moss_carpet", "minecraft:snow_layer", "minecraft:wheat", "minecraft:carrots",
    "minecraft:potatoes", "minecraft:beetroots", "minecraft:nether_wart", "minecraft:sweet_berry_bush", "minecraft:pitcher_crop",
    "minecraft:torchflower_crop", "minecraft:vine", "minecraft:cave_vines", "minecraft:cave_vines_body_with_berries",
    "minecraft:cave_vines_head_with_berries", "minecraft:weeping_vines", "minecraft:weeping_vines_plant", "minecraft:twisting_vines",
    "minecraft:twisting_vines_plant", "minecraft:brown_mushroom", "minecraft:red_mushroom", "minecraft:crimson_fungus",
    "minecraft:warped_fungus", "minecraft:oak_sapling", "minecraft:spruce_sapling", "minecraft:birch_sapling", "minecraft:jungle_sapling",
    "minecraft:acacia_sapling", "minecraft:dark_oak_sapling", "minecraft:cherry_sapling", "minecraft:pale_oak_sapling",
    "minecraft:bamboo_sapling", "minecraft:waterlily", "minecraft:seagrass", "minecraft:cocoa", "minecraft:chorus_flower",
    "minecraft:reeds", "minecraft:resin_clump", "minecraft:azalea", "minecraft:flowering_azalea", "minecraft:fire",
    "minecraft:soul_fire", "minecraft:web", "minecraft:structure_void", "minecraft:light_block", "minecraft:trip_wire",
    "minecraft:tripwire_hook", "minecraft:lever", "minecraft:button", "minecraft:rail", "minecraft:detector_rail",
    "minecraft:powered_rail", "minecraft:activator_rail"
]);

const BLOQUES_WATERLOGEABLES = new Set([
    "minecraft:trip_wire", "minecraft:web", "minecraft:glow_lichen", "minecraft:hanging_roots", "minecraft:pink_petals",
    "minecraft:seagrass", "minecraft:structure_void", "minecraft:light_block", "minecraft:lever", "minecraft:button",
    "minecraft:rail", "minecraft:detector_rail", "minecraft:powered_rail", "minecraft:activator_rail"
]);

const BLOQUES_NO_PICABLES = new Set([
    "minecraft:air", "minecraft:water", "minecraft:flowing_water", "minecraft:lava", "minecraft:flowing_lava",
    "minecraft:fire", "minecraft:soul_fire", "minecraft:structure_void", "minecraft:light_block"
]);


function calcularPosicionDestino(basePos, blockFace, esAguaBase) {
    const OFFSETS = {
        Up: { x: 0, y: 1, z: 0 },
        Down: { x: 0, y: -1, z: 0 },
        North: { x: 0, y: 0, z: -1 },
        South: { x: 0, y: 0, z: 1 },
        West: { x: -1, y: 0, z: 0 },
        East: { x: 1, y: 0, z: 0 }
    };

    if (esAguaBase) return basePos;

    const offset = OFFSETS[blockFace];
    if (!offset) return null;

    return {
        x: basePos.x + offset.x,
        y: basePos.y + offset.y,
        z: basePos.z + offset.z
    };
}

function rellenarConAgua(dimension, pos, bloque) {
    if (BLOQUES_WATERLOGEABLES.has(bloque.typeId)) {
        bloque.setWaterlogged(true);
    } else if (
        BLOQUES_NO_PICABLES.has(bloque.typeId) ||
        bloque.typeId === "minecraft:water" ||
        bloque.typeId === "minecraft:flowing_water"
    ) {
        bloque.setType("minecraft:flowing_water");
    } else {
        dimension.runCommandAsync(
            `setblock ${pos.x} ${pos.y} ${pos.z} flowing_water destroy`
        );
    }
}

function obtenerDatos(item) {
    try {
        const datosStr = item.getDynamicProperty(PROPIEDAD_DATOS);
        return datosStr ? JSON.parse(datosStr) : null;
    } catch {
        return null;
    }
}

world.afterEvents.playerInteractWithEntity.subscribe((e) => {
    const { player, target, itemStack } = e;

    if (!player || !target || !itemStack) return;
    if (itemStack.typeId !== BALDE_AGUA) return;

    const mobConfig = CONFIGURACION_MOBS[target.typeId];
    if (!mobConfig) return;

    const isBaby = target.getComponent("minecraft:is_baby") !== undefined || target.getComponent("minecraft:ageable") !== undefined;

    if (mobConfig.onlyBaby && !isBaby) return;

    const vida = target.getComponent("minecraft:health")?.currentValue ?? 30;
    const variantComp = target.getComponent("minecraft:variant");
    const variant = variantComp ? variantComp.value : 0;

    const tameable = target.getComponent("minecraft:tameable");
    const isTamed = tameable?.isTamed ?? false;
    let ownerId = null;
    let ownerName = null;
    
    if (isTamed && tameable.tamedToPlayer) {
        ownerId = tameable.tamedToPlayer.id;
        ownerName = tameable.tamedToPlayer.name;
    }

    const datos = {
        entityType: target.typeId,
        nameTag: target.nameTag ?? "",
        health: vida,
        variant: variant,
        isBaby: isBaby,
        isTamed: isTamed,
        ownerId: ownerId,
        ownerName: ownerName
    };

    const bucket = new ItemStack(mobConfig.bucketItemId, 1);
    bucket.setDynamicProperty(PROPIEDAD_DATOS, JSON.stringify(datos));

    player.getComponent("minecraft:inventory").container
        .setItem(player.selectedSlotIndex, bucket);

    player.dimension.playSound("bucket.fill_water", target.location);
    target.remove();
});

world.beforeEvents.itemUse.subscribe((e) => {
    if (e.itemStack?.getDynamicProperty(PROPIEDAD_USADO)) {
        e.cancel = true;
    }
});

const BucketComponent = {
    onUseOn(ev) {
        const player = ev.source; 
        const item = ev.itemStack;
        const bloqueBase = ev.block;

        if (!player || !item || !bloqueBase) return;
        if (item.getDynamicProperty(PROPIEDAD_USADO)) return;

        let datos = obtenerDatos(item);
        let mobId = null;
        
        if (!datos) {
            mobId = Object.keys(CONFIGURACION_MOBS).find(
                key => CONFIGURACION_MOBS[key].bucketItemId === item.typeId
            );
            if (!mobId) return;

            const config = CONFIGURACION_MOBS[mobId];
            datos = {
                entityType: mobId,
                health: 30,
                variant: 0,
                isBaby: config.onlyBaby,
                isTamed: false,
                ownerId: null,
                ownerName: null,
                nameTag: ""
            };
        } else {
            mobId = datos.entityType;
        }

        const config = CONFIGURACION_MOBS[mobId];
        if (!config) return;

        const dimension = player.dimension;
        const placesWater = config.placesWater ?? true;

        const esAguaBase =
            bloqueBase.typeId === "minecraft:water" ||
            bloqueBase.typeId === "minecraft:flowing_water";

        const pos = calcularPosicionDestino(bloqueBase.location, ev.blockFace, esAguaBase);
        if (!pos) return;

        const bloqueDestino = dimension.getBlock(pos);
        
        if (!bloqueDestino || (placesWater && !BLOQUES_REEMPLAZABLES.has(bloqueDestino.typeId))) return;

        item.setDynamicProperty(PROPIEDAD_USADO, true);

        if (player.getGameMode() !== "Creative") {
            player.getComponent("minecraft:inventory").container
                .setItem(player.selectedSlotIndex, new ItemStack(BALDE_VACIO, 1));
        }

        if (placesWater) {
            rellenarConAgua(dimension, pos, bloqueDestino);
        }

        const spawnLoc = { x: pos.x + 0.5, y: pos.y + 0.1, z: pos.z + 0.5 };

        const entidad = dimension.spawnEntity(
            datos.entityType,
            spawnLoc
        );

        if (entidad) {
            system.run(() => {
                if (!entidad.isValid()) return;

                if (datos.nameTag) entidad.nameTag = datos.nameTag;

                const healthComponent = entidad.getComponent("minecraft:health");
                if (healthComponent) {
                    healthComponent.setCurrentValue(datos.health);
                }

                entidad.triggerEvent(`boh:set_variant_${datos.variant}`);

                if (datos.isBaby) {
                    if (config.spawnEventBaby) entidad.triggerEvent(config.spawnEventBaby);
                } else {
                    if (config.spawnEventAdult) entidad.triggerEvent(config.spawnEventAdult);
                }

                if (datos.isTamed) {
                    entidad.triggerEvent("on_tame");
                    const tameable = entidad.getComponent("minecraft:tameable");
                    if (tameable) {
                        let owner = undefined;
                        if (datos.ownerId) {
                            owner = world.getPlayers().find(p => p.id === datos.ownerId);
                        }
                        if (!owner && datos.ownerName) {
                            owner = world.getPlayers().find(p => p.name === datos.ownerName);
                        }
                        if (!owner) {
                            owner = player;
                        }
                        tameable.tame(owner);
                    }
                }
            });
        }

        if (placesWater) {
            player.dimension.playSound("bucket.empty_water", spawnLoc);
        }
    }
};

world.beforeEvents.worldInitialize.subscribe((event) => {
    event.itemComponentRegistry.registerCustomComponent("boh:bucket_comp", BucketComponent);
});