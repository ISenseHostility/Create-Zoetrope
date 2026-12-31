package createzoetrope.forge;

import java.util.function.Supplier;

import createzoetrope.CreateZoetrope;
import createzoetrope.Platform;
import createzoetrope.ZoetropeBlockEntity;
import createzoetrope.ZoetropeEdgeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.items.wrapper.SidedInvWrapper;

/**
 * Lets funnels use the slots. Vanilla's hoppers find them by themselves, but Forge only looks at block entities, so the
 * edges need one as well. There is nothing in it, and the game adds it by itself to edges from older worlds.
 */
final class SlotAccess {
    private static final Supplier<BlockEntityType<Edge>> EDGE = Platform.INSTANCE.register(
        BuiltInRegistries.BLOCK_ENTITY_TYPE, "zoetrope_edge",
        () -> BlockEntityType.Builder.of(Edge::new, CreateZoetrope.ZOETROPE_EDGE.get()).build(null));

    private SlotAccess() {
    }

    /** Loads this class, and so registers the above. */
    static void register() {
    }

    static void attach(AttachCapabilitiesEvent<BlockEntity> event) {
        BlockEntity blockEntity = event.getObject();
        if (!(blockEntity instanceof Edge) && !(blockEntity instanceof ZoetropeBlockEntity))
            return;
        Provider provider = new Provider(blockEntity);
        event.addCapability(CreateZoetrope.id("slots"), provider);
        event.addListener(provider::invalidate);
    }

    static class EdgeBlock extends ZoetropeEdgeBlock implements EntityBlock {
        EdgeBlock(Properties properties) {
            super(properties);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Edge(pos, state);
        }
    }

    private static class Edge extends BlockEntity {
        Edge(BlockPos pos, BlockState state) {
            super(EDGE.get(), pos, state);
        }
    }

    private static class Provider implements ICapabilityProvider {
        private final BlockEntity blockEntity;
        /** One for each side, as what may go through depends on it. The last one is for no side in particular. */
        @SuppressWarnings("unchecked")
        private final LazyOptional<SidedInvWrapper>[] slots = new LazyOptional[Direction.values().length + 1];

        Provider(BlockEntity blockEntity) {
            this.blockEntity = blockEntity;
            for (int i = 0; i < slots.length; i++) {
                Direction side = i < Direction.values().length ? Direction.values()[i] : null;
                slots[i] = LazyOptional.of(() -> createSlots(side));
            }
        }

        private SidedInvWrapper createSlots(Direction side) {
            BlockState state = blockEntity.getBlockState();
            return new SidedInvWrapper(((WorldlyContainerHolder) state.getBlock())
                .getContainer(state, blockEntity.getLevel(), blockEntity.getBlockPos()), side);
        }

        @Override
        public <T> LazyOptional<T> getCapability(Capability<T> capability, Direction side) {
            // Ponder and the like have block entities without a level for a moment
            if (capability != ForgeCapabilities.ITEM_HANDLER || !blockEntity.hasLevel())
                return LazyOptional.empty();
            return slots[side == null ? slots.length - 1 : side.ordinal()].cast();
        }

        void invalidate() {
            for (LazyOptional<SidedInvWrapper> slot : slots)
                slot.invalidate();
        }
    }
}
