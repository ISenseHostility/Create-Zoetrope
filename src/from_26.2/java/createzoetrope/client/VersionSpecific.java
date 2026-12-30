package createzoetrope.client;

import java.util.SortedSet;

import org.jspecify.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.server.level.BlockDestructionProgress;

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

    /** The blocks that are being broken, by position. */
    static Long2ObjectMap<SortedSet<BlockDestructionProgress>> destructionProgress(ClientLevel level) {
        return level.destructionProgress();
    }

    /** Draws lines in place of the block outline. */
    static void drawOutline(LevelRenderContext context, SubmitNodeCollector.CustomGeometryRenderer lines) {
        context.submitNodeCollector().submitCustomGeometry(context.poseStack(), OverlayTypes.outline(), lines);
    }
}
