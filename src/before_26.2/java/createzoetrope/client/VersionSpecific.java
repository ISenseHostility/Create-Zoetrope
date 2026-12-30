package createzoetrope.client;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.SortedSet;

import org.jspecify.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.server.level.BlockDestructionProgress;

/** The parts of the game that moved in 26.2, as they were before. */
final class VersionSpecific {
    /** Private until 26.2, which has a method for it. */
    private static final VarHandle DESTRUCTION_PROGRESS;

    static {
        try {
            DESTRUCTION_PROGRESS = MethodHandles.privateLookupIn(LevelRenderer.class, MethodHandles.lookup())
                .findVarHandle(LevelRenderer.class, "destructionProgress", Long2ObjectMap.class);
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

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

    /** The blocks that are being broken, by position. */
    @SuppressWarnings("unchecked")
    static Long2ObjectMap<SortedSet<BlockDestructionProgress>> destructionProgress(ClientLevel level) {
        return (Long2ObjectMap<SortedSet<BlockDestructionProgress>>)
            DESTRUCTION_PROGRESS.get(Minecraft.getInstance().levelRenderer);
    }

    /** Draws lines in place of the block outline, which is drawn on the spot here instead of being submitted. */
    static void drawOutline(LevelRenderContext context, SubmitNodeCollector.CustomGeometryRenderer lines) {
        lines.render(context.poseStack().last(), context.bufferSource().getBuffer(RenderTypes.lines()));
    }
}
