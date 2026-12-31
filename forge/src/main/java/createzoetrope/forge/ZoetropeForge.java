package createzoetrope.forge;

import com.simibubi.create.content.equipment.clipboard.ClipboardValueSettingsHandler;

import createzoetrope.CreateZoetrope;
import createzoetrope.ZoetropeEdgeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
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
        SlotAccess.register();
        ForgePlatform.init(modBus);
        modBus.addListener(ZoetropeForge::commonSetup);
        modBus.addListener(ZoetropeForge::fillCreativeTab);
        MinecraftForge.EVENT_BUS.addListener(ZoetropeForge::copyWithClipboard);
        MinecraftForge.EVENT_BUS.addListener(ZoetropeForge::pasteWithClipboard);
        MinecraftForge.EVENT_BUS.addGenericListener(BlockEntity.class, SlotAccess::attach);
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

    // Create only looks at the block that was clicked, and most slots are on an edge

    private static void copyWithClipboard(PlayerInteractEvent.RightClickBlock event) {
        BlockPos center = ZoetropeEdgeBlock.centerOfEdge(event.getLevel(), event.getPos());
        if (center == null)
            return;
        var click = new PlayerInteractEvent.RightClickBlock(event.getEntity(), event.getHand(), center,
            event.getHitVec().withPosition(center));
        ClipboardValueSettingsHandler.rightClickToCopy(click);
        if (click.isCanceled()) {
            event.setCanceled(true);
            event.setCancellationResult(click.getCancellationResult());
        }
    }

    private static void pasteWithClipboard(PlayerInteractEvent.LeftClickBlock event) {
        BlockPos center = ZoetropeEdgeBlock.centerOfEdge(event.getLevel(), event.getPos());
        if (center == null)
            return;
        var click = new PlayerInteractEvent.LeftClickBlock(event.getEntity(), center, event.getFace(), event.getAction());
        ClipboardValueSettingsHandler.leftClickToPaste(click);
        if (click.isCanceled()) {
            event.setCanceled(true);
            event.setCancellationResult(click.getCancellationResult());
        }
    }
}
