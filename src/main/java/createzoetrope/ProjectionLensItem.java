package createzoetrope;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** Clicking a zoetrope with a lens fits it to the middle of the side that was clicked. */
public class ProjectionLensItem extends BlockItem {
    public ProjectionLensItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos clicked = context.replacingClickedOnBlock()
            ? context.getClickedPos()
            : context.getClickedPos().relative(context.getClickedFace().getOpposite());
        BlockPos center = ZoetropeBlock.centerAt(level, clicked);
        if (center == null)
            return context;
        Vec3 offset = context.getClickLocation().subtract(Vec3.atCenterOf(center));
        Direction side = Direction.getApproximateNearest(offset.x, 0, offset.z);
        BlockPos pos = ProjectionLensBlock.besideZoetrope(center, side);
        return level.getBlockState(pos).canBeReplaced(context) ? BlockPlaceContext.at(context, pos, side) : null;
    }
}
