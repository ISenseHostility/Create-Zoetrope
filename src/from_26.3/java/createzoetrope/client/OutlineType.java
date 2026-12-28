package createzoetrope.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** How the game draws block outlines. */
final class OutlineType {
    private OutlineType() {
    }

    /** Since 26.3 the game crashes on the usual lines while its "improved transparency" option is on. */
    static RenderType get() {
        return Minecraft.getInstance().gameRenderer.useImprovedTransparency()
            ? RenderTypes.linesTranslucentNoDepthWrite() : RenderTypes.linesTranslucent();
    }
}
