package createzoetrope;

import java.util.function.Consumer;
import java.util.function.Supplier;

import com.simibubi.create.api.stress.BlockStressValues;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** The parts of setting up the mod that both loaders share. */
public final class CreateZoetrope {
    public static final String ID = "createzoetrope";

    /** Create's main tab, by name, because looking it up in Create would load its tabs too early. */
    public static final ResourceKey<CreativeModeTab> CREATIVE_TAB =
        ResourceKey.create(Registries.CREATIVE_MODE_TAB, new ResourceLocation("create", "base"));

    /** Stress per RPM: a single hand crank or water wheel can run one comfortably. */
    private static final double STRESS_IMPACT = 2.0;

    public static final Supplier<ZoetropeBlock> ZOETROPE = Platform.INSTANCE.register(BuiltInRegistries.BLOCK, "zoetrope",
        () -> new ZoetropeBlock(properties()
            .lightLevel(state -> state.getValue(ZoetropeBlock.POWERED) ? 12 : 0)));

    public static final Supplier<ZoetropeEdgeBlock> ZOETROPE_EDGE = Platform.INSTANCE.register(BuiltInRegistries.BLOCK,
        "zoetrope_edge", () -> Platform.INSTANCE.createEdge(properties().noLootTable()));

    public static final Supplier<ZoetropeItem> ZOETROPE_ITEM = Platform.INSTANCE.register(BuiltInRegistries.ITEM,
        "zoetrope", () -> new ZoetropeItem(ZOETROPE.get(), new Item.Properties()));

    public static final Supplier<BlockEntityType<ZoetropeBlockEntity>> ZOETROPE_BE =
        Platform.INSTANCE.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, "zoetrope",
            () -> BlockEntityType.Builder.of(ZoetropeBlockEntity::new, ZOETROPE.get()).build(null));

    public static final Supplier<ProjectionLensBlock> PROJECTION_LENS = Platform.INSTANCE.register(BuiltInRegistries.BLOCK,
        "projection_lens", () -> new ProjectionLensBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.STONE)
            .strength(2.0f)
            .sound(SoundType.COPPER)
            .noOcclusion()));

    public static final Supplier<ProjectionLensItem> PROJECTION_LENS_ITEM = Platform.INSTANCE.register(BuiltInRegistries.ITEM,
        "projection_lens", () -> new ProjectionLensItem(PROJECTION_LENS.get(), new Item.Properties()));

    public static final Supplier<BlockEntityType<ProjectionLensBlockEntity>> PROJECTION_LENS_BE =
        Platform.INSTANCE.register(BuiltInRegistries.BLOCK_ENTITY_TYPE, "projection_lens",
            () -> BlockEntityType.Builder.of(ProjectionLensBlockEntity::new, PROJECTION_LENS.get()).build(null));

    public static final Supplier<ProjectionScreenBlock> PROJECTION_SCREEN = Platform.INSTANCE.register(BuiltInRegistries.BLOCK,
        "projection_screen", () -> new ProjectionScreenBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.WOOL)
            .strength(0.8f)
            .sound(SoundType.WOOL)
            .noOcclusion()));

    public static final Supplier<BlockItem> PROJECTION_SCREEN_ITEM = Platform.INSTANCE.register(BuiltInRegistries.ITEM,
        "projection_screen", () -> new BlockItem(PROJECTION_SCREEN.get(), new Item.Properties()));

    private CreateZoetrope() {
    }

    /** Loads this class, and so registers everything above. */
    public static void register() {
    }

    /** To be called once everything is registered. */
    public static void setup() {
        BlockStressValues.IMPACTS.register(ZOETROPE.get(), () -> STRESS_IMPACT);
    }

    public static void fillCreativeTab(Consumer<ItemLike> tab) {
        tab.accept(ZOETROPE_ITEM.get());
        tab.accept(PROJECTION_LENS_ITEM.get());
        tab.accept(PROJECTION_SCREEN_ITEM.get());
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(ID, path);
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
}
