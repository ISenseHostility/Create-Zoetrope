package createzoetrope;

import com.simibubi.create.api.equipment.goggles.IProxyHoveringInformation;
import com.simibubi.create.content.equipment.wrench.IWrenchable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** One of the eight invisible blocks around a {@link ZoetropeBlock}, passing interactions on to it. */
public class ZoetropeEdgeBlock extends Block implements IWrenchable, IProxyHoveringInformation, WorldlyContainerHolder {
    /** Position within the 3x3 footprint; 1 is the middle. */
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 2);
    public static final IntegerProperty Z = IntegerProperty.create("z", 0, 2);

    public ZoetropeEdgeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(X, 0).setValue(Z, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(X, Z));
    }

    /** The state for an edge at an offset of -1 to 1 from the centre. */
    static BlockState stateFor(int x, int z) {
        return CreateZoetrope.ZOETROPE_EDGE.get().defaultBlockState().setValue(X, x + 1).setValue(Z, z + 1);
    }

    public static BlockPos centerOf(BlockPos pos, BlockState state) {
        return pos.offset(1 - state.getValue(X), 0, 1 - state.getValue(Z));
    }

    private static boolean hasCenter(BlockGetter level, BlockPos pos, BlockState state) {
        return level.getBlockState(centerOf(pos, state)).is(CreateZoetrope.ZOETROPE);
    }

    // Lifecycle: the edges and the centre always go together

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (!hasCenter(level, pos, state))
            level.scheduleTick(pos, this, 1);
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!hasCenter(level, pos, state))
            level.removeBlock(pos, false);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && hasCenter(level, pos, state)) {
            BlockPos center = centerOf(pos, state);
            ZoetropeBlock.dropIfCreative(level, center, player);
            level.destroyBlock(center, false);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Blocks without a block entity have to say so themselves when funnels can start using them, or no longer can. */
    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean isMoving) {
        super.onPlace(state, level, pos, oldState, isMoving);
        level.invalidateCapabilities(pos);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        super.onRemove(state, level, pos, newState, isMoving);
        level.invalidateCapabilities(pos);
        if (!state.is(newState.getBlock()) && hasCenter(level, pos, state))
            level.destroyBlock(centerOf(pos, state), true);
    }

    // Everything else is the centre's job

    /** The centre of the zoetrope that a block is an edge of, or null. */
    static BlockPos centerOfEdge(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.is(CreateZoetrope.ZOETROPE_EDGE) && hasCenter(level, pos, state) ? centerOf(pos, state) : null;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos fromPos,
                                   boolean isMoving) {
        super.neighborChanged(state, level, pos, block, fromPos, isMoving);
        ZoetropeBlock.updateStrobe(level, centerOf(pos, state));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        return ZoetropeBlock.useFrame(stack, level, centerOf(pos, state), player, hand, hit);
    }

    @Override
    public WorldlyContainer getContainer(BlockState state, LevelAccessor level, BlockPos pos) {
        return FrameContainer.at((Level) level, centerOf(pos, state));
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return ZoetropeBlock.openPoseScreen(context, centerOf(context.getClickedPos(), state));
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos center = centerOf(context.getClickedPos(), state);
        BlockState centerState = level.getBlockState(center);
        if (!(centerState.getBlock() instanceof ZoetropeBlock zoetrope))
            return InteractionResult.PASS;
        return zoetrope.onSneakWrenched(centerState, new UseOnContext(level, context.getPlayer(), context.getHand(),
            context.getItemInHand(),
            new BlockHitResult(context.getClickLocation(), context.getClickedFace(), center, context.isInside())));
    }

    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        return hasCenter(level, pos, state) ? centerOf(pos, state) : pos;
    }

    @Override
    public ItemStack getCloneItemStack(BlockState state, HitResult target, LevelReader level, BlockPos pos,
                                       Player player) {
        BlockPos center = centerOf(pos, state);
        BlockState centerState = level.getBlockState(center);
        return centerState.is(CreateZoetrope.ZOETROPE)
            ? centerState.getCloneItemStack(target, level, center, player)
            : ItemStack.EMPTY;
    }

    // Shape

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return FrameLayout.outline(state.getValue(X) - 1, state.getValue(Z) - 1);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos,
                                           CollisionContext context) {
        return FrameLayout.collision(state.getValue(X) - 1, state.getValue(Z) - 1);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        int x = state.getValue(X) - 1;
        int z = state.getValue(Z) - 1;
        return switch (rotation) {
            case NONE -> state;
            case CLOCKWISE_90 -> stateFor(-z, x);
            case CLOCKWISE_180 -> stateFor(-x, -z);
            case COUNTERCLOCKWISE_90 -> stateFor(z, -x);
        };
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return switch (mirror) {
            case NONE -> state;
            case LEFT_RIGHT -> state.setValue(Z, 2 - state.getValue(Z));
            case FRONT_BACK -> state.setValue(X, 2 - state.getValue(X));
        };
    }
}
