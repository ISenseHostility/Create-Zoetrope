package createzoetrope.fabric;

import createzoetrope.CreateZoetrope;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.minecraft.gametest.framework.GameTestRegistry;

/** Create's own tests get registered along with ours, and this version of Fabric has no option to leave them out. */
public class FabricTests implements DedicatedServerModInitializer {
    @Override
    public void onInitializeServer() {
        GameTestRegistry.getAllTestFunctions().removeIf(test -> !test.getStructureName().startsWith(CreateZoetrope.ID + ":"));
    }
}
