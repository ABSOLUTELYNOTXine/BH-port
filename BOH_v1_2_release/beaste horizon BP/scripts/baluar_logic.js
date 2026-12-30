import { world, ItemStack, system } from "@minecraft/server";

const glidingBaluars = new Set();
const inspectingBaluars = new Map();
const chestCooldowns = new Map();
const baluarThiefState = new Map();
const eatTimers = new Map();

const baluarHeldItemsMemory = new Map();

function isItemEdible(typeId) {
    const foodKeywords = ["berry", "berries", "apple", "bread", "beef", "porkchop", "mutton", "chicken", "rabbit", "potato", "carrot", "melon", "cookie", "pie", "stew", "soup", "cod", "salmon", "tropical_fish"];
    return foodKeywords.some(keyword => typeId.includes(keyword));
}

function encontrarCamino(dimension, inicio, fin) {
    const cola = [{ pos: inicio, path: [] }];
    const visitados = new Set();
    visitados.add(`${inicio.x},${inicio.y},${inicio.z}`);

    let iteraciones = 0;
    const maxIteraciones = 300;

    const esPasable = (block) => {
        if (!block) return false;
        try {
            const id = block.typeId;
            if (id === "minecraft:air" || id.includes("water") || id.includes("lava") || id.includes("light")) return true;
            if (id.includes("grass_block") || id.includes("grass_path") || id.includes("dirt_with_roots")) return false;

            const pasables = [
                "grass", "fern", "flower", "button", "lever", "sign", "torch", "sapling",
                "carpet", "plate", "rail", "vine", "snow_layer", "sugar_cane", "web",
                "mushroom", "crop", "wheat", "potatoes", "carrots", "beetroot", "kelp", "string"
            ];
            return pasables.some(p => id.includes(p));
        } catch (e) { return false; }
    };

    const esSolido = (block) => {
        if (!block) return false;
        return !esPasable(block);
    };

    while (cola.length > 0 && iteraciones < maxIteraciones) {
        iteraciones++;
        const { pos, path } = cola.shift();

        if (Math.abs(pos.x - fin.x) <= 1 && Math.abs(pos.z - fin.z) <= 1 && Math.abs(pos.y - fin.y) <= 1) {
            return [...path, pos];
        }

        const direcciones = [{ x: 1, z: 0 }, { x: -1, z: 0 }, { x: 0, z: 1 }, { x: 0, z: -1 }];

        for (const dir of direcciones) {
            let nx = pos.x + dir.x;
            let nz = pos.z + dir.z;
            let ny = pos.y;

            if (Math.abs(nx - inicio.x) > 10 || Math.abs(nz - inicio.z) > 10 || Math.abs(ny - inicio.y) > 6) continue;

            try {
                const bPatas = dimension.getBlock({ x: nx, y: ny, z: nz });
                const bCabeza = dimension.getBlock({ x: nx, y: ny + 1, z: nz });
                let esValido = false;

                if (esPasable(bPatas) && esPasable(bCabeza)) {
                    const bSuelo = dimension.getBlock({ x: nx, y: ny - 1, z: nz });
                    if (esSolido(bSuelo)) {
                        esValido = true;
                    } else {
                        let encontroPiso = false;
                        for (let caida = 1; caida <= 3; caida++) {
                            const bVerificarSuelo = dimension.getBlock({ x: nx, y: ny - 1 - caida, z: nz });
                            if (esSolido(bVerificarSuelo)) {
                                ny = ny - caida;
                                encontroPiso = true;
                                break;
                            }
                        }
                        if (encontroPiso) esValido = true;
                    }
                }
                else if (esSolido(bPatas) && esPasable(bCabeza)) {
                    const bTechoArriba = dimension.getBlock({ x: nx, y: ny + 2, z: nz });
                    const bCabezaActual = dimension.getBlock({ x: pos.x, y: pos.y + 1, z: pos.z });

                    if (esPasable(bTechoArriba) && esPasable(bCabezaActual)) {
                        ny = ny + 1;
                        esValido = true;
                    }
                }

                if (esValido) {
                    const clave = `${nx},${ny},${nz}`;
                    if (!visitados.has(clave)) {
                        visitados.add(clave);
                        cola.push({ pos: { x: nx, y: ny, z: nz }, path: [...path, pos] });
                    }
                }
            } catch (e) { }
        }
    }
    return null;
}

world.afterEvents.entityDie.subscribe((event) => {
    const deadEntity = event.deadEntity;
    if (deadEntity && deadEntity.typeId === "boh:baluar") {
        try {
            const rememberedItem = baluarHeldItemsMemory.get(deadEntity.id);
            if (rememberedItem) {
                deadEntity.dimension.spawnItem(rememberedItem, deadEntity.location);
                baluarHeldItemsMemory.delete(deadEntity.id);
            }
        } catch (e) { }
    }
});

system.runInterval(() => {
    const activeGliders = new Set();
    const checkedBaluarIds = new Set();

    for (const player of world.getAllPlayers()) {
        const dimension = player.dimension;
        const baluars = dimension.getEntities({ type: "boh:baluar" });

        if (player.isSneaking || player.isInWater) {
            const rideable = player.getComponent("minecraft:rideable");
            if (rideable) {
                const riders = rideable.getRiders();
                const baluarsOnShoulder = riders.filter(r => r.typeId === "boh:baluar");
                if (baluarsOnShoulder.length > 0) {
                    rideable.ejectRiders();
                    const viewDir = player.getViewDirection();
                    for (const baluar of baluarsOnShoulder) {
                        if (baluar.isValid()) {
                            baluar.teleport({
                                x: player.location.x - viewDir.x * 2.0,
                                y: player.location.y,
                                z: player.location.z - viewDir.z * 2.0
                            });
                        }
                    }
                }
            }
        }

        for (const baluar of baluars) {
            if (!baluar.isValid() || checkedBaluarIds.has(baluar.id)) continue;
            checkedBaluarIds.add(baluar.id);

            const ridingComp = baluar.getComponent("minecraft:riding");
            const isRiding = (ridingComp && ridingComp.entityRidingOn !== undefined);

            if (isRiding) {
                const parent = ridingComp.entityRidingOn;
                if (parent.typeId === "minecraft:player") {
                    const velocity = parent.getVelocity();
                    if (velocity.y < -0.2) {
                        parent.addEffect("slow_falling", 10, { showParticles: false });
                        activeGliders.add(baluar.id);
                        if (!glidingBaluars.has(baluar.id)) {
                            baluar.triggerEvent("boh:start_glide");
                            glidingBaluars.add(baluar.id);
                        }
                    }
                }
            }

            if (glidingBaluars.has(baluar.id) && !activeGliders.has(baluar.id)) {
                baluar.triggerEvent("boh:stop_glide");
                glidingBaluars.delete(baluar.id);
            }

            const thiefState = baluarThiefState.get(baluar.id);
            if (thiefState && thiefState.path && thiefState.path.length > 0 && !inspectingBaluars.has(baluar.id)) {
                const siguienteNodo = thiefState.path[0];
                const tX = siguienteNodo.x + 0.5;
                const tY = siguienteNodo.y;
                const tZ = siguienteNodo.z + 0.5;

                const dX = tX - baluar.location.x;
                const dZ = tZ - baluar.location.z;
                const dY = tY - baluar.location.y;
                const distXZ = Math.sqrt(dX * dX + dZ * dZ);

                if (distXZ < 0.35 && Math.abs(dY) < 0.8) {
                    thiefState.path.shift();
                } else {
                    const velocidad = 0.13;
                    let nextX = baluar.location.x + (distXZ > 0 ? (dX / distXZ) * Math.min(velocidad, distXZ) : 0);
                    let nextZ = baluar.location.z + (distXZ > 0 ? (dZ / distXZ) * Math.min(velocidad, distXZ) : 0);

                    let nextY = baluar.location.y;
                    if (dY > 0) nextY += 0.22;
                    else if (dY < 0) nextY -= 0.22;

                    if (Math.abs(nextY - tY) < 0.2) nextY = tY;

                    try {
                        baluar.teleport(
                            { x: nextX, y: nextY, z: nextZ },
                            { facingLocation: { x: tX, y: tY + 0.5, z: tZ } }
                        );
                    } catch (e) { }
                }

                if (!thiefState.lastLoc) {
                    thiefState.lastLoc = { x: baluar.location.x, y: baluar.location.y, z: baluar.location.z };
                } else {
                    const distMovida = Math.sqrt((baluar.location.x - thiefState.lastLoc.x) ** 2 + (baluar.location.z - thiefState.lastLoc.z) ** 2);
                    if (distMovida < 0.02) {
                        thiefState.stuckTicks = (thiefState.stuckTicks || 0) + 1;
                    } else {
                        thiefState.stuckTicks = 0;
                    }
                    thiefState.lastLoc = { x: baluar.location.x, y: baluar.location.y, z: baluar.location.z };
                }

                if (thiefState.stuckTicks > 30) {
                    thiefState.lastChestPos = thiefState.targetChestPos;
                    thiefState.ignoreUntil = Date.now() + 10000;
                    thiefState.targetChestPos = null;
                    thiefState.path = [];
                    thiefState.stuckTicks = 0;
                }
            }
        }
    }

    for (const id of [...glidingBaluars]) {
        if (!activeGliders.has(id)) {
            glidingBaluars.delete(id);
        }
    }
}, 1);

system.runInterval(() => {
    const checkedBaluarIds = new Set();

    for (const player of world.getAllPlayers()) {
        const dimension = player.dimension;
        const baluars = dimension.getEntities({ type: "boh:baluar" });

        for (const baluar of baluars) {
            if (!baluar.isValid() || checkedBaluarIds.has(baluar.id)) continue;
            checkedBaluarIds.add(baluar.id);

            const equippable = baluar.getComponent("minecraft:equippable");
            const heldItem = equippable?.getEquipment("Mainhand");

            if (heldItem) {
                baluarHeldItemsMemory.set(baluar.id, heldItem);
            } else {
                baluarHeldItemsMemory.delete(baluar.id);
            }

            if (heldItem) {
                if (!eatTimers.has(baluar.id)) {
                    eatTimers.set(baluar.id, Date.now() + 15000);
                }

                const timerData = eatTimers.get(baluar.id);
                if (Date.now() > timerData) {
                    baluar.triggerEvent("boh:stop_fleeing");
                    
                    if (isItemEdible(heldItem.typeId)) {
                        baluar.triggerEvent("boh:on_robbed_item");
                        if (equippable) equippable.setEquipment("Mainhand", undefined);
                    }
                    eatTimers.delete(baluar.id);
                }
                continue; 
            } else {
                eatTimers.delete(baluar.id);
            }

            if (!baluarThiefState.has(baluar.id)) {
                baluarThiefState.set(baluar.id, { attempts: 0, lastChestPos: null, ignoreUntil: 0, targetChestPos: null, nextSearchTime: 0, path: [], stuckTicks: 0, lastLoc: null });
            }
            const thiefState = baluarThiefState.get(baluar.id);
            const isOnCooldown = chestCooldowns.has(baluar.id) && Date.now() < chestCooldowns.get(baluar.id);

            const ridingComp = baluar.getComponent("minecraft:riding");
            const isRiding = (ridingComp && ridingComp.entityRidingOn !== undefined);
            const isTamed = baluar.getComponent("minecraft:is_tamed") !== undefined;

            if (isTamed || isRiding) {
                thiefState.targetChestPos = null;
                thiefState.path = [];
                continue; 
            }

            if (inspectingBaluars.has(baluar.id)) {
                const inspection = inspectingBaluars.get(baluar.id);
                const targetChest = dimension.getBlock(inspection.chestPos);

                if (!targetChest || (targetChest.typeId !== "minecraft:chest" && targetChest.typeId !== "minecraft:trapped_chest")) {
                    inspectingBaluars.delete(baluar.id);
                    continue;
                }

                try {
                    const chestCenter = { x: inspection.chestPos.x + 0.5, y: inspection.chestPos.y + 0.5, z: inspection.chestPos.z + 0.5 };
                    baluar.addEffect("slowness", 10, { amplifier: 255, showParticles: false });
                    baluar.teleport(inspection.freezeLoc, { facingLocation: chestCenter });
                } catch (e) { }

                if (Date.now() < inspection.executeTime) continue;

                const inventoryComponent = targetChest.getComponent("inventory");
                let stoleItem = null;

                if (inventoryComponent && inventoryComponent.container) {
                    const container = inventoryComponent.container;
                    const filledSlots = [];

                    for (let i = 0; i < container.size; i++) {
                        const item = container.getItem(i);
                        if (item && item.amount > 0) {
                            filledSlots.push(i);
                        }
                    }

                    if (filledSlots.length > 0) {
                        const randomSlot = filledSlots[Math.floor(Math.random() * filledSlots.length)];
                        const item = container.getItem(randomSlot);
                        
                        stoleItem = new ItemStack(item.typeId, 1);
                        if (item.amount === 1) {
                            container.setItem(randomSlot, undefined);
                        } else {
                            item.amount -= 1;
                            container.setItem(randomSlot, item);
                        }
                    }

                    thiefState.lastChestPos = inspection.chestPos;
                    thiefState.ignoreUntil = Date.now() + 30000;
                    thiefState.targetChestPos = null;
                    thiefState.path = [];
                    thiefState.stuckTicks = 0;

                    if (stoleItem && equippable) {
                        equippable.setEquipment("Mainhand", stoleItem);
                        baluar.triggerEvent("boh:start_fleeing");
                        chestCooldowns.set(baluar.id, Date.now() + 15000);
                        baluarHeldItemsMemory.set(baluar.id, stoleItem);
                    }
                    dimension.playSound("random.chestclosed", targetChest.location);
                }
                inspectingBaluars.delete(baluar.id);
                continue;
            }

            if (!isOnCooldown) {
                if (!thiefState.targetChestPos && Date.now() > thiefState.nextSearchTime) {
                    thiefState.nextSearchTime = Date.now() + 2000;

                    const searchRadiusH = 6;
                    const searchRadiusV = 3;
                    let nearestChestPos = null;
                    let shortestDistance = Infinity;

                    for (let x = -searchRadiusH; x <= searchRadiusH; x++) {
                        for (let z = -searchRadiusH; z <= searchRadiusH; z++) {
                            for (let y = -searchRadiusV; y <= searchRadiusV; y++) {
                                const checkPos = { 
                                    x: Math.floor(baluar.location.x) + x, 
                                    y: Math.floor(baluar.location.y) + y, 
                                    z: Math.floor(baluar.location.z) + z 
                                };

                                if (thiefState.lastChestPos && Date.now() < thiefState.ignoreUntil) {
                                    const lcp = thiefState.lastChestPos;
                                    if (checkPos.x === lcp.x && checkPos.y === lcp.y && checkPos.z === lcp.z) continue;
                                }

                                try {
                                    const block = dimension.getBlock(checkPos);
                                    if (block && (block.typeId === "minecraft:chest" || block.typeId === "minecraft:trapped_chest")) {
                                        const dist = Math.sqrt(x * x + y * y + z * z);
                                        if (dist < shortestDistance) {
                                            shortestDistance = dist;
                                            nearestChestPos = checkPos;
                                        }
                                    }
                                } catch(err){}
                            }
                        }
                    }

                    if (nearestChestPos) {
                        thiefState.targetChestPos = nearestChestPos;
                        const caminoCalculado = encontrarCamino(
                            dimension, 
                            { x: Math.floor(baluar.location.x), y: Math.floor(baluar.location.y), z: Math.floor(baluar.location.z) }, 
                            nearestChestPos
                        );

                        if (caminoCalculado && caminoCalculado.length > 0) {
                            thiefState.path = caminoCalculado;
                            thiefState.stuckTicks = 0;
                        } else {
                            thiefState.lastChestPos = nearestChestPos;
                            thiefState.ignoreUntil = Date.now() + 10000;
                            thiefState.targetChestPos = null;
                            thiefState.path = [];
                        }
                    }
                }

                const posicionesCofre = [
                    { x: Math.floor(baluar.location.x), y: Math.floor(baluar.location.y - 0.2), z: Math.floor(baluar.location.z) },
                    { x: Math.floor(baluar.location.x) + 1, y: Math.floor(baluar.location.y), z: Math.floor(baluar.location.z) },
                    { x: Math.floor(baluar.location.x) - 1, y: Math.floor(baluar.location.y), z: Math.floor(baluar.location.z) },
                    { x: Math.floor(baluar.location.x), y: Math.floor(baluar.location.y), z: Math.floor(baluar.location.z) + 1 },
                    { x: Math.floor(baluar.location.x), y: Math.floor(baluar.location.y), z: Math.floor(baluar.location.z) - 1 }
                ];

                let comenzoInspeccion = false;
                for (const chestPos of posicionesCofre) {
                    if (thiefState.lastChestPos && Date.now() < thiefState.ignoreUntil) {
                        const lcp = thiefState.lastChestPos;
                        if (chestPos.x === lcp.x && chestPos.y === lcp.y && chestPos.z === lcp.z) continue;
                    }

                    try {
                        const targetChest = dimension.getBlock(chestPos);
                        if (targetChest && (targetChest.typeId === "minecraft:chest" || targetChest.typeId === "minecraft:trapped_chest")) {
                            inspectingBaluars.set(baluar.id, {
                                chestPos: chestPos,
                                freezeLoc: { x: baluar.location.x, y: baluar.location.y, z: baluar.location.z },
                                executeTime: Date.now() + 2000
                            });

                            dimension.playSound("random.chestopen", targetChest.location);
                            comenzoInspeccion = true;
                            break;
                        }
                    } catch(err){}
                }
                if (comenzoInspeccion) continue;
            }

            const dX = player.location.x - baluar.location.x;
            const dY = player.location.y - baluar.location.y;
            const dZ = player.location.z - baluar.location.z;
            const distToPlayer = Math.sqrt(dX * dX + dY * dY + dZ * dZ);

            if (distToPlayer <= 2.0 && Math.random() < 0.25) {
                const pInventory = player.getComponent("inventory");
                if (pInventory && pInventory.container) {
                    const container = pInventory.container;
                    
                    let itemToRob = container.getItem(player.selectedSlotIndex);
                    let slotIndex = player.selectedSlotIndex;

                    if (!itemToRob) {
                        const filledSlots = [];
                        for (let i = 0; i < container.size; i++) {
                            if (container.getItem(i)) filledSlots.push(i);
                        }
                        if (filledSlots.length > 0) {
                            slotIndex = filledSlots[Math.floor(Math.random() * filledSlots.length)];
                            itemToRob = container.getItem(slotIndex);
                        }
                    }

                    if (itemToRob && equippable) {
                        const stolenStack = new ItemStack(itemToRob.typeId, 1);
                        
                        if (itemToRob.amount === 1) {
                            container.setItem(slotIndex, undefined);
                        } else {
                            itemToRob.amount -= 1;
                            container.setItem(slotIndex, itemToRob);
                        }

                        equippable.setEquipment("Mainhand", stolenStack);
                        baluar.triggerEvent("boh:start_fleeing");
                        dimension.playSound("random.pop", baluar.location);
                        
                        baluarHeldItemsMemory.set(baluar.id, stolenStack);
                    }
                }
            }
        }
    }
}, 10);