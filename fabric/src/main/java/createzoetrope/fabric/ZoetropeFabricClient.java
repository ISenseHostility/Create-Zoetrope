package createzoetrope.fabric;

import createzoetrope.client.CreateZoetropeClient;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;

public class ZoetropeFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        CreateZoetropeClient.registerModels();
        CreateZoetropeClient.setup();
        WorldRenderEvents.BLOCK_OUTLINE.register((world, outline) -> !CreateZoetropeClient.highlight(outline.blockPos(),
            world.camera().getPosition(), world.matrixStack(), world.consumers()));
    }
}
