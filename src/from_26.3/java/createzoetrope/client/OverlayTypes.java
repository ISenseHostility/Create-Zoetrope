package createzoetrope.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.ModelBakery;

/** How the game draws block outlines and cracks. Its "improved transparency" option has types of its own since 26.3. */
final class OverlayTypes {
    private OverlayTypes() {
    }

    /** The game crashes on the usual lines while the option is on. */
    static RenderType outline() {
        return isTransparencyImproved() ? RenderTypes.linesTranslucentNoDepthWrite() : RenderTypes.linesTranslucent();
    }

    /** The usual cracks turn into grey spots while the option is on. */
    static RenderType cracks(int progress) {
        return (isTransparencyImproved() ? ModelBakery.DESTROY_TYPES_OIT : ModelBakery.DESTROY_TYPES).get(progress);
    }

    private static boolean isTransparencyImproved() {
        return Minecraft.getInstance().gameRenderer.useImprovedTransparency();
    }
}
