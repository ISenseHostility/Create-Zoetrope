package createzoetrope;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.equipment.clipboard.ClipboardCloneable;
import com.simibubi.create.content.equipment.toolbox.ToolboxInventory;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.foundation.utility.CreateLang;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.AABB;

public class ZoetropeBlockEntity extends KineticBlockEntity implements ClipboardCloneable {
    public static final int SLOTS = 12;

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
    ItemInteractionResult useFrame(ItemStack held, Player player, InteractionHand hand, int slot) {
        ItemStack existing = getFrame(slot);
        if (held.isEmpty() ? existing.isEmpty() : ItemStack.isSameItemSameComponents(held, existing))
            return ItemInteractionResult.CONSUME;
        if (getSpeed() != 0)
            return refuse(player, "createzoetrope.message.stop_first");
        if (hasContents(held))
            return refuse(player, "createzoetrope.message.no_containers");
        if (level.isClientSide)
            return ItemInteractionResult.SUCCESS;

        if (held.isEmpty()) {
            setFrame(slot, ItemStack.EMPTY);
            player.setItemInHand(hand, existing);
            playSound(SoundEvents.ITEM_FRAME_REMOVE_ITEM);
        } else {
            setFrame(slot, held.consumeAndReturn(1, player));
            if (!existing.isEmpty())
                player.getInventory().placeItemBackInInventory(existing);
            playSound(SoundEvents.ITEM_FRAME_ADD_ITEM);
        }
        return ItemInteractionResult.SUCCESS;
    }

    /** Filled containers are refused, so zoetropes can't be nested inside each other without limit. */
    static boolean hasContents(ItemStack stack) {
        ToolboxInventory toolbox = stack.get(AllDataComponents.TOOLBOX_INVENTORY);
        return Stream.of(DataComponents.CONTAINER, AllDataComponents.PACKAGE_CONTENTS)
                .anyMatch(type -> stack.getOrDefault(type, ItemContainerContents.EMPTY).nonEmptyStream().findAny().isPresent())
            || toolbox != null && IntStream.range(0, toolbox.getSlots()).anyMatch(slot -> !toolbox.getStackInSlot(slot).isEmpty())
            || !stack.getOrDefault(DataComponents.BUNDLE_CONTENTS, BundleContents.EMPTY).isEmpty();
    }

    private ItemInteractionResult refuse(Player player, String message) {
        if (!level.isClientSide)
            player.displayClientMessage(Component.translatable(message).withStyle(ChatFormatting.RED), true);
        return ItemInteractionResult.CONSUME;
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
    public boolean writeToClipboard(HolderLookup.Provider registries, CompoundTag tag, Direction side) {
        writePoses(tag);
        return true;
    }

    @Override
    public boolean readFromClipboard(HolderLookup.Provider registries, CompoundTag tag, Player player, Direction side,
                                     boolean simulate) {
        if (!tag.contains("Poses") || !SetPosePayload.canEdit(player, worldPosition))
            return false;
        if (!simulate) {
            setPoses(readPoses(tag));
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
        if (frames.stream().noneMatch(stack -> stack.has(DataComponents.MAP_ID)))
            return;
        List<ServerPlayer> watching = level.getChunkSource().chunkMap.getPlayers(new ChunkPos(worldPosition), false);
        Set<UUID> watchingIds = new HashSet<>();
        for (ServerPlayer player : watching) {
            watchingIds.add(player.getUUID());
            if (!sentMapsTo.add(player.getUUID()))
                continue;
            for (ItemStack stack : frames) {
                MapId id = stack.get(DataComponents.MAP_ID);
                MapItemSavedData data = MapItem.getSavedData(id, level);
                if (data != null)
                    player.connection.send(new ClientboundMapItemDataPacket(id, data.scale, data.locked, null,
                        new MapItemSavedData.MapPatch(0, 0, MapItem.IMAGE_WIDTH, MapItem.IMAGE_HEIGHT, data.colors.clone())));
            }
        }
        sentMapsTo.retainAll(watchingIds);
    }

    // Saving

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        ContainerHelper.saveAllItems(tag, frames, registries);
        writePoses(tag);
    }

    /** What Create's schematics keep: the poses, but not the items, or building one would copy them. */
    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeSafe(tag, registries);
        writePoses(tag);
    }

    private void writePoses(CompoundTag tag) {
        FramePose.CODEC.listOf().encodeStart(NbtOps.INSTANCE, Arrays.asList(poses))
            .ifSuccess(list -> tag.put("Poses", list));
    }

    private static List<FramePose> readPoses(CompoundTag tag) {
        return FramePose.CODEC.listOf().parse(NbtOps.INSTANCE, tag.get("Poses")).result().orElse(List.of());
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        Collections.fill(frames, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, frames, registries);
        setPoses(readPoses(tag));
        sentMapsTo.clear();
    }

    private void setPoses(List<FramePose> list) {
        for (int slot = 0; slot < SLOTS; slot++)
            poses[slot] = slot < list.size() ? list.get(slot) : FramePose.DEFAULT;
    }

    /** This zoetrope as an item, with its frames still inside. */
    public ItemStack asItem() {
        ItemStack stack = new ItemStack(CreateZoetrope.ZOETROPE_ITEM.get());
        stack.applyComponents(collectComponents());
        return stack;
    }

    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        // Left out when there is nothing to keep, so that emptied zoetropes stack with new ones
        if (countFrames() > 0)
            components.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(frames));
        if (hasPoses())
            components.set(CreateZoetrope.POSES.get(), new ArrayList<>(Arrays.asList(poses)));
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput components) {
        super.applyImplicitComponents(components);
        components.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(frames);
        setPoses(components.getOrDefault(CreateZoetrope.POSES.get(), List.of()));
    }

    @Override
    @SuppressWarnings("deprecation")
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("Items");
        tag.remove("Poses");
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
