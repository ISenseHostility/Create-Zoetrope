package createzoetrope;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Sent by the wrench screen to pose one frame. */
public record SetPosePayload(BlockPos pos, int slot, FramePose pose) implements CustomPacketPayload {
    public static final Type<SetPosePayload> TYPE = new Type<>(CreateZoetrope.id("set_pose"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SetPosePayload> STREAM_CODEC = StreamCodec.composite(
        BlockPos.STREAM_CODEC, SetPosePayload::pos,
        ByteBufCodecs.VAR_INT, SetPosePayload::slot,
        FramePose.STREAM_CODEC, SetPosePayload::pose,
        SetPosePayload::new);

    /** The centre can be further away than the edge the player actually clicked. */
    private static final double EXTRA_REACH = 3;

    @Override
    public Type<SetPosePayload> type() {
        return TYPE;
    }

    void handle(IPayloadContext context) {
        Player player = context.player();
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
            && player.canInteractWithBlock(pos, EXTRA_REACH);
    }
}
