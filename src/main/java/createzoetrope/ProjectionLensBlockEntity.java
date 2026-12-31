package createzoetrope;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.zurrtum.create.api.behaviour.BlockEntityBehaviour;
import com.zurrtum.create.foundation.blockEntity.SmartBlockEntity;
import com.zurrtum.create.foundation.blockEntity.behaviour.scrollValue.ServerScrollValueBehaviour;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

public class ProjectionLensBlockEntity extends SmartBlockEntity {
    public static final int RANGE = 24;
    public static final int MAX_SIZE = 16;
    private static final int DEFAULT_SIZE = 3;
    private static final int SCAN_INTERVAL = 10;

    private ServerScrollValueBehaviour size;
    /** How many blocks away the wall is, or 0 when there is none in range. Only kept up to date on the client. */
    private int wallDistance;
    /** The last one that comparators were told about. */
    private int frameNumber = -1;

    public ProjectionLensBlockEntity(BlockPos pos, BlockState state) {
        super(CreateZoetrope.PROJECTION_LENS_BE, pos, state);
        setLazyTickRate(SCAN_INTERVAL);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour<?>> behaviours) {
        size = new ServerScrollValueBehaviour(this).between(1, MAX_SIZE);
        size.setValue(DEFAULT_SIZE);
        behaviours.add(size);
    }

    public Direction getFacing() {
        return getBlockState().getValue(ProjectionLensBlock.FACING);
    }

    /** The width and height of the picture, in blocks. */
    public int getSize() {
        return size.getValue();
    }

    public void setSize(int blocks) {
        size.setValue(blocks);
    }

    public int getWallDistance() {
        return wallDistance;
    }

    /** The zoetrope this lens is fitted to, or null. */
    public @Nullable ZoetropeBlockEntity getZoetrope() {
        return level != null
            && level.getBlockEntity(ProjectionLensBlock.zoetropeBehind(worldPosition, getFacing())) instanceof ZoetropeBlockEntity zoetrope
            ? zoetrope : null;
    }

    /** Which frame is in the picture, from 1 to 12 as in the wrench screen, or 0 if there is no zoetrope. */
    int getFrameNumber() {
        ZoetropeBlockEntity zoetrope = getZoetrope();
        return zoetrope == null ? 0
            : 1 + FrameLayout.slotFacing(getFacing(), FrameLayout.drumAngle(level.getGameTime(), zoetrope.getSpeed(), true));
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide())
            return;
        int now = getFrameNumber();
        if (now == frameNumber)
            return;
        frameNumber = now;
        level.updateNeighbourForOutputSignal(worldPosition, getBlockState().getBlock());
    }

    @Override
    public void lazyTick() {
        super.lazyTick();
        if (level.isClientSide())
            wallDistance = findWall();
    }

    /** The distance to the first solid wall. Light passes through glass, fences and the like. */
    int findWall() {
        Direction facing = getFacing();
        for (int distance = 1; distance <= RANGE; distance++) {
            BlockPos pos = worldPosition.relative(facing, distance);
            BlockState state = level.getBlockState(pos);
            if (state.canOcclude() && state.isFaceSturdy(level, pos, facing.getOpposite()))
                return distance;
        }
        return 0;
    }
}
