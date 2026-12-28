package createzoetrope;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Sent by the wrench screen to pose one frame. */
public record SetPosePacket(BlockPos pos, int slot, FramePose pose) {
    public static final ResourceLocation ID = CreateZoetrope.id("set_pose");

    /** The centre can be further away than the edge the player actually clicked. */
    private static final double EXTRA_REACH = 3;

    public static SetPosePacket read(FriendlyByteBuf buffer) {
        return new SetPosePacket(buffer.readBlockPos(), buffer.readVarInt(),
            new FramePose(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()));
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeBlockPos(pos).writeVarInt(slot);
        buffer.writeVarInt(pose.height()).writeVarInt(pose.tilt()).writeVarInt(pose.turn());
    }

    /** Runs on the server. The player is the one who sent it. */
    public void handle(Player player) {
        if (slot < 0 || slot >= ZoetropeBlockEntity.SLOTS || !canEdit(player, pos))
            return;
        if (player.level().getBlockEntity(pos) instanceof ZoetropeBlockEntity zoetrope)
            zoetrope.setPose(slot, pose);
    }

    public static boolean canEdit(Player player, BlockPos pos) {
        return !player.isSpectator()
            && player.mayBuild()
            && player.level().isLoaded(pos)
            && player.level().mayInteract(player, pos)
            && player.getEyePosition().closerThan(Vec3.atCenterOf(pos), Platform.INSTANCE.getReach(player) + EXTRA_REACH);
    }
}
