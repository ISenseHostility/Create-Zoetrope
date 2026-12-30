package createzoetrope.client;

import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.ModelBakery;

/** How the game draws block outlines and cracks. */
final class OverlayTypes {
    private OverlayTypes() {
    }

    static RenderType outline() {
        return RenderTypes.linesTranslucent();
    }

    static RenderType cracks(int progress) {
        return ModelBakery.DESTROY_TYPES.get(progress);
    }
}
