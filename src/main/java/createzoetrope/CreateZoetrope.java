package createzoetrope;

import java.util.List;
import java.util.function.Function;

import com.zurrtum.create.AllCreativeModeTabs;
import com.zurrtum.create.api.stress.BlockStressValues;
import com.zurrtum.create.content.equipment.clipboard.ClipboardValueSettingsHandler;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public class CreateZoetrope implements ModInitializer {
    public static final String ID = "createzoetrope";

    /** Stress per RPM: a single hand crank or water wheel can run one comfortably. */
    private static final double STRESS_IMPACT = 2.0;

    /** How each frame is posed. The items themselves use the vanilla container component. */
    public static final DataComponentType<List<FramePose>> POSES = Registry.register(
        BuiltInRegistries.DATA_COMPONENT_TYPE, id("poses"), DataComponentType.<List<FramePose>>builder()
            .persistent(FramePose.CODEC.sizeLimitedListOf(ZoetropeBlockEntity.SLOTS))
            .networkSynchronized(FramePose.STREAM_CODEC.apply(ByteBufCodecs.list(ZoetropeBlockEntity.SLOTS)))
            .build());

    public static final ZoetropeBlock ZOETROPE = block("zoetrope", ZoetropeBlock::new, properties()
        .lightLevel(state -> state.getValue(ZoetropeBlock.POWERED) ? 12 : 0));

    public static final ZoetropeEdgeBlock ZOETROPE_EDGE = block("zoetrope_edge", ZoetropeEdgeBlock::new,
        properties().noLootTable());

    public static final ProjectionLensBlock PROJECTION_LENS = block("projection_lens", ProjectionLensBlock::new,
        BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(2.0f)
            .sound(SoundType.COPPER)
            .noOcclusion());

    public static final ProjectionScreenBlock PROJECTION_SCREEN = block("projection_screen", ProjectionScreenBlock::new,
        BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOL)
            .strength(0.8f)
            .sound(SoundType.WOOL)
            .noOcclusion());

    /** The game would list the items inside by itself, but the item has its own line for them. */
    public static final ZoetropeItem ZOETROPE_ITEM = item("zoetrope",
        properties -> new ZoetropeItem(ZOETROPE, properties.component(DataComponents.TOOLTIP_DISPLAY,
            TooltipDisplay.DEFAULT.withHidden(DataComponents.CONTAINER, true))));

    public static final ProjectionLensItem PROJECTION_LENS_ITEM = item("projection_lens",
        properties -> new ProjectionLensItem(PROJECTION_LENS, properties));

    public static final BlockItem PROJECTION_SCREEN_ITEM = item("projection_screen",
        properties -> new BlockItem(PROJECTION_SCREEN, properties));

    public static final BlockEntityType<ZoetropeBlockEntity> ZOETROPE_BE =
        blockEntity("zoetrope", FabricBlockEntityTypeBuilder.create(ZoetropeBlockEntity::new, ZOETROPE));

    public static final BlockEntityType<ProjectionLensBlockEntity> PROJECTION_LENS_BE =
        blockEntity("projection_lens", FabricBlockEntityTypeBuilder.create(ProjectionLensBlockEntity::new, PROJECTION_LENS));

    @Override
    public void onInitialize() {
        BlockStressValues.IMPACTS.register(ZOETROPE, () -> STRESS_IMPACT);

        CreativeModeTabEvents.modifyOutputEvent(AllCreativeModeTabs.BASE_GROUP).register(output -> {
            output.accept(ZOETROPE_ITEM);
            output.accept(PROJECTION_LENS_ITEM);
            output.accept(PROJECTION_SCREEN_ITEM);
        });

        PayloadTypeRegistry.serverboundPlay().register(SetPosePayload.TYPE, SetPosePayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SetPosePayload.TYPE,
            (payload, context) -> payload.handle(context.player()));

        // Create only looks at the block that was clicked, and most slots are on an edge
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            BlockPos center = ZoetropeEdgeBlock.centerOfEdge(level, hit.getBlockPos());
            InteractionResult result = center == null ? null : ClipboardValueSettingsHandler.rightClickToCopy(level, player,
                player.getItemInHand(hand), hand, hit, center);
            return result == null ? InteractionResult.PASS : result;
        });
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> {
            BlockPos center = ZoetropeEdgeBlock.centerOfEdge(level, pos);
            return center != null && ClipboardValueSettingsHandler.leftClickToPaste(level, player,
                player.getItemInHand(hand), side, center) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        });
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ID, path);
    }

    private static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.PODZOL)
            .strength(2.0f)
            .sound(SoundType.WOOD)
            .noOcclusion()
            // the drum is too thin to count as solid by itself, and water would wash it away
            .forceSolidOn()
            // the constant for blocks that pistons can't move has a new name in 26.3, so borrow it from one
            .pushReaction(Blocks.OBSIDIAN.defaultBlockState().getPistonPushReaction());
    }

    private static <T extends Block> T block(String name, Function<BlockBehaviour.Properties, T> factory,
                                             BlockBehaviour.Properties properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, id(name));
        return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
    }

    private static <T extends Item> T item(String name, Function<Item.Properties, T> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id(name));
        return Registry.register(BuiltInRegistries.ITEM, key,
            factory.apply(new Item.Properties().setId(key).useBlockDescriptionPrefix()));
    }

    private static <T extends BlockEntity> BlockEntityType<T> blockEntity(String name,
                                                                          FabricBlockEntityTypeBuilder<T> builder) {
        return Registry.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, id(name), builder.build());
    }
}
