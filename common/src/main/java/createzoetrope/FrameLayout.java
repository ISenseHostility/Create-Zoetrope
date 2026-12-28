package createzoetrope;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Where the frames sit on the drum, and the shapes of the blocks that make it up. */
public final class FrameLayout {
    /** Degrees between neighbouring frames, and how far the strobe jumps at a time. */
    public static final int STEP = 360 / ZoetropeBlockEntity.SLOTS;

    private static final VoxelShape[][] OUTLINES = new VoxelShape[3][3];
    private static final VoxelShape[][] COLLISIONS = new VoxelShape[3][3];

    static {
        // The outline covers the frames as well as the deck, so clicking an item picks its slot.
        VoxelShape outline = roughDisc(0, 14);
        VoxelShape collision = Shapes.or(roughDisc(0, 5), Block.box(1, 5, 1, 15, 16, 15));
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                // Cut to one block each: the server rejects clicks that land outside the block they target.
                OUTLINES[x + 1][z + 1] = cutToBlock(outline, x, z);
                COLLISIONS[x + 1][z + 1] = cutToBlock(collision, x, z);
            }
        }
    }

    private FrameLayout() {
    }

    /**
     * The angle of a slot around the drum, in degrees. South is 0. Slots run against the direction of
     * positive rotation, so that turning that way brings them past the viewer in order.
     */
    public static float slotAngle(int slot) {
        return -slot * STEP;
    }

    /** The angle of a side of the drum, on the same scale as {@link #slotAngle}. */
    public static int directionAngle(Direction side) {
        return (360 - Math.round(side.toYRot())) % 360;
    }

    /** The slot on the given side of the drum, once it has turned by an angle. */
    public static int slotFacing(Direction side, double drumAngle) {
        return Mth.positiveModulo((int) Math.round((drumAngle - directionAngle(side)) / STEP), ZoetropeBlockEntity.SLOTS);
    }

    /** The slot nearest to a point, for a drum that is standing still. */
    public static int slotAt(BlockPos center, Vec3 point) {
        double x = point.x - center.getX() - 0.5;
        double z = point.z - center.getZ() - 0.5;
        double angle = Math.toDegrees(Math.atan2(x, z));
        return Mth.positiveModulo((int) Math.round(-angle / STEP), ZoetropeBlockEntity.SLOTS);
    }

    /** The drum's angle in degrees. With the strobe on it only ever shows whole steps. */
    public static double drumAngle(double ticks, double rpm, boolean strobe) {
        double angle = ticks * rpm * 360 / 60 / 20;
        if (strobe)
            angle = Math.floor(angle / STEP) * STEP;
        return angle % 360;
    }

    /** One frame passes for each step of rotation. */
    public static double framesPerSecond(double rpm) {
        return Math.abs(rpm) * ZoetropeBlockEntity.SLOTS / 60;
    }

    public static VoxelShape outline(int x, int z) {
        return OUTLINES[x + 1][z + 1];
    }

    public static VoxelShape collision(int x, int z) {
        return COLLISIONS[x + 1][z + 1];
    }

    private static VoxelShape roughDisc(double minY, double maxY) {
        return Shapes.or(
            Block.box(-14, minY, -3, 30, maxY, 19),
            Block.box(-3, minY, -14, 19, maxY, 30),
            Block.box(-9, minY, -9, 25, maxY, 25));
    }

    private static VoxelShape cutToBlock(VoxelShape shape, int x, int z) {
        return Shapes.join(shape.move(-x, 0, -z), Shapes.block(), BooleanOp.AND).optimize();
    }
}
