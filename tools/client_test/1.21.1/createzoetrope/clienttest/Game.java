package createzoetrope.clienttest;

import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/** What the helper needs from the game that isn't the same in every version. */
final class Game {
    /** Whether items have components, instead of NBT. */
    static final boolean COMPONENTS = true;

    private Game() {
    }

    static void createWorld(Minecraft mc) {
        mc.createWorldOpenFlows().createFreshLevel("client-test",
            new LevelSettings("client-test", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(),
                WorldDataConfiguration.DEFAULT),
            new WorldOptions(1, false, false),
            registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT)
                .value().createWorldDimensions(),
            mc.screen);
    }

    static Screen screen(Minecraft mc) {
        return mc.screen;
    }

    static void closeScreen(Minecraft mc) {
        mc.setScreen(null);
    }

    /** The highest graphics setting, which draws everything see-through in another way. */
    static void improveTransparency(Minecraft mc, boolean on) {
        mc.options.graphicsMode().set(on ? GraphicsStatus.FABULOUS : GraphicsStatus.FANCY);
        mc.levelRenderer.allChanged();
    }
}
