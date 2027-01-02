package createzoetrope;

import java.util.List;

import com.simibubi.create.AllCreativeModeTabs;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.equipment.clipboard.ClipboardValueSettingsHandler;

import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(CreateZoetrope.ID)
public class CreateZoetrope {
    public static final String ID = "createzoetrope";

    /** Stress per RPM: a single hand crank or water wheel can run one comfortably. */
    private static final double STRESS_IMPACT = 2.0;

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
        DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
        DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ID);

    public static final DeferredBlock<ZoetropeBlock> ZOETROPE = BLOCKS.register("zoetrope",
        () -> new ZoetropeBlock(properties()
            .lightLevel(state -> state.getValue(ZoetropeBlock.POWERED) ? 12 : 0)));

    public static final DeferredBlock<ZoetropeEdgeBlock> ZOETROPE_EDGE = BLOCKS.register("zoetrope_edge",
        () -> new ZoetropeEdgeBlock(properties().noLootTable()));

    public static final DeferredItem<ZoetropeItem> ZOETROPE_ITEM =
        ITEMS.registerItem("zoetrope", properties -> new ZoetropeItem(ZOETROPE.get(), properties));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ZoetropeBlockEntity>> ZOETROPE_BE =
        BLOCK_ENTITIES.register("zoetrope",
            () -> BlockEntityType.Builder.of(ZoetropeBlockEntity::new, ZOETROPE.get()).build(null));

    public static final DeferredBlock<ProjectionLensBlock> PROJECTION_LENS = BLOCKS.register("projection_lens",
        () -> new ProjectionLensBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(2.0f)
            .sound(SoundType.COPPER)
            .noOcclusion()));

    public static final DeferredItem<ProjectionLensItem> PROJECTION_LENS_ITEM =
        ITEMS.registerItem("projection_lens", properties -> new ProjectionLensItem(PROJECTION_LENS.get(), properties));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ProjectionLensBlockEntity>> PROJECTION_LENS_BE =
        BLOCK_ENTITIES.register("projection_lens",
            () -> BlockEntityType.Builder.of(ProjectionLensBlockEntity::new, PROJECTION_LENS.get()).build(null));

    public static final DeferredBlock<ProjectionScreenBlock> PROJECTION_SCREEN = BLOCKS.register("projection_screen",
        () -> new ProjectionScreenBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOL)
            .strength(0.8f)
            .sound(SoundType.WOOL)
            .noOcclusion()));

    public static final DeferredItem<BlockItem> PROJECTION_SCREEN_ITEM = ITEMS.registerSimpleBlockItem(PROJECTION_SCREEN);

    /** How each frame is posed. The items themselves use the vanilla container component. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<FramePose>>> POSES =
        COMPONENTS.registerComponentType("poses", builder -> builder
            .persistent(FramePose.CODEC.sizeLimitedListOf(ZoetropeBlockEntity.SLOTS))
            .networkSynchronized(FramePose.STREAM_CODEC.apply(ByteBufCodecs.list(ZoetropeBlockEntity.SLOTS))));

    public CreateZoetrope(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(CreateZoetrope::commonSetup);
        modBus.addListener(CreateZoetrope::fillCreativeTab);
        modBus.addListener(CreateZoetrope::registerPayloads);
        modBus.addListener(CreateZoetrope::registerCapabilities);
        NeoForge.EVENT_BUS.addListener(CreateZoetrope::copyWithClipboard);
        NeoForge.EVENT_BUS.addListener(CreateZoetrope::pasteWithClipboard);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ID, path);
    }

    private static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.PODZOL)
            .strength(2.0f)
            .sound(SoundType.WOOD)
            .noOcclusion()
            // the drum is too thin to count as solid by itself, and water would wash it away
            .forceSolidOn()
            .pushReaction(PushReaction.BLOCK);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> BlockStressValues.IMPACTS.register(ZOETROPE.get(), () -> STRESS_IMPACT));
    }

    private static void fillCreativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(AllCreativeModeTabs.BASE_CREATIVE_TAB.getKey())) {
            event.accept(ZOETROPE_ITEM);
            event.accept(PROJECTION_LENS_ITEM);
            event.accept(PROJECTION_SCREEN_ITEM);
        }
    }

    /** Vanilla's hoppers find the slots by themselves, but funnels need this. */
    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, blockEntity, side) ->
                new SidedInvWrapper(((WorldlyContainerHolder) state.getBlock()).getContainer(state, level, pos), side),
            ZOETROPE.get(), ZOETROPE_EDGE.get());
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
        if (click.isCanceled())
            event.setCanceled(true);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(SetPosePayload.TYPE, SetPosePayload.STREAM_CODEC, SetPosePayload::handle);
    }
}
