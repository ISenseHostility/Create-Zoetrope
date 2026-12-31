package createzoetrope.forge;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.SortedSet;
import java.util.function.Supplier;

import createzoetrope.CreateZoetrope;
import createzoetrope.Platform;
import createzoetrope.SetPosePacket;
import createzoetrope.ZoetropeEdgeBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.DeferredRegister;

public class ForgePlatform implements Platform {
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(SetPosePacket.ID,
        () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);

    private static final Map<Registry<?>, DeferredRegister<?>> REGISTERS = new HashMap<>();

    /** Everything has to go through {@link #register} before this. */
    static void init(IEventBus modBus) {
        REGISTERS.values().forEach(register -> register.register(modBus));
        CHANNEL.registerMessage(0, SetPosePacket.class, SetPosePacket::write, SetPosePacket::read, ForgePlatform::handle,
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    private static void handle(SetPosePacket packet, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> packet.handle(context.get().getSender()));
        context.get().setPacketHandled(true);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Supplier<T> register(Registry<? super T> registry, String name, Supplier<T> factory) {
        DeferredRegister<T> register = (DeferredRegister<T>) REGISTERS.computeIfAbsent(registry,
            key -> DeferredRegister.create(key.key(), CreateZoetrope.ID));
        return register.register(name, factory);
    }

    @Override
    public ZoetropeEdgeBlock createEdge(BlockBehaviour.Properties properties) {
        return new SlotAccess.EdgeBlock(properties);
    }

    @Override
    public double getReach(Player player) {
        return player.getBlockReach();
    }

    @Override
    public void sendToServer(SetPosePacket packet) {
        CHANNEL.sendToServer(packet);
    }

    @Override
    public int getBreakProgress(BlockPos pos) {
        SortedSet<BlockDestructionProgress> blows = Minecraft.getInstance().levelRenderer.destructionProgress.get(pos.asLong());
        return blows == null || blows.isEmpty() ? -1 : blows.last().getProgress();
    }
}
