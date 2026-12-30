import { world, system, ItemStack } from "@minecraft/server";

const dashCooldowns = new Map();
const DASH_COOLDOWN_TICKS = 100;

world.beforeEvents.playerInteractWithEntity.subscribe((event) => {
  const player = event.player;
  const entity = event.target;

  if (entity.typeId === "both:huehuecanauhtlus" && !entity.hasComponent("minecraft:is_baby")) {
    const mark = entity.getComponent("minecraft:mark_variant")?.value;
    const inventory = player.getComponent("minecraft:inventory")?.container;
    
    if (inventory && player.selectedItemIndex !== undefined) {
      const itemStack = inventory.getItem(player.selectedItemIndex);

      if (itemStack && itemStack.typeId === "minecraft:water_bucket" && mark === 0) {
        event.cancel = true;

        entity.runCommand("event entity @s both:give_water_bucket");
        entity.dimension.playSound("bucket.fill", entity.location);

        const emptyBucket = new ItemStack("minecraft:bucket", 1);
        if (itemStack.amount > 1) {
          itemStack.amount -= 1;
          inventory.setItem(player.selectedItemIndex, itemStack);
          player.dimension.spawnItem(emptyBucket, player.location);
        } else {
          inventory.setItem(player.selectedItemIndex, emptyBucket);
        }
      }
    }
  }
});

system.runInterval(() => {
  for (const player of world.getAllPlayers()) {
    const equipment = player.getComponent("minecraft:equippable");
    const headItem = equipment?.getEquipment("Head");
    if (headItem && headItem.typeId === "both:huehuecanauhtlus_helmet") {
      player.addTag("has_huehue_helmet");
      player.addTag("safe_player");
    } else {
      player.removeTag("has_huehue_helmet");
      player.removeTag("safe_player");
    }

    const entities = player.dimension.getEntities({ location: player.location, maxDistance: 20, families: ["huehue"] });
    
    for (const entity of entities) {
      if (entity.hasComponent("minecraft:is_baby")) continue;

      const markComponent = entity.getComponent("minecraft:mark_variant");
      const currentMark = markComponent?.value;

      if (currentMark === 0) {
        entity.runCommand("tag @s add needs_water");
        entity.runCommand("tag @s remove has_water_tag");
      } else if (currentMark === 3) {
        entity.runCommand("tag @s remove needs_water");
        entity.runCommand("tag @s add has_water_tag");
      } else {
        entity.runCommand("tag @s remove needs_water");
        entity.runCommand("tag @s remove has_water_tag");
      }

      if (entity.hasComponent("minecraft:riding")) continue;

      if (currentMark === 2) {
        const loc = entity.location;
        for (let x = -2; x <= 2; x++) {
          for (let z = -2; z <= 2; z++) {
            const cropBlock = entity.dimension.getBlock({ 
              x: Math.floor(loc.x + x), 
              y: Math.floor(loc.y), 
              z: Math.floor(loc.z + z) 
            });
            
            if (cropBlock && (cropBlock.typeId.includes("wheat") || cropBlock.typeId.includes("carrots") || cropBlock.typeId.includes("potatoes") || cropBlock.typeId.includes("beetroot"))) {
              let perm = cropBlock.permutation;
              let growth = perm.getState("growth");
              
              if (growth !== undefined && growth < 7) {
                cropBlock.setPermutation(perm.withState("growth", growth + 1));
                entity.dimension.spawnParticle("minecraft:happy_villager", cropBlock.location);
              }
            }
          }
        }
      }

      if (currentMark === 3 && entity.target) {
        entity.runCommand("event entity @s both:start_spitting");
        entity.target.applyDamage(8, { cause: "magic", damagingEntity: entity });
        entity.dimension.spawnParticle("minecraft:splash_spell_emitter", entity.target.location);
      }
    }
  }
}, 20);

world.afterEvents.playerLeave.subscribe(event => {
    dashCooldowns.delete(event.playerId);
});

world.beforeEvents.itemUse.subscribe((event) => {
  const player = event.source;
  const itemStack = event.itemStack;

  if (itemStack && itemStack.typeId === "both:huehuecanauhtlus_hoof") {
    const currentTick = system.currentTick;
    if (dashCooldowns.has(player.id) && currentTick < dashCooldowns.get(player.id)) return;

    system.run(() => {
      if (!player.isValid()) return;

      const vehicle = player.dimension.getEntities({
        location: player.location,
        maxDistance: 6
      }).find(e => {
        const rideable = e.getComponent("minecraft:rideable");
        return rideable?.getRiders().some(rider => rider.id === player.id);
      });

      if (vehicle && vehicle.typeId === "both:huehuecanauhtlus") {
        dashCooldowns.set(player.id, currentTick + DASH_COOLDOWN_TICKS);

        player.dimension.playSound('item.pop', player.location, { pitch: 1.2, volume: 0.8 });

        vehicle.runCommand("event entity @s both:trigger_dash");

        const rideableComp = vehicle.getComponent("minecraft:rideable");
        const riders = rideableComp ? rideableComp.getRiders() : [];
        const alreadyHit = new Set();
        const view = vehicle.getViewDirection();

        let dashTicks = 0;
        const dashInterval = system.runInterval(() => {
          if (!vehicle.isValid() || dashTicks > 15) {
            system.clearRun(dashInterval);
            return;
          }

          try {
            vehicle.dimension.spawnParticle("both:lunge_trail", vehicle.location);
          } catch (e) {}

          const victims = vehicle.dimension.getEntities({
            location: vehicle.location,
            maxDistance: 4.5,
            excludeEntities: [vehicle, ...riders]
          });

          for (const victim of victims) {
            if (!victim || !victim.isValid() || alreadyHit.has(victim.id)) continue;
            if (victim.id === player.id || victim.id === vehicle.id) continue;
            if (victim.hasTag("tamed") || victim.matches({ families: ["huehue", "tamed"] })) continue;

            alreadyHit.add(victim.id);

            try {
              victim.applyDamage(18, { cause: "entityAttack", damagingEntity: vehicle });
              victim.applyKnockback(view.x * 2.5, view.z * 2.5, 0.4, 0.3);
              victim.dimension.spawnParticle("both:lunge_hit", victim.location);
            } catch (err) {}
          }

          dashTicks++;
        }, 1);
      }
    });
  }
});