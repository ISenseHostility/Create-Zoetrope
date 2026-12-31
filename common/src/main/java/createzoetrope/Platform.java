package createzoetrope;

import java.util.ServiceLoader;
import java.util.function.Supplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockBehaviour;

/** What the game leaves up to the mod loader. There is one implementation each for Forge and Fabric. */
public interface Platform {
    Platform INSTANCE = ServiceLoader.load(Platform.class, Platform.class.getClassLoader()).findFirst().orElseThrow();

    /** Registers something under this mod's ID. The result can't be used until registration is done. */
    <T> Supplier<T> register(Registry<? super T> registry, String name, Supplier<T> factory);

    /** Funnels only find the slots on Forge if the edges have something extra. */
    default ZoetropeEdgeBlock createEdge(BlockBehaviour.Properties properties) {
        return new ZoetropeEdgeBlock(properties);
    }

    /** How far away the player can use blocks, including any extra reach from items. */
    double getReach(Player player);

    void sendToServer(SetPosePacket packet);

    /** How far a block is towards being broken, from 0 to 9, or -1 if it isn't. Only on the client. */
    int getBreakProgress(BlockPos pos);
}
