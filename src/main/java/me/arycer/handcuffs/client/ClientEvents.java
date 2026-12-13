package me.arycer.handcuffs.client;

import me.arycer.handcuffs.TestHandcuffs;
import me.arycer.handcuffs.client.render.WristAssets;
import me.arycer.handcuffs.client.render.WristLayer;
import me.arycer.handcuffs.network.CuffNetwork;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = TestHandcuffs.ID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    @SubscribeEvent
    public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientLinks.clear();
    }

    @SubscribeEvent
    public static void onClick(InputEvent.InteractionKeyMappingTriggered event) {
        if (ClientLinks.isLocalPlayerCuffed()) {
            event.setSwingHand(false);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onMine(PlayerInteractEvent.LeftClickBlock event) {
        if (event.getLevel().isClientSide && ClientLinks.isLocalPlayerCuffed()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onInventory(ScreenEvent.Opening event) {
        if ((event.getNewScreen() instanceof InventoryScreen || event.getNewScreen() instanceof CreativeModeInventoryScreen)
                && ClientLinks.isLocalPlayerCuffed()) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onHand(RenderHandEvent event) {
        if (ClientLinks.isLocalPlayerCuffed()) {
            event.setCanceled(true);
        }
    }

    @Mod.EventBusSubscriber(modid = TestHandcuffs.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModEvents {
        private ModEvents() {}

        @SubscribeEvent
        public static void setup(FMLClientSetupEvent event) {
            CuffNetwork.setClientReceivers(ClientLinks::accept, ClientLinks::accept);
        }

        @SubscribeEvent
        public static void reload(RegisterClientReloadListenersEvent event) {
            event.registerReloadListener(WristAssets.INSTANCE);
        }

        @SubscribeEvent
        public static void addLayers(EntityRenderersEvent.AddLayers event) {
            for (String skin : event.getSkins()) {
                PlayerRenderer renderer = event.getSkin(skin);
                if (renderer != null) {
                    renderer.addLayer(new WristLayer(renderer));
                }
            }
        }
    }
}
