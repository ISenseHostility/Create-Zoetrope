package createzoetrope.clienttest;

import java.lang.reflect.Method;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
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
            new LevelSettings("client-test", GameType.CREATIVE,
                new LevelSettings.DifficultySettings(Difficulty.PEACEFUL, false, false), true,
                WorldDataConfiguration.DEFAULT),
            new WorldOptions(1, false, false),
            registries -> registries.lookupOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT)
                .value().createWorldDimensions(),
            screen(mc));
    }

    /** Screens moved from Minecraft to Gui in 26.2. */
    static Screen screen(Minecraft mc) {
        try {
            try {
                return (Screen) Minecraft.class.getField("screen").get(mc);
            } catch (NoSuchFieldException e) {
                return (Screen) mc.gui.getClass().getMethod("screen").invoke(mc.gui);
            }
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static void closeScreen(Minecraft mc) {
        try {
            Object owner = mc;
            Method method;
            try {
                method = Minecraft.class.getMethod("setScreen", Screen.class);
            } catch (NoSuchMethodException e) {
                owner = mc.gui;
                method = owner.getClass().getMethod("setScreen", Screen.class);
            }
            method.invoke(owner, (Object) null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The option that draws everything see-through in another way. */
    static void improveTransparency(Minecraft mc, boolean on) {
        mc.options.improvedTransparency().set(on);
    }
}
