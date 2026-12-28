package createzoetrope.client;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/** The parts of the game that moved in 26.2, as they were before. */
final class VersionSpecific {
    private VersionSpecific() {
    }

    static @Nullable Screen currentScreen() {
        return Minecraft.getInstance().screen;
    }

    static void openScreen(Screen screen) {
        Minecraft.getInstance().setScreen(screen);
    }

    static boolean isHudHidden() {
        return Minecraft.getInstance().options.hideGui;
    }

    /** Draws lines in place of the block outline, which is drawn on the spot here instead of being submitted. */
    static void drawOutline(LevelRenderContext context, SubmitNodeCollector.CustomGeometryRenderer lines) {
        lines.render(context.poseStack().last(), context.bufferSource().getBuffer(RenderTypes.lines()));
    }
}
