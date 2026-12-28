package createzoetrope.client;

import org.jspecify.annotations.Nullable;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.SubmitNodeCollector;

/** The parts of the game that moved in 26.2. */
final class VersionSpecific {
    private VersionSpecific() {
    }

    static @Nullable Screen currentScreen() {
        return Minecraft.getInstance().gui.screen();
    }

    static void openScreen(Screen screen) {
        Minecraft.getInstance().gui.setScreen(screen);
    }

    static boolean isHudHidden() {
        return Minecraft.getInstance().gui.hud.isHidden();
    }

    /** Draws lines in place of the block outline. */
    static void drawOutline(LevelRenderContext context, SubmitNodeCollector.CustomGeometryRenderer lines) {
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), OutlineType.get(), lines);
    }
}
