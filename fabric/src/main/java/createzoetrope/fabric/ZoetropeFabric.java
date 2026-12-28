package createzoetrope.fabric;

import createzoetrope.CreateZoetrope;
import createzoetrope.SetPosePacket;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public class ZoetropeFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        CreateZoetrope.register();
        CreateZoetrope.setup();
        ItemGroupEvents.modifyEntriesEvent(CreateZoetrope.CREATIVE_TAB)
            .register(entries -> CreateZoetrope.fillCreativeTab(entries::accept));
        ServerPlayNetworking.registerGlobalReceiver(SetPosePacket.ID, (server, player, handler, buffer, response) -> {
            SetPosePacket packet = SetPosePacket.read(buffer);
            server.execute(() -> packet.handle(player));
        });
    }
}
