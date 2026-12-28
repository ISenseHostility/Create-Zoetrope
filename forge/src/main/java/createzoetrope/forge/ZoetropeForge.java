package createzoetrope.forge;

import createzoetrope.CreateZoetrope;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(CreateZoetrope.ID)
public class ZoetropeForge {
    public ZoetropeForge() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        CreateZoetrope.register();
        ForgePlatform.init(modBus);
        modBus.addListener(ZoetropeForge::commonSetup);
        modBus.addListener(ZoetropeForge::fillCreativeTab);
        if (FMLEnvironment.dist == Dist.CLIENT)
            ZoetropeForgeClient.init(modBus);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(CreateZoetrope::setup);
    }

    private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(CreateZoetrope.CREATIVE_TAB))
            CreateZoetrope.fillCreativeTab(event::accept);
    }
}
