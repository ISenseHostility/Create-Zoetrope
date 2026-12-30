package createzoetrope.fabric;

import java.util.SortedSet;
import java.util.function.Supplier;

import com.jamieswhiteshirt.reachentityattributes.ReachEntityAttributes;

import createzoetrope.CreateZoetrope;
import createzoetrope.Platform;
import createzoetrope.SetPosePacket;
import createzoetrope.fabric.mixin.LevelRendererAccessor;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.world.entity.player.Player;

public class FabricPlatform implements Platform {
    @Override
    public <T> Supplier<T> register(Registry<? super T> registry, String name, Supplier<T> factory) {
        T value = Registry.register(registry, CreateZoetrope.id(name), factory.get());
        return () -> value;
    }

    /** Create Fabric comes with the library that its extendable grip uses for this. */
    @Override
    public double getReach(Player player) {
        return ReachEntityAttributes.getReachDistance(player, player.isCreative() ? 5 : 4.5);
    }

    @Override
    public void sendToServer(SetPosePacket packet) {
        FriendlyByteBuf buffer = PacketByteBufs.create();
        packet.write(buffer);
        ClientPlayNetworking.send(SetPosePacket.ID, buffer);
    }

    @Override
    public int getBreakProgress(BlockPos pos) {
        SortedSet<BlockDestructionProgress> blows = ((LevelRendererAccessor) Minecraft.getInstance().levelRenderer)
            .createzoetrope$getDestructionProgress().get(pos.asLong());
        return blows == null || blows.isEmpty() ? -1 : blows.last().getProgress();
    }
}
