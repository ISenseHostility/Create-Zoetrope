package createzoetrope;

import java.util.function.Consumer;

import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.foundation.block.IBE;

import createzoetrope.client.PoseScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;

/**
 * The centre of the zoetrope, which takes the shaft from below and holds the block entity. The drum is
 * three blocks wide, so the eight blocks around it are filled with {@link ZoetropeEdgeBlock}s that
 * pass everything on to here.
 */
public class ZoetropeBlock extends KineticBlock implements IBE<ZoetropeBlockEntity>, WorldlyContainerHolder {
    /** Whether the strobe is on. */
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public ZoetropeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(POWERED));
    }

    // Kinetics

    @Override
    public Axis getRotationAxis(BlockState state) {
        return Axis.Y;
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == Direction.DOWN;
    }

    // Footprint

    /** The centre of the zoetrope that a block belongs to, or null if it isn't part of one. */
    public static BlockPos centerAt(BlockGetter level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.is(CreateZoetrope.ZOETROPE))
            return pos;
        return state.is(CreateZoetrope.ZOETROPE_EDGE) ? ZoetropeEdgeBlock.centerOf(pos, state) : null;
    }

    /** Calls the action with the position of each of the eight blocks around the centre. */
    static void forEachEdge(BlockPos center, Consumer<BlockPos> action) {
        for (int x = -1; x <= 1; x++)
            for (int z = -1; z <= 1; z++)
                if (x != 0 || z != 0)
                    action.accept(center.offset(x, 0, z));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        boolean[] blocked = {false};
        forEachEdge(context.getClickedPos(), pos ->
            blocked[0] |= !context.getLevel().getBlockState(pos).canBeReplaced());
        return blocked[0] ? null : super.getStateForPlacement(context);
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        if (!oldState.is(this))
            level.scheduleTick(pos, this, 1);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (x == 0 && z == 0)
                    continue;
                BlockPos edgePos = pos.offset(x, 0, z);
                BlockState required = ZoetropeEdgeBlock.stateFor(x, z);
                BlockState existing = level.getBlockState(edgePos);
                if (existing == required)
                    continue;
                if (!existing.canBeReplaced()) {
                    level.destroyBlock(pos, true);
                    return;
                }
                level.setBlockAndUpdate(edgePos, required);
            }
        }
        updateStrobe(level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        super.onRemove(state, level, pos, newState, isMoving);
        if (state.is(newState.getBlock()))
            return;
        forEachEdge(pos, edgePos -> {
            BlockState edge = level.getBlockState(edgePos);
            if (edge.is(CreateZoetrope.ZOETROPE_EDGE) && ZoetropeEdgeBlock.centerOf(edgePos, edge).equals(pos))
                level.removeBlock(edgePos, false);
        });
    }

    // Strobe

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
                                   boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        updateStrobe(level, pos);
    }

    /** The strobe is on when any of the nine blocks is powered, so a lever by the rim works, or a lens needs it. */
    static void updateStrobe(Level level, BlockPos center) {
        if (level.isClientSide)
            return;
        BlockState state = level.getBlockState(center);
        if (!state.is(CreateZoetrope.ZOETROPE))
            return;
        boolean[] powered = {level.hasNeighborSignal(center) || ProjectionLensBlock.hasLens(level, center)};
        forEachEdge(center, pos -> powered[0] |= level.hasNeighborSignal(pos));
        if (state.getValue(POWERED) != powered[0])
            level.setBlock(center, state.setValue(POWERED, powered[0]), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
    }

    // Interaction

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        return useFrame(stack, level, pos, player, hand, hit);
    }

    /** Puts in, swaps or takes out the frame that was clicked. */
    static ItemInteractionResult useFrame(ItemStack held, Level level, BlockPos center, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        // A lens is fitted to the side instead of being put inside
        if (held.is(Tags.Items.TOOLS_WRENCH) || held.is(CreateZoetrope.PROJECTION_LENS_ITEM) || !player.mayBuild())
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!(level.getBlockEntity(center) instanceof ZoetropeBlockEntity zoetrope))
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        return zoetrope.useFrame(held, player, hand, FrameLayout.slotAt(center, hit.getLocation()));
    }

    @Override
    public WorldlyContainer getContainer(BlockState state, LevelAccessor level, BlockPos pos) {
        return FrameContainer.at((Level) level, pos);
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return openPoseScreen(context, context.getClickedPos());
    }

    static InteractionResult openPoseScreen(UseOnContext context, BlockPos center) {
        Level level = context.getLevel();
        if (!(level.getBlockEntity(center) instanceof ZoetropeBlockEntity zoetrope))
            return InteractionResult.PASS;
        if (level.isClientSide)
            PoseScreen.open(zoetrope, FrameLayout.slotAt(center, context.getClickLocation()));
        return InteractionResult.SUCCESS;
    }

    // Removal: a creative player would otherwise lose all their frames, as with shulker boxes

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        dropIfCreative(level, pos, player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Player player = context.getPlayer();
        if (player != null)
            dropIfCreative(context.getLevel(), context.getClickedPos(), player);
        return super.onSneakWrenched(state, context);
    }

    static void dropIfCreative(Level level, BlockPos center, Player player) {
        if (!level.isClientSide && player.isCreative()
            && level.getBlockEntity(center) instanceof ZoetropeBlockEntity zoetrope && zoetrope.hasFrames())
            popResource(level, center, zoetrope.asItem());
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos,
                                       Player player) {
        return level.getBlockEntity(pos) instanceof ZoetropeBlockEntity zoetrope
            ? zoetrope.asItem()
            : super.getCloneItemStack(state, target, level, pos, player);
    }

    // Shape and block entity

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return FrameLayout.outline(0, 0);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                           CollisionContext context) {
        return FrameLayout.collision(0, 0);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public Class<ZoetropeBlockEntity> getBlockEntityClass() {
        return ZoetropeBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ZoetropeBlockEntity> getBlockEntityType() {
        return CreateZoetrope.ZOETROPE_BE.get();
    }
}
