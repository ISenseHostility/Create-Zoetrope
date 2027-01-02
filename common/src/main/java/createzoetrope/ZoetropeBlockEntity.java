package createzoetrope;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.simibubi.create.content.equipment.clipboard.ClipboardCloneable;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.utility.CreateLang;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;

public class ZoetropeBlockEntity extends KineticBlockEntity implements ClipboardCloneable {
    public static final int SLOTS = 12;

    static final String POSES_TAG = "Poses";
    /** The name vanilla uses, both here and in the other containers that are refused as frames. */
    private static final String ITEMS_TAG = "Items";
    private static final int MAP_SYNC_INTERVAL = 20;

    private final NonNullList<ItemStack> frames = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private final FramePose[] poses = new FramePose[SLOTS];
    /** Players who already have the images of any maps in here. */
    private final Set<UUID> sentMapsTo = new HashSet<>();
    /** Whether a machine changed a frame since the last tick. */
    private boolean framesChanged;
    private FrameContainer container;

    public ZoetropeBlockEntity(BlockPos pos, BlockState state) {
        super(CreateZoetrope.ZOETROPE_BE.get(), pos, state);
        Arrays.fill(poses, FramePose.DEFAULT);
    }

    public ItemStack getFrame(int slot) {
        return frames.get(slot);
    }

    public FramePose getPose(int slot) {
        return poses[slot];
    }

    public boolean isStrobing() {
        return getBlockState().getValue(ZoetropeBlock.POWERED);
    }

    /** Whether there is anything here worth keeping: items, or poses someone spent time on. */
    public boolean hasFrames() {
        return countFrames() > 0 || hasPoses();
    }

    /** How many of the slots have an item in them. */
    public int countFrames() {
        return (int) frames.stream().filter(stack -> !stack.isEmpty()).count();
    }

    private boolean hasPoses() {
        return Arrays.stream(poses).anyMatch(pose -> !pose.equals(FramePose.DEFAULT));
    }

    // Editing

    public void setFrame(int slot, ItemStack stack) {
        frames.set(slot, stack);
        sentMapsTo.clear();
        notifyUpdate();
    }

    /** Machines can change many frames at once, or try one out and put it back, so the players only hear of it on the next tick. */
    void setFrameByMachine(int slot, ItemStack stack) {
        frames.set(slot, stack);
        framesChanged();
    }

    /** The slots, for machines. */
    FrameContainer getContainer() {
        if (container == null)
            container = new FrameContainer(level, worldPosition);
        return container;
    }

    void framesChanged() {
        framesChanged = true;
        setChanged();
    }

    public void setPose(int slot, FramePose pose) {
        if (poses[slot].equals(pose))
            return;
        poses[slot] = pose;
        notifyUpdate();
    }

    /** Shows a pose on this client straight away, ahead of the server confirming it. */
    public void previewPose(int slot, FramePose pose) {
        poses[slot] = pose;
    }

    /** Never passes the click on, so that a miss can't place the block in the player's other hand. */
    InteractionResult useFrame(ItemStack held, Player player, InteractionHand hand, int slot) {
        ItemStack existing = getFrame(slot);
        if (held.isEmpty() ? existing.isEmpty() : ItemStack.isSameItemSameTags(held, existing))
            return InteractionResult.CONSUME;
        if (getSpeed() != 0)
            return refuse(player, "createzoetrope.message.stop_first");
        if (hasContents(held))
            return refuse(player, "createzoetrope.message.no_containers");
        if (level.isClientSide)
            return InteractionResult.SUCCESS;

        if (held.isEmpty()) {
            setFrame(slot, ItemStack.EMPTY);
            player.setItemInHand(hand, existing);
            playSound(SoundEvents.ITEM_FRAME_REMOVE_ITEM);
        } else {
            setFrame(slot, held.copyWithCount(1));
            if (!player.getAbilities().instabuild)
                held.shrink(1);
            if (!existing.isEmpty())
                player.getInventory().placeItemBackInInventory(existing);
            playSound(SoundEvents.ITEM_FRAME_ADD_ITEM);
        }
        return InteractionResult.SUCCESS;
    }

    /** Filled containers are refused, so zoetropes can't be nested inside each other without limit. */
    static boolean hasContents(ItemStack stack) {
        CompoundTag block = BlockItem.getBlockEntityData(stack);
        CompoundTag item = stack.getTag();
        return block != null && countFrames(block) > 0 || item != null && (countFrames(item) > 0
            // Create's packages and toolboxes keep their list of items one level deeper
            || countFrames(item.getCompound(ITEMS_TAG)) > 0 || countFrames(item.getCompound("Inventory")) > 0);
    }

    /** How many items are saved in a tag, be it from here or from another container. */
    static int countFrames(CompoundTag tag) {
        return tag.getList(ITEMS_TAG, Tag.TAG_COMPOUND).size();
    }

    private InteractionResult refuse(Player player, String message) {
        if (!level.isClientSide)
            player.displayClientMessage(Component.translatable(message).withStyle(ChatFormatting.RED), true);
        return InteractionResult.CONSUME;
    }

    private void playSound(SoundEvent sound) {
        level.playSound(null, worldPosition, sound, SoundSource.BLOCKS, 1, 1);
    }

    // Create's clipboard copies all of the poses at once. The items stay where they are.

    @Override
    public String getClipboardKey() {
        return CreateZoetrope.ID + ":zoetrope";
    }

    @Override
    public boolean writeToClipboard(CompoundTag tag, Direction side) {
        writePoses(tag);
        return true;
    }

    @Override
    public boolean readFromClipboard(CompoundTag tag, Player player, Direction side, boolean simulate) {
        if (!tag.contains(POSES_TAG) || !SetPosePacket.canEdit(player, worldPosition))
            return false;
        if (!simulate) {
            readPoses(tag);
            notifyUpdate();
        }
        return true;
    }

    // Maps: clients only know the image of a map they were sent, as item frames do

    @Override
    public void tick() {
        super.tick();
        if (framesChanged) {
            framesChanged = false;
            sentMapsTo.clear();
            notifyUpdate();
        }
        if (level instanceof ServerLevel serverLevel && serverLevel.getGameTime() % MAP_SYNC_INTERVAL == 0)
            sendMaps(serverLevel);
    }

    private void sendMaps(ServerLevel level) {
        if (frames.stream().allMatch(stack -> getMapId(stack) == null))
            return;
        List<ServerPlayer> watching = level.getChunkSource().chunkMap.getPlayers(new ChunkPos(worldPosition), false);
        Set<UUID> watchingIds = new HashSet<>();
        for (ServerPlayer player : watching) {
            watchingIds.add(player.getUUID());
            if (!sentMapsTo.add(player.getUUID()))
                continue;
            for (ItemStack stack : frames) {
                Integer id = getMapId(stack);
                MapItemSavedData data = MapItem.getSavedData(id, level);
                if (data != null)
                    player.connection.send(new ClientboundMapItemDataPacket(id, data.scale, data.locked, null,
                        new MapItemSavedData.MapPatch(0, 0, MapItem.IMAGE_WIDTH, MapItem.IMAGE_HEIGHT, data.colors.clone())));
            }
        }
        sentMapsTo.retainAll(watchingIds);
    }

    /** The number of the map in this stack, or null if it isn't one. */
    public static Integer getMapId(ItemStack stack) {
        return stack.getItem() instanceof MapItem ? MapItem.getMapId(stack) : null;
    }

    // Saving

    @Override
    protected void write(CompoundTag tag, boolean clientPacket) {
        super.write(tag, clientPacket);
        writeFrames(tag);
    }

    /** Leaves out what there is nothing of, so that emptied zoetropes stack with new ones. The loot table relies on it. */
    private void writeFrames(CompoundTag tag) {
        ContainerHelper.saveAllItems(tag, frames, false);
        if (hasPoses())
            writePoses(tag);
    }

    /** What Create's schematics keep: the poses, but not the items, or building one would copy them. */
    @Override
    public void writeSafe(CompoundTag tag) {
        super.writeSafe(tag);
        if (hasPoses())
            writePoses(tag);
    }

    private void writePoses(CompoundTag tag) {
        FramePose.CODEC.listOf().encodeStart(NbtOps.INSTANCE, Arrays.asList(poses))
            .result().ifPresent(list -> tag.put(POSES_TAG, list));
    }

    private void readPoses(CompoundTag tag) {
        List<FramePose> list = FramePose.CODEC.listOf()
            .parse(NbtOps.INSTANCE, tag.getList(POSES_TAG, Tag.TAG_COMPOUND)).result().orElse(List.of());
        for (int slot = 0; slot < SLOTS; slot++)
            poses[slot] = slot < list.size() ? list.get(slot) : FramePose.DEFAULT;
    }

    @Override
    protected void read(CompoundTag tag, boolean clientPacket) {
        super.read(tag, clientPacket);
        Collections.fill(frames, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, frames);
        readPoses(tag);
        sentMapsTo.clear();
    }

    /** This zoetrope as an item, with its frames still inside. */
    public ItemStack asItem() {
        ItemStack stack = new ItemStack(CreateZoetrope.ZOETROPE_ITEM.get());
        if (hasFrames())
            writeFrames(stack.getOrCreateTagElement(BlockItem.BLOCK_ENTITY_TAG));
        return stack;
    }

    // Display

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CreateLang.builder().add(Component.translatable("createzoetrope.goggles.header")).forGoggles(tooltip);
        CreateLang.builder().add(Component.translatable("createzoetrope.goggles.frames", countFrames(), SLOTS))
            .style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
        CreateLang.builder().add(Component.translatable("createzoetrope.goggles.rate",
                String.format("%.1f", FrameLayout.framesPerSecond(getSpeed()))))
            .style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }

    @Override
    protected AABB createRenderBoundingBox() {
        // The drum is three blocks wide, and raised frames can stick out of the top
        return new AABB(worldPosition).inflate(1, 0, 1).expandTowards(0, 1, 0);
    }
}
