package createzoetrope;

import java.util.Locale;

import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;

/** Where a lens throws its picture. Up and down, a mirror in front of the lens bends the light. */
public enum LensAim implements StringRepresentable {
    AHEAD, UP, DOWN;

    /** Which way the light goes, for a lens that faces a side. */
    public Direction bend(Direction facing) {
        return switch (this) {
            case AHEAD -> facing;
            case UP -> Direction.UP;
            case DOWN -> Direction.DOWN;
        };
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
