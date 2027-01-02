package createzoetrope;

import java.util.function.Predicate;

import com.zurrtum.create.api.equipment.goggles.IProxyHoveringInformation;
import com.zurrtum.create.catnip.placement.IPlacementHelper;
import com.zurrtum.create.catnip.placement.PlacementHelpers;
import com.zurrtum.create.catnip.placement.PlacementOffset;
import com.zurrtum.create.content.equipment.wrench.IWrenchable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** An upright white cloth that catches the picture of a lens, and shows it on both sides. Next to others, it forms a bigger one. */
public class ProjectionScreenBlock extends Block implements IWrenchable, IProxyHoveringInformation {
    /** The way the light has to go to be caught: straight through the cloth. */
    public static final EnumProperty<Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    /** From the middle of the block to either side of the cloth. */
    public static final float HALF_THICKNESS = 0.5f / 16;

    private static final VoxelShape ACROSS_X = Block.box(7, 0, 0, 9, 16, 16);
    private static final VoxelShape ACROSS_Z = Block.box(0, 0, 7, 16, 16, 9);

    private static final int PLACEMENT_HELPER = PlacementHelpers.register(new PlacementHelper());

    public ProjectionScreenBlock(Properties properties) {
        super(properties);
        BlockState state = defaultBlockState().setValue(AXIS, Axis.Z);
        for (BooleanProperty side : PipeBlock.PROPERTY_BY_DIRECTION.values())
            state = state.setValue(side, false);
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS);
        PipeBlock.PROPERTY_BY_DIRECTION.values().forEach(builder::add);
        super.createBlockStateDefinition(builder);
    }

    /** Whether this is a screen that hangs straight across the light. */
    static boolean catches(BlockState state, Direction beam) {
        return state.is(CreateZoetrope.PROJECTION_SCREEN) && state.getValue(AXIS) == beam.getAxis();
    }

    // Joining up with the screens around it

    private static boolean joins(BlockState state, Direction side, BlockState neighbor) {
        return side.getAxis() != state.getValue(AXIS) && neighbor.is(state.getBlock()) && neighbor.getValue(AXIS) == state.getValue(AXIS);
    }

    private static BlockState joined(BlockState state, BlockGetter level, BlockPos pos) {
        for (Direction side : Direction.values())
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), joins(state, side, level.getBlockState(pos.relative(side))));
        return state;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return joined(defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getAxis()), context.getLevel(),
            context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction direction, BlockPos neighborPos, BlockState neighborState,
                                     RandomSource random) {
        return state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(direction), joins(state, direction, neighborState));
    }

    // Interaction

    /** Another screen goes next to this one, as its edges are too thin to click. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        IPlacementHelper helper = PlacementHelpers.get(PLACEMENT_HELPER);
        if (player.isShiftKeyDown() || !player.mayBuild() || !helper.matchesItem(stack))
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        helper.getOffset(player, level, state, pos, hit).placeInWorld(level, (BlockItem) stack.getItem(), player, hand);
        return InteractionResult.SUCCESS;
    }

    /** Turns it from any side, because there isn't much of a top to click. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction face) {
        return rotate(state, Rotation.CLOCKWISE_90);
    }

    /** Goggles show what they would on the lens that shines on it. */
    @Override
    public BlockPos getInformationSource(Level level, BlockPos pos, BlockState state) {
        BlockPos lens = ProjectionLensBlockEntity.shiningOn(level, pos);
        return lens == null ? pos : lens;
    }

    // Shape

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(AXIS) == Axis.X ? ACROSS_X : ACROSS_Z;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        BlockState rotated = state.setValue(AXIS, rotation.rotate(Direction.get(Direction.AxisDirection.POSITIVE, state.getValue(AXIS))).getAxis());
        for (Direction side : Direction.values())
            rotated = rotated.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(rotation.rotate(side)),
                state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side)));
        return rotated;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockState mirrored = state;
        for (Direction side : Direction.values())
            mirrored = mirrored.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(mirror.mirror(side)),
                state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side)));
        return mirrored;
    }

    /** Adds to the side that was clicked, past the screens that are already there. */
    private static class PlacementHelper implements IPlacementHelper {
        @Override
        public Predicate<ItemStack> getItemPredicate() {
            return stack -> stack.is(CreateZoetrope.PROJECTION_SCREEN_ITEM);
        }

        @Override
        public Predicate<BlockState> getStatePredicate() {
            return state -> state.is(CreateZoetrope.PROJECTION_SCREEN);
        }

        @Override
        public PlacementOffset getOffset(Player player, Level level, BlockState state, BlockPos pos, BlockHitResult hit) {
            Axis axis = state.getValue(AXIS);
            for (Direction side : IPlacementHelper.orderedByDistanceExceptAxis(pos, hit.getLocation(), axis)) {
                // No further than the biggest picture
                for (int distance = 1; distance < ProjectionLensBlockEntity.MAX_SIZE; distance++) {
                    BlockPos next = pos.relative(side, distance);
                    BlockState there = level.getBlockState(next);
                    if (joins(state, side, there))
                        continue;
                    if (there.canBeReplaced() && level.isInWorldBounds(next))
                        return PlacementOffset.success(next, added -> joined(added.setValue(AXIS, axis), level, next));
                    break;
                }
            }
            return PlacementOffset.fail();
        }
    }
}
