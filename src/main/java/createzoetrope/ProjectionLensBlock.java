package createzoetrope;

import com.zurrtum.create.content.equipment.wrench.IWrenchable;
import com.zurrtum.create.foundation.block.IBE;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Sits against one side of a zoetrope and throws the frames passing that side onto a wall, the ceiling or the floor. */
public class ProjectionLensBlock extends Block implements IBE<ProjectionLensBlockEntity>, IWrenchable {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<LensAim> AIM = EnumProperty.create("aim", LensAim.class);

    private static final VoxelShape ALONG_Z = Block.box(3, 0, 0, 13, 14, 16);
    private static final VoxelShape ALONG_X = Block.box(0, 0, 3, 16, 14, 13);

    /** From the middle of a zoetrope to a lens on its edge. */
    private static final int DISTANCE = 2;

    public ProjectionLensBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(AIM, LensAim.AHEAD));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(FACING, AIM));
    }

    /** Where a lens goes to use the given side of a zoetrope. */
    static BlockPos besideZoetrope(BlockPos center, Direction side) {
        return center.relative(side, DISTANCE);
    }

    /** Where the zoetrope has to be for a lens to use it. */
    static BlockPos zoetropeBehind(BlockPos lens, Direction facing) {
        return lens.relative(facing, -DISTANCE);
    }

    static boolean hasLens(LevelReader level, BlockPos center) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState state = level.getBlockState(besideZoetrope(center, side));
            if (state.is(CreateZoetrope.PROJECTION_LENS) && state.getValue(FACING) == side)
                return true;
        }
        return false;
    }

    /** Faces away from the zoetrope next to it, or the way the player is looking if there isn't one. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        for (Direction side : Direction.Plane.HORIZONTAL)
            if (context.getLevel().getBlockState(zoetropeBehind(context.getClickedPos(), side)).is(CreateZoetrope.ZOETROPE))
                facing = side;
        return defaultBlockState().setValue(FACING, facing);
    }

    /** On its sides, a wrench aims the lens. On the top and bottom it turns the whole block, as it does for others. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (context.getClickedFace().getAxis().isVertical())
            return IWrenchable.super.onWrenched(state, context);
        Level level = context.getLevel();
        if (!level.isClientSide()) {
            level.setBlockAndUpdate(context.getClickedPos(), state.cycle(AIM));
            IWrenchable.playRotateSound(level, context.getClickedPos());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** The number of the frame in the picture, or 0 without a zoetrope. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction side) {
        return level.getBlockEntity(pos) instanceof ProjectionLensBlockEntity lens ? lens.getFrameNumber() : 0;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? ALONG_Z : ALONG_X;
    }

    @Override
    public Class<ProjectionLensBlockEntity> getBlockEntityClass() {
        return ProjectionLensBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ProjectionLensBlockEntity> getBlockEntityType() {
        return CreateZoetrope.PROJECTION_LENS_BE;
    }
}
