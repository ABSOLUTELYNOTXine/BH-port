import { world } from "@minecraft/server";

const MOB_EAT_CONFIGS = {
    "boh:lambeosaurus": {
        adultAnimation: "animation.lambeosaurus.grazing",
        babyAnimation: "animation.lambeosaurus.baby.grazing",
        blendOutTime: 0.35
    }
};

world.afterEvents.dataDrivenEntityTrigger.subscribe((event) => {
    const { entity, eventId } = event;

    if (eventId === "boh:on_eat_block") {
        const typeId = entity.typeId;
        const mobConfig = MOB_EAT_CONFIGS[typeId];

        if (mobConfig) {
            try {
                const isBaby = entity.hasComponent("minecraft:is_baby");
                
                let animationToPlay = mobConfig.adultAnimation;
                
                if (isBaby && mobConfig.babyAnimation) {
                    animationToPlay = mobConfig.babyAnimation;
                } else if (mobConfig.animation) {
                    animationToPlay = mobConfig.animation;
                }

                if (animationToPlay) {
                    entity.playAnimation(animationToPlay, {
                        blendOutTime: mobConfig.blendOutTime ?? 0.2
                    });
                }
            } catch (error) {
                console.warn(`No se pudo procesar la animación de comer para ${typeId}: ${error}`);
            }
        }
    }
});