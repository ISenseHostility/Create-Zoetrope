package createzoetrope.forge;

import createzoetrope.client.CreateZoetropeClient;
import net.minecraftforge.client.event.RenderHighlightEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

final class ZoetropeForgeClient {
    private ZoetropeForgeClient() {
    }

    static void init(IEventBus modBus) {
        CreateZoetropeClient.registerModels();
        modBus.addListener(ZoetropeForgeClient::clientSetup);
        MinecraftForge.EVENT_BUS.addListener(ZoetropeForgeClient::highlight);
    }

    private static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(CreateZoetropeClient::setup);
    }

    private static void highlight(RenderHighlightEvent.Block event) {
        if (CreateZoetropeClient.highlight(event.getTarget().getBlockPos(), event.getCamera().getPosition(),
            event.getPoseStack(), event.getMultiBufferSource()))
            event.setCanceled(true);
    }
}
