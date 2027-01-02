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
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BeaconBeamBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class ProjectionLensBlockEntity extends SmartBlockEntity implements IHaveGoggleInformation {
    public static final int RANGE = 24;
    public static final int MAX_SIZE = 16;
    private static final int DEFAULT_SIZE = 3;
    private static final int SCAN_INTERVAL = 10;
    /** A warm white, without any glass in front. */
    public static final int PLAIN_LIGHT = 0xFFEEC8;

    private ScrollValueBehaviour size;
    /** How many blocks away the wall is, or 0 when there is none in range. Only kept up to date on the client. */
    private int wallDistance;
    /** Whether that is a screen, which shows the picture on its other side too. Only on the client as well. */
    private boolean onScreen;
    /** The color of the light, which stained glass in front of the lens can change. Only on the client as well. */
    private int lightColor = PLAIN_LIGHT;
    /** The way the light went when it last looked for a wall, or null. */
    private Direction scanned;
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

    public LensAim getAim() {
        return getBlockState().getValue(ProjectionLensBlock.AIM);
    }

    /** The way the light goes. */
    public Direction getBeam() {
        return getAim().bend(getFacing());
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

    public boolean isOnScreen() {
        return onScreen;
    }

    /** As red, green and blue, without an alpha. */
    public int getLightColor() {
        return lightColor;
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
        if (level.isClientSide) {
            // Not half a second later, or the picture would hang in the air after the lens is aimed
            if (scanned != getBeam())
                scan();
            return;
        }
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
            scan();
        // The picture may have been resized
        invalidateRenderBoundingBox();
    }

    private void scan() {
        scanned = getBeam();
        wallDistance = findWall();
        onScreen = wallDistance > 0
            && ProjectionScreenBlock.catches(level.getBlockState(worldPosition.relative(scanned, wallDistance)), scanned);
        lightColor = findLightColor();
        invalidateRenderBoundingBox();
    }

    /** The distance to the first solid wall, ceiling or floor, or to a screen. Light passes through glass, fences and the like. */
    int findWall() {
        Direction beam = getBeam();
        for (int distance = 1; distance <= RANGE; distance++) {
            BlockPos pos = worldPosition.relative(beam, distance);
            BlockState state = level.getBlockState(pos);
            if (ProjectionScreenBlock.catches(state, beam) || state.canOcclude() && state.isFaceSturdy(level, pos, beam.getOpposite()))
                return distance;
        }
        return 0;
    }

    /** The lens with a picture on this part of a screen, or null. Only on the client. */
    static BlockPos shiningOn(Level level, BlockPos screen) {
        int reach = RANGE + 1;
        for (int x = screen.getX() - reach >> 4; x <= screen.getX() + reach >> 4; x++)
            for (int z = screen.getZ() - reach >> 4; z <= screen.getZ() + reach >> 4; z++)
                for (BlockEntity entity : level.getChunk(x, z).getBlockEntities().values())
                    if (entity instanceof ProjectionLensBlockEntity lens && lens.onScreen && lens.covers(screen))
                        return lens.worldPosition;
        return null;
    }

    private boolean covers(BlockPos pos) {
        BlockPos offset = pos.subtract(worldPosition.relative(getFacing(), wallDistance));
        int sideways = Math.abs(offset.get(getFacing().getClockWise().getAxis()));
        return offset.get(getFacing().getAxis()) == 0 && offset.getY() >= 0 && offset.getY() < getSize()
            // With an even size, the blocks at both ends are only half covered
            && sideways * 2 <= getSize();
    }

    /** Stained glass and its panes are a filter, but only right in front of the lens: further away they're a window. */
    int findLightColor() {
        if (!(level.getBlockState(worldPosition.relative(getBeam())).getBlock() instanceof BeaconBeamBlock glass))
            return PLAIN_LIGHT;
        float[] color = glass.getColor().getTextureDiffuseColors();
        return Mth.color(color[0], color[1], color[2]) & 0xFFFFFF;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        Direction facing = getFacing();
        double side = getSize() / 2.0;
        AABB beam = new AABB(worldPosition).expandTowards(Vec3.atLowerCornerOf(getBeam().getNormal()).scale(wallDistance));
        if (getAim() != LensAim.AHEAD)
            return beam.inflate(side, 0, side);
        return beam
            .inflate(facing.getAxis() == Direction.Axis.Z ? side : 0, 0, facing.getAxis() == Direction.Axis.X ? side : 0)
            .expandTowards(0, getSize(), 0);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CreateLang.builder().add(Component.translatable("createzoetrope.goggles.lens")).forGoggles(tooltip);
        if (getZoetrope() == null)
            problem(tooltip, Component.translatable("createzoetrope.goggles.lens.no_zoetrope"));
        else if (wallDistance == 0)
            problem(tooltip, Component.translatable(switch (getAim()) {
                case AHEAD -> "createzoetrope.goggles.lens.no_wall";
                case UP -> "createzoetrope.goggles.lens.no_ceiling";
                case DOWN -> "createzoetrope.goggles.lens.no_floor";
            }, RANGE));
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
