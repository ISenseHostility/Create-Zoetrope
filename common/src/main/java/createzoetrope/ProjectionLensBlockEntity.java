package createzoetrope;

import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;
import com.simibubi.create.foundation.utility.CreateLang;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class ProjectionLensBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    public static final int RANGE = 24;
    public static final int MAX_SIZE = 16;
    private static final int DEFAULT_SIZE = 3;
    private static final int SCAN_INTERVAL = 10;

    private ScrollValueBehaviour size;
    /** How many blocks away the wall is, or 0 when there is none in range. Only kept up to date on the client. */
    private int wallDistance;
    /** The last one that comparators were told about. */
    private int frameNumber = -1;

    public ProjectionLensBlockEntity(BlockPos pos, BlockState state) {
        super(CreateZoetrope.PROJECTION_LENS_BE.get(), pos, state);
        setLazyTickRate(SCAN_INTERVAL);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        size = new ScrollValueBehaviour(Component.translatable("createzoetrope.lens.size"), this, new SizeSlot());
        size.between(1, MAX_SIZE);
        size.value = DEFAULT_SIZE;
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
    public ZoetropeBlockEntity getZoetrope() {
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
        if (level.isClientSide)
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
        if (level.isClientSide)
            wallDistance = findWall();
        // The picture may have been moved or resized
        invalidateRenderBoundingBox();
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

    @Override
    protected AABB createRenderBoundingBox() {
        Direction facing = getFacing();
        double side = getSize() / 2.0;
        return new AABB(worldPosition)
            .expandTowards(Vec3.atLowerCornerOf(facing.getNormal()).scale(wallDistance))
            .inflate(facing.getAxis() == Direction.Axis.Z ? side : 0, 0, facing.getAxis() == Direction.Axis.X ? side : 0)
            .expandTowards(0, getSize(), 0);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CreateLang.builder().add(Component.translatable("createzoetrope.goggles.lens")).forGoggles(tooltip);
        if (getZoetrope() == null)
            problem(tooltip, Component.translatable("createzoetrope.goggles.lens.no_zoetrope"));
        else if (wallDistance == 0)
            problem(tooltip, Component.translatable("createzoetrope.goggles.lens.no_wall", RANGE));
        else
            CreateLang.builder().add(Component.translatable("createzoetrope.goggles.lens.size", getSize(), getSize()))
                .style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
        return true;
    }

    private static void problem(List<Component> tooltip, Component text) {
        CreateLang.builder().add(text).style(ChatFormatting.GOLD).forGoggles(tooltip, 1);
    }

    /** The value panel for the picture's size, on top of the lens. */
    private static class SizeSlot extends ValueBoxTransform {
        @Override
        public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
            return new Vec3(0.5, 13.5 / 16, 0.5);
        }

        @Override
        public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack poseStack) {
            poseStack.mulPose(Axis.YP.rotationDegrees(FrameLayout.directionAngle(state.getValue(ProjectionLensBlock.FACING)) + 180));
            poseStack.mulPose(Axis.XP.rotationDegrees(90));
        }
    }
}
