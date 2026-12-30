import { world, system } from "@minecraft/server";

// Los Maip que aparecen de forma natural solo se quedan si es de noche.
system.runInterval(() => {
  const hora = world.getTimeOfDay();
  const noche = hora >= 13000 && hora < 23000;
  for (const maip of world.getDimension("overworld").getEntities({ type: "both:maip", tags: ["maip_natural"] })) {
    if (noche) maip.removeTag("maip_natural");
    else maip.remove();
  }
}, 10);
