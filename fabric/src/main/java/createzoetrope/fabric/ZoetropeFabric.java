package createzoetrope.fabric;

import com.simibubi.create.content.equipment.clipboard.ClipboardValueSettingsHandler;

import createzoetrope.CreateZoetrope;
import createzoetrope.SetPosePacket;
import createzoetrope.ZoetropeEdgeBlock;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;

public class ZoetropeFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        CreateZoetrope.register();
        CreateZoetrope.setup();
        ItemGroupEvents.modifyEntriesEvent(CreateZoetrope.CREATIVE_TAB)
            .register(entries -> CreateZoetrope.fillCreativeTab(entries::accept));
        ServerPlayNetworking.registerGlobalReceiver(SetPosePacket.ID, (server, player, handler, buffer, response) -> {
            SetPosePacket packet = SetPosePacket.read(buffer);
            server.execute(() -> packet.handle(player));
        });

        // Create only looks at the block that was clicked, and most slots are on an edge
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            BlockPos center = ZoetropeEdgeBlock.centerOfEdge(level, hit.getBlockPos());
            return center == null ? InteractionResult.PASS
                : ClipboardValueSettingsHandler.rightClickToCopy(player, level, hand, hit.withPosition(center));
        });
        AttackBlockCallback.EVENT.register((player, level, hand, pos, side) -> {
            BlockPos center = ZoetropeEdgeBlock.centerOfEdge(level, pos);
            return center == null ? InteractionResult.PASS
                : ClipboardValueSettingsHandler.leftClickToPaste(player, level, hand, center, side);
        });
    }
}
