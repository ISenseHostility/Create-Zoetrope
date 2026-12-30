package createzoetrope.clienttest;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

/** NeoForge allows several classes like this for one mod, so the helper needs no metadata of its own. */
@Mod(value = "createzoetrope", dist = Dist.CLIENT)
public class NeoForgeEntry {
    public NeoForgeEntry() {
        ClientTest.start();
    }
}
