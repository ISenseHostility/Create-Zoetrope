package createzoetrope.client;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** How the game draws block outlines. */
final class OutlineType {
    private OutlineType() {
    }

    static RenderType get() {
        return RenderTypes.linesTranslucent();
    }
}
