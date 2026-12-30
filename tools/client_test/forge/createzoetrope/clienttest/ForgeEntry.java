package createzoetrope.clienttest;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "createzoetrope", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ForgeEntry {
    @SubscribeEvent
    public static void clientSetup(FMLClientSetupEvent event) {
        ClientTest.start();
    }
}
