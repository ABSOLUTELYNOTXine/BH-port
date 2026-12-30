package com.absolutelynotxine.boh.event;

import com.absolutelynotxine.boh.registry.ModItems;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "boh", bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class GuideBookEvents {
    private static final String GIVEN_TAG = "boh_guide_given";

    private GuideBookEvents() {
    }

    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.getPersistentData().getBoolean(GIVEN_TAG)) {
            return;
        }

        ItemStack book = new ItemStack(ModItems.CONTENT_ITEMS.get("libro_guia_item").get());
        if (!player.getInventory().add(book)) {
            player.drop(book, false);
        }
        player.getPersistentData().putBoolean(GIVEN_TAG, true);
    }
}
