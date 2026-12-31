package createzoetrope;

import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * The slots of a zoetrope, as hoppers and funnels see them. The same rules apply as by hand: one item in each slot, no
 * filled containers, and only while the drum stands still.
 *
 * <p>It looks for the zoetrope each time, because funnels hold on to this after the zoetrope is gone.
 */
public record FrameContainer(Level level, BlockPos center) implements WorldlyContainer {
    private static final int[] SLOTS = IntStream.range(0, ZoetropeBlockEntity.SLOTS).toArray();

    /** Always the same one for the same zoetrope, or Fabric's way of moving items ignores it. */
    static FrameContainer at(Level level, BlockPos center) {
        return level.isLoaded(center) && level.getBlockEntity(center) instanceof ZoetropeBlockEntity zoetrope
            ? zoetrope.getContainer() : new FrameContainer(level, center);
    }

    private @Nullable ZoetropeBlockEntity zoetrope() {
        return level.isLoaded(center) && level.getBlockEntity(center) instanceof ZoetropeBlockEntity zoetrope ? zoetrope : null;
    }

    @Override
    public int[] getSlotsForFace(Direction side) {
        return SLOTS;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        ZoetropeBlockEntity zoetrope = zoetrope();
        return zoetrope != null && zoetrope.getSpeed() == 0 && zoetrope.getFrame(slot).isEmpty()
            && !ZoetropeBlockEntity.hasContents(stack);
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        return canPlaceItem(slot, stack);
    }

    /** Not from below, or a hopper that happens to be under the rim would empty it. */
    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) {
        ZoetropeBlockEntity zoetrope = zoetrope();
        return side != Direction.DOWN && zoetrope != null && zoetrope.getSpeed() == 0;
    }

    @Override
    public int getContainerSize() {
        return SLOTS.length;
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        ZoetropeBlockEntity zoetrope = zoetrope();
        return zoetrope == null || zoetrope.countFrames() == 0;
    }

    @Override
    public ItemStack getItem(int slot) {
        ZoetropeBlockEntity zoetrope = zoetrope();
        return zoetrope == null ? ItemStack.EMPTY : zoetrope.getFrame(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount) {
        ItemStack taken = getItem(slot).split(amount);
        if (!taken.isEmpty())
            setChanged();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack taken = getItem(slot);
        setItem(slot, ItemStack.EMPTY);
        return taken;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        ZoetropeBlockEntity zoetrope = zoetrope();
        if (zoetrope != null)
            zoetrope.setFrameByMachine(slot, stack);
    }

    @Override
    public void setChanged() {
        ZoetropeBlockEntity zoetrope = zoetrope();
        if (zoetrope != null)
            zoetrope.framesChanged();
    }

    @Override
    public boolean stillValid(Player player) {
        return false;
    }

    @Override
    public void clearContent() {
        for (int slot : SLOTS)
            setItem(slot, ItemStack.EMPTY);
    }
}
