package createzoetrope.clienttest;

import java.awt.image.BufferedImage;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import javax.imageio.ImageIO;

import createzoetrope.FrameLayout;
import createzoetrope.FramePose;
import createzoetrope.LensAim;
import createzoetrope.ProjectionLensBlockEntity;
import createzoetrope.ZoetropeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Plays the game on a thread of its own: it builds with commands, but clicks and types through the X server, like a
 * player would. It waits for things to happen instead of for a fixed time wherever it can.
 */
public final class ClientTest implements Runnable {
    private static final int GROUND = -60;
    private static final int DRUM = GROUND + 1;
    private static final long PATIENCE = 60_000;
    private static final int LEFT = 1;
    private static final int RIGHT = 3;
    /** The size of the window, and of a pixel in its screens. */
    private static final int WIDTH = 1280;
    private static final int HEIGHT = 720;
    private static final int GUI_SCALE = 2;

    /** Everything a frame can look like: flat items, blocks, mob heads, a map and an empty slot. */
    private static final String[] FRAMES = {"slime_ball", "creeper_head", "stone", "filled_map", "diamond_sword", null,
        "oak_log", "skeleton_skull", "filled_map", "apple", null, "glass"};

    private final Minecraft mc = Minecraft.getInstance();
    private final Path out = Path.of(System.getenv("CLIENT_TEST_OUT"));

    private ClientTest() {
    }

    static void start() {
        Thread thread = new Thread(new ClientTest(), "client-test");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void run() {
        try {
            until("the title screen", () -> Game.screen(mc) instanceof TitleScreen);
            sleep(2000);
            client(() -> Game.createWorld(mc));
            until("the world", () -> mc.player != null && mc.level != null && Game.screen(mc) == null);
            for (String rule : new String[] {"sendCommandFeedback", "send_command_feedback", "doDaylightCycle",
                "advance_time", "doWeatherCycle", "advance_weather"})
                command("gamerule " + rule + " false");
            command("time set noon");
            xdotool("search", "--sync", "--onlyvisible", "--name", "Minecraft", "windowfocus");
            switch (System.getenv("CLIENT_TEST_MODE")) {
                case "bench" -> bench();
                case "light" -> {
                    drawMap();
                    aims();
                    coloredLight();
                    steadyLight();
                }
                case "screen" -> {
                    drawMap();
                    screens();
                }
                case "ponder" -> tooltipsAndPonder();
                default -> play();
            }
            print("finished");
        } catch (Throwable e) {
            print("FAILED " + e);
            e.printStackTrace();
            try {
                shot("failure");
            } catch (Exception ignored) {
                // the first problem is the one that counts
            }
        }
        client(mc::stop);
        sleep(30_000);
        Runtime.getRuntime().halt(1);
    }

    private void play() throws Exception {
        drawMap();
        framesByHand();
        wrenchScreen();
        lensAndValuePanel();
        breakAndPlace();
        clipboard();
        drums();
        machines();
        projections();
        aims();
        coloredLight();
        steadyLight();
        screens();
        goggles();
        tooltipsAndPonder();
        transparency();
    }

    // What to do in the game

    private static final BlockPos HAND = new BlockPos(0, DRUM, 0);
    private static final double[] BESIDE_HAND = {0.5, GROUND + 1, 3.7};

    /** The first map of the world gets number 0, and shows whatever is around here. */
    private void drawMap() throws Exception {
        command("fill -64 -61 -64 -1 -61 -1 minecraft:red_concrete");
        command("fill 0 -61 0 63 -61 63 minecraft:blue_concrete");
        command("fill 0 -61 -64 63 -61 -1 minecraft:yellow_concrete");
        // The new map replaces the empty one in the hand, and only fills up while it is there
        command("gamemode survival @a");
        hold("minecraft:map");
        stand(0.5, GROUND, 8.5, 0, -30);
        // This is the first click in a new world, and one can get lost while that is still loading
        for (int tries = 0; tries < 10 && !client(() -> heldName().equals("minecraft:filled_map")); tries++) {
            click(RIGHT);
            sleep(1000);
        }
        until("a map", () -> heldName().equals("minecraft:filled_map"));
        sleep(4000);
    }

    private void framesByHand() throws Exception {
        command("gamemode survival @a");
        command("fill -4 -60 3 4 -60 6 minecraft:stone");
        command("setblock 0 -60 0 create:andesite_casing");
        hold("createzoetrope:zoetrope");
        aim(BESIDE_HAND, new Vec3(0.5, DRUM, 0.5));
        click(RIGHT);
        check("a Zoetrope is placed by hand", () -> drum(HAND) != null && heldName().equals("minecraft:air"));

        hold("minecraft:apple 2");
        aimAtSlot(0);
        click(RIGHT);
        check("a frame is put in", () -> frame(HAND, 0).equals("minecraft:apple") && count("minecraft:apple") == 1);
        hold("minecraft:stick");
        click(RIGHT);
        check("a frame is swapped", () -> frame(HAND, 0).equals("minecraft:stick") && count("minecraft:apple") == 1
            && count("minecraft:stick") == 0);
        command("clear @a");
        click(RIGHT);
        check("a frame is taken out", () -> frame(HAND, 0).equals("minecraft:air") && heldName().equals("minecraft:stick"));
        command("clear @a");
        command("data merge block 0 " + DRUM + " 0 {Items:" + items() + "}");
        until("the frames", () -> frame(HAND, 0).equals("minecraft:slime_ball"));
    }

    private void wrenchScreen() throws Exception {
        hold("create:wrench");
        aimAtSlot(1);
        shot("slot-highlighted");
        click(RIGHT);
        check("the wrench opens a screen", () -> screenIs("PoseScreen"));
        // Halfway along the slider for the height, which goes up to 16
        clickAt(640 - 158 + 75, 157);
        check("a slider raises the frame", () -> drum(HAND).getPose(1).height() == 8);
        clickAt(640 - 158 + 75, 179);
        type("Right");
        type("Right");
        check("the arrow keys tilt it", () -> drum(HAND).getPose(1).tilt() == 10);
        shot("wrench-screen");
        // The button for the next frame, then Done
        clickAt(640 - 8 - 18, 133);
        clickAt(640 - 158 + 75, 157);
        check("the next frame is posed too", () -> drum(HAND).getPose(2).height() == 8 && drum(HAND).getPose(1).height() == 8);
        clickAt(640 - 48, 225);
        check("the wrench screen closes", () -> Game.screen(mc) == null);
    }

    private void lensAndValuePanel() throws Exception {
        BlockPos pos = HAND.offset(0, 0, 2);
        hold("createzoetrope:projection_lens");
        aimAtSlot(0);
        click(RIGHT);
        check("a lens is fitted to the side", () -> lens(pos) != null && lens(pos).getZoetrope() != null
            && drum(HAND).isStrobing() && heldName().equals("minecraft:air"));

        aim(BESIDE_HAND, new Vec3(0.5, DRUM + 13.9 / 16, 2.5));
        sleep(500);
        shot("value-panel-closed");
        xdotool("mousedown", "" + RIGHT);
        check("the value panel opens", () -> screenIs("ValueSettingsScreen"));
        sleep(500);
        int before = client(() -> lens(pos).getSize());
        xdotool("mousemove_relative", "--", "60", "0");
        sleep(500);
        shot("value-panel");
        xdotool("mouseup", "" + RIGHT);
        check("the value panel changes the size", () -> before == 3 && server(() -> serverLens(pos).getSize()) > 3
            && lens(pos).getSize() > 3);
        until("the value panel to close", () -> Game.screen(mc) == null);
    }

    private void breakAndPlace() throws Exception {
        String before = client(() -> contents(drum(HAND)));
        command("clear @a");
        aimAtSlot(2);
        shot("before-breaking");
        xdotool("mousedown", "" + LEFT);
        sleep(1500);
        shot("breaking");
        until("the Zoetrope to break", () -> drum(HAND) == null);
        xdotool("mouseup", "" + LEFT);
        // The far side of the rim, away from the hand and from what flies off
        double changed = difference("before-breaking", "breaking", 1040, 460, 60, 110);
        check("cracks show while it is being broken (" + Math.round(changed * 100) + "% of the rim)", () -> changed > 0.05);
        // It can roll off to any side
        command("execute as @a at @e[type=item,nbt={Item:{id:\"createzoetrope:zoetrope\"}},limit=1] run tp @s ~ ~ ~");
        check("a broken Zoetrope can be picked up", () -> count("createzoetrope:zoetrope") == 1);
        // The lens is still there, and would be in the way
        command("setblock 0 " + DRUM + " 2 minecraft:air");
        aim(BESIDE_HAND, new Vec3(0.5, DRUM, 0.5));
        click(RIGHT);
        check("placed again, it has the same frames and poses", () -> drum(HAND) != null && contents(drum(HAND)).equals(before));
    }

    /** From one Zoetrope to another that is turning and has other items in it. */
    private void clipboard() throws Exception {
        BlockPos other = new BlockPos(10, DRUM, 0);
        machine(10, 0, 5, "[" + item(0, "apple") + "]");
        command("fill 6 -60 3 14 -60 6 minecraft:stone");
        hold("create:clipboard");
        aimAtSlot(1);
        String before = client(() -> contents(drum(HAND)));
        click(RIGHT);
        check("the clipboard is not put in as a frame", () -> contents(drum(HAND)).equals(before)
            && heldName().equals("create:clipboard"));

        aim(new double[] {10.5, GROUND + 1, 3.7}, new Vec3(10.5, DRUM + 0.8, 1.6));
        until("the other Zoetrope", () -> drum(other) != null && drum(other).getSpeed() != 0);
        click(LEFT);
        check("the clipboard copies the poses to another Zoetrope", () -> {
            for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++)
                if (!drum(other).getPose(slot).equals(drum(HAND).getPose(slot)))
                    return false;
            return drum(other).getPose(1).height() == 8;
        });
        check("... and leaves its items alone", () -> frame(other, 0).equals("minecraft:apple")
            && frame(other, 1).equals("minecraft:air"));
        shot("clipboard-pasted");
    }

    private void drums() throws Exception {
        command("gamemode creative @a");
        command("clear @a");
        machine(20, 0, 0, items());
        machine(20, 8, 12, items());
        machine(20, 16, 5, items());
        command("setblock 22 " + DRUM + " 17 minecraft:redstone_block");
        BlockPos strobing = new BlockPos(20, DRUM, 16);

        lookAtDrum(20, 0);
        until("a drum", () -> drum(new BlockPos(20, DRUM, 0)) != null);
        sleep(1500);
        shot("drum-still");
        lookAtDrum(20, 8);
        series("drum-spinning", 4, 3);
        lookAtDrum(20, 16);
        check("the strobe is on", () -> drum(strobing) != null && drum(strobing).isStrobing() && Math.abs(drum(strobing).getSpeed()) == 5);
        // One frame a second
        series("drum-strobe", 4, 1);
    }

    /** What a player sees of a hopper that fills a Zoetrope, and of the frame that a comparator reads from a lens. */
    private void machines() throws Exception {
        BlockPos pos = new BlockPos(-20, DRUM, 0);
        machine(-20, 0, 0, "[]");
        lookAtDrum(-20, 0);
        until("an empty Zoetrope", () -> drum(pos) != null);
        command("fill -24 -60 3 -16 -60 6 minecraft:stone");
        hold("minecraft:hopper");
        aim(new double[] {-19.5, GROUND + 1, 3.7}, new Vec3(-19.5, DRUM + 0.87, 1.6));
        xdotool("keydown", "shift");
        until("the player to sneak", () -> mc.player.isShiftKeyDown());
        click(RIGHT);
        xdotool("keyup", "shift");
        // Sneaking lowers the eyes, so this is the outside of the rim
        BlockPos hopper = pos.offset(0, 0, 2);
        check("a hopper is placed against the rim with Shift", () -> blockName(hopper).equals("minecraft:hopper")
            && frame(pos, 0).equals("minecraft:air"));
        String items = "[" + item(0, "apple") + "," + item(1, "filled_map") + "," + item(2, "stone") + "]";
        command("data merge block -20 " + DRUM + " 2 {Items:" + items + "}");
        check("a hopper fills the slots in order", () -> frame(pos, 0).equals("minecraft:apple")
            && frame(pos, 1).equals("minecraft:filled_map") && frame(pos, 2).equals("minecraft:stone"));
        // The comparator first: one that a command places only looks at the lens once its frame changes
        command("setblock -18 " + GROUND + " 1 minecraft:stone");
        command("setblock -18 " + DRUM + " 1 minecraft:comparator[facing=north]");
        command("setblock -18 " + DRUM + " 0 createzoetrope:projection_lens[facing=east]");
        check("a comparator beside a lens lights up", () -> mc.level.getBlockState(new BlockPos(-18, DRUM, 1))
            .getOptionalValue(BlockStateProperties.POWERED).orElse(false));
        aim(new double[] {-17, GROUND + 1, 4.5}, new Vec3(-18.5, DRUM + 0.3, 0.5));
        sleep(1500);
        shot("filled-by-hopper-with-comparator");

        ZoetropeBlockEntity strobing = (ZoetropeBlockEntity) server(() -> serverPlayer().level().getBlockEntity(new BlockPos(20, DRUM, 16)));
        // In a new world, the game and the server start counting together. In any other one they don't.
        server(() -> {
            ServerLevelData time = (ServerLevelData) strobing.getLevel().getLevelData();
            time.setGameTime(time.getGameTime() + 100);
            return null;
        });
        // At 5 RPM the drum turns 1.5 degrees each tick, so this leaves room for a computer that lags behind a little
        lookAtDrum(20, 16);
        until("the strobing drum", () -> drum(new BlockPos(20, DRUM, 16)) != null);
        Method angle = Class.forName("createzoetrope.client.ZoetropeRenderer").getDeclaredMethod("drumAngle", ZoetropeBlockEntity.class, boolean.class);
        angle.setAccessible(true);
        check("the drum is where the server says it is", () -> {
            try {
                double seen = (double) angle.invoke(null, drum(new BlockPos(20, DRUM, 16)), false);
                double real = FrameLayout.drumAngle(strobing.getLevel().getGameTime(), strobing.getSpeed(), false);
                return Math.abs(((seen - real) % 360 + 540) % 360 - 180) < 15;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private void projections() throws Exception {
        machine(40, 0, 5, items());
        command("setblock 42 " + DRUM + " 0 createzoetrope:projection_lens[facing=east]{ScrollValue:1}");
        command("fill 46 -60 -3 46 -54 3 minecraft:gray_concrete");

        machine(40, 40, 5, items());
        command("setblock 42 " + DRUM + " 40 createzoetrope:projection_lens[facing=east]{ScrollValue:16}");
        command("fill 46 -60 37 46 -56 43 minecraft:glass");
        command("fill 62 -60 30 62 -40 50 minecraft:gray_concrete");

        aim(new double[] {43, GROUND, 4.5}, new Vec3(46, DRUM + 0.5, 0.5));
        until("the small picture", () -> lens(new BlockPos(42, DRUM, 0)) != null && lens(new BlockPos(42, DRUM, 0)).getWallDistance() == 4);
        sleep(1500);
        series("picture-1x1", 4, 1);

        aim(new double[] {36, GROUND + 3, 47}, new Vec3(62, DRUM + 5, 40.5));
        until("the big picture", () -> lens(new BlockPos(42, DRUM, 40)) != null && lens(new BlockPos(42, DRUM, 40)).getWallDistance() == 20);
        check("the lens has the right size", () -> lens(new BlockPos(42, DRUM, 40)).getSize() == 16);
        sleep(1500);
        series("picture-16x16-through-glass", 12, 1);

        // With the lens behind the player
        aim(new double[] {48, GROUND, 40.5}, new Vec3(62, DRUM + 7, 40.5));
        sleep(1500);
        series("picture-lens-behind", 4, 1);
    }

    /** A wrench throws the picture on the ceiling and the floor. */
    private void aims() throws Exception {
        command("gamemode creative @a");
        machine(80, 0, 5, items());
        BlockPos pos = new BlockPos(82, DRUM, 0);
        command("setblock 82 " + DRUM + " 0 createzoetrope:projection_lens[facing=east]{ScrollValue:6}");
        command("fill 77 -52 -6 88 -52 6 minecraft:gray_concrete");
        command("fill 86 -60 -6 86 -53 6 minecraft:gray_concrete");
        hold("create:wrench");
        double[] beside = {82.5, GROUND, 3.3};
        Vec3 side = new Vec3(82.5, DRUM + 0.5, 0.8);
        aim(beside, side);
        check("a lens starts out aimed at the wall", () -> aimedAt(pos, LensAim.AHEAD, 4));
        aim(new double[] {77, GROUND, 4.5}, new Vec3(86, DRUM + 3, 0.5));
        sleep(1000);
        series("aim-wall", 4, 1);

        aim(beside, side);
        click(RIGHT);
        check("a wrench aims it at the ceiling", () -> aimedAt(pos, LensAim.UP, 7));
        shot("aim-ceiling-lens");
        aim(new double[] {76.5, GROUND, 0.5}, new Vec3(82.5, GROUND + 7, 0.5));
        sleep(1000);
        series("aim-ceiling", 4, 1);
        check("... and the Zoetrope keeps its strobe", () -> drum(new BlockPos(80, DRUM, 0)).isStrobing());

        aim(beside, side);
        click(RIGHT);
        check("... then at the floor", () -> aimedAt(pos, LensAim.DOWN, 2));
        shot("aim-floor-lens");
        click(RIGHT);
        check("... and back at the wall", () -> aimedAt(pos, LensAim.AHEAD, 4));

        // High up, to see all of it
        command("setblock 80 -50 30 create:creative_motor[facing=up]{ScrollValue:5}");
        command("setblock 80 -49 30 createzoetrope:zoetrope{Items:" + items() + "}");
        command("setblock 82 -49 30 createzoetrope:projection_lens[facing=east,aim=down]{ScrollValue:12}");
        command("fill 70 -60 20 95 -60 40 minecraft:gray_concrete");
        command("gamemode spectator @a");
        aim(new double[] {73, -49, 30.5}, new Vec3(82.5, -58, 30.5));
        until("the picture on the floor", () -> aimedAt(new BlockPos(82, -49, 30), LensAim.DOWN, 11));
        sleep(1000);
        series("aim-floor", 4, 1);
        command("gamemode creative @a");
    }

    private boolean aimedAt(BlockPos pos, LensAim aim, int distance) {
        return lens(pos) != null && lens(pos).getAim() == aim && lens(pos).getWallDistance() == distance;
    }

    private void coloredLight() throws Exception {
        String[] colors = {"red", "blue", "lime"};
        for (int i = 0; i < colors.length; i++) {
            int z = 60 + 8 * i;
            machine(80, z, 5, items());
            command("setblock 82 " + DRUM + " " + z + " createzoetrope:projection_lens[facing=east]{ScrollValue:6}");
            command("setblock 83 " + DRUM + " " + z + " minecraft:" + colors[i] + "_stained_glass" + (i == 2 ? "_pane" : ""));
        }
        command("fill 90 -60 55 90 -50 81 minecraft:gray_concrete");
        aim(new double[] {74, GROUND + 4, 68.5}, new Vec3(90, DRUM + 2, 68.5));
        int plain = client(() -> lens(new BlockPos(82, DRUM, 0)).getLightColor());
        check("stained glass and panes color the light", () -> {
            int[] found = new int[colors.length];
            for (int i = 0; i < colors.length; i++) {
                ProjectionLensBlockEntity lens = lens(new BlockPos(82, DRUM, 60 + 8 * i));
                found[i] = lens == null ? plain : lens.getLightColor();
            }
            return found[0] != plain && (found[0] >> 16 & 255) > (found[0] & 255) && found[1] != plain
                && (found[1] & 255) > (found[1] >> 16 & 255) && found[2] != plain && (found[2] >> 8 & 255) > (found[2] & 255);
        });
        sleep(1000);
        series("colored-light", 4, 1);
        command("setblock 83 " + DRUM + " 60 minecraft:air");
        check("... until the glass is gone", () -> lens(new BlockPos(82, DRUM, 60)).getLightColor() == plain);
    }

    /** On 1.20.1, looking up or down used to make the picture brighter or darker. */
    private void steadyLight() throws Exception {
        StringBuilder stones = new StringBuilder("[");
        for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++)
            stones.append(slot == 0 ? "" : ",").append(item(slot, "stone"));
        machine(80, 100, 5, stones + "]");
        command("setblock 82 " + DRUM + " 100 createzoetrope:projection_lens[facing=east]{ScrollValue:6}");
        command("fill 86 -60 95 86 -50 105 minecraft:gray_concrete");
        command("gamemode spectator @a");
        Vec3 middle = new Vec3(86, DRUM + 3, 100.5);
        double[] brightness = new double[2];
        for (int i = 0; i < 2; i++) {
            aim(new double[] {79, i == 0 ? GROUND : GROUND + 7, 104}, middle);
            until("the stones", () -> aimedAt(new BlockPos(82, DRUM, 100), LensAim.AHEAD, 4));
            sleep(1000);
            shot("steady-light-" + i);
            brightness[i] = brightness("steady-light-" + i, 600, 270, 80, 60);
        }
        check("the picture is as bright from below as from above (" + Math.round(brightness[0]) + " and "
            + Math.round(brightness[1]) + ")", () -> Math.abs(brightness[0] - brightness[1]) < 0.1 * brightness[0]);
        command("gamemode creative @a");
    }

    /** A Projection Screen is built by hand, catches the picture, and shows it on both sides. */
    private void screens() throws Exception {
        command("gamemode survival @a");
        command("clear @a");
        command("fill 77 -60 130 83 -60 130 minecraft:stone");
        BlockPos first = new BlockPos(80, DRUM, 130);
        hold("createzoetrope:projection_screen 4");
        double[] front = {80.5, GROUND, 132.5};
        aim(front, new Vec3(80.5, DRUM, 130.5));
        click(RIGHT);
        check("a screen is placed by hand", () -> isScreen(first) && count("createzoetrope:projection_screen") == 3);
        aim(front, new Vec3(80.9, DRUM + 0.5, 130.6));
        shot("screen-next-one");
        click(RIGHT);
        check("another one goes beside it", () -> isScreen(first.east()));
        click(RIGHT);
        check("... and the next one beside that", () -> isScreen(first.east(2)));
        aim(front, new Vec3(80.5, DRUM + 0.9, 130.6));
        click(RIGHT);
        check("... or on top", () -> isScreen(first.above()) && count("createzoetrope:projection_screen") == 0);
        shot("screen-by-hand");

        // Only red frames, so that the color shows whether the picture is there
        command("gamemode spectator @a");
        StringBuilder red = new StringBuilder("[");
        for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++)
            red.append(slot == 0 ? "" : ",").append(item(slot, "redstone_block"));
        machine(80, 150, 5, red + "]");
        command("setblock 82 " + DRUM + " 150 createzoetrope:projection_lens[facing=east]{ScrollValue:5}");
        command("fill 94 -60 140 94 -50 160 minecraft:gray_concrete");
        BlockPos lens = new BlockPos(82, DRUM, 150);
        until("the picture on the wall", () -> lens(lens) != null && lens(lens).getWallDistance() == 12);
        command("fill 88 " + DRUM + " 148 88 " + (DRUM + 4) + " 152 createzoetrope:projection_screen[axis=x]");
        check("a screen catches the picture before the wall does", () -> lens(lens).getWallDistance() == 6 && lens(lens).isOnScreen());
        Vec3 middle = new Vec3(88.5, DRUM + 2.5, 150.5);
        double[][] sides = {{81, GROUND + 3, 156}, {93, GROUND + 3, 154}};
        for (int i = 0; i < 2; i++) {
            String name = i == 0 ? "screen-front" : "screen-back";
            aim(sides[i], middle);
            sleep(1000);
            shot(name);
            double redness = redness(name, 620, 340, 40, 40);
            check("the picture is on the " + (i == 0 ? "front" : "back") + " (" + Math.round(redness) + " more red)", () -> redness > 50);
        }

        machine(80, 170, 5, items());
        command("setblock 82 " + DRUM + " 170 createzoetrope:projection_lens[facing=east]{ScrollValue:5}");
        command("fill 88 " + DRUM + " 167 88 " + (DRUM + 5) + " 173 createzoetrope:projection_screen[axis=x]");
        machine(80, 180, 5, items());
        command("setblock 82 " + DRUM + " 180 createzoetrope:projection_lens[facing=east]{ScrollValue:3}");
        command("setblock 83 " + DRUM + " 180 minecraft:blue_stained_glass");
        command("fill 86 " + DRUM + " 179 86 " + (DRUM + 2) + " 181 createzoetrope:projection_screen[axis=x]");
        aim(new double[] {79, GROUND + 4, 175.5}, new Vec3(88, DRUM + 2, 174.5));
        sleep(1500);
        series("screens-front", 12, 1);
        aim(new double[] {97, GROUND + 4, 175.5}, new Vec3(88, DRUM + 2, 174.5));
        sleep(1500);
        series("screens-back", 12, 1);

        command("gamemode creative @a");
        command("item replace entity @a armor.head with create:goggles");
        aim(new double[] {91.5, GROUND, 170.5}, new Vec3(88.5, DRUM + 1.5, 171.5));
        sleep(1500);
        shot("goggles-screen");
        command("item replace entity @a armor.head with minecraft:air");
    }

    private boolean isScreen(BlockPos pos) {
        return blockName(pos).equals("createzoetrope:projection_screen");
    }

    private void goggles() throws Exception {
        command("item replace entity @a armor.head with create:goggles");
        lookAtDrum(20, 16);
        sleep(1500);
        shot("goggles-zoetrope");
        aim(new double[] {42.5, GROUND, 3.5}, new Vec3(42.5, DRUM + 0.4, 0.8));
        sleep(1500);
        shot("goggles-lens");
        command("item replace entity @a armor.head with minecraft:air");
    }

    private void tooltipsAndPonder() throws Exception {
        command("gamemode survival @a");
        command("clear @a");
        stand(0.5, GROUND, 20.5, 0, 20);
        command("item replace entity @a hotbar.0 with createzoetrope:zoetrope");
        command("item replace entity @a hotbar.1 with createzoetrope:projection_lens");
        command("item replace entity @a hotbar.2 with createzoetrope:projection_screen");
        until("the items", () -> count("createzoetrope:projection_screen") == 1);
        type("e");
        check("the inventory opens", () -> screenIs("InventoryScreen"));
        String[] names = {"zoetrope", "lens", "screen"};
        for (int slot = 0; slot < names.length; slot++) {
            String name = names[slot];
            mouse(248 + 18 * slot, 247);
            sleep(500);
            shot("tooltip-" + name);
            xdotool("keydown", "shift");
            sleep(500);
            shot("tooltip-" + name + "-shift");
            xdotool("keyup", "shift");
        }

        mouse(248, 247);
        xdotool("keydown", "w");
        check("holding W ponders the Zoetrope", () -> screenIs("PonderUI"));
        xdotool("keyup", "w");
        mouse(10, 10);
        series("ponder-zoetrope", 12, 0.25);
        type("d");
        sleep(1000);
        series("ponder-lens", 16, 0.4);
        client(() -> Game.closeScreen(mc));
        until("the scenes to close", () -> Game.screen(mc) == null);

        type("e");
        until("the inventory", () -> screenIs("InventoryScreen"));
        mouse(284, 247);
        xdotool("keydown", "w");
        check("... and the Projection Screen", () -> screenIs("PonderUI"));
        xdotool("keyup", "w");
        mouse(10, 10);
        series("ponder-screen", 16, 0.5);
        client(() -> Game.closeScreen(mc));
        until("the scene to close", () -> Game.screen(mc) == null);
    }

    /** Looking at a drum used to crash 26.3 with this on. Breaking one draws something else again. */
    private void transparency() throws Exception {
        command("gamemode creative @a");
        client(() -> Game.improveTransparency(mc, true));
        lookAtDrum(20, 0);
        sleep(2500);
        shot("transparency-drum");
        aim(new double[] {36, GROUND + 3, 47}, new Vec3(62, DRUM + 5, 40.5));
        sleep(2500);
        // More than one, as some slots are empty
        series("transparency-picture", 4, 1);
        command("gamemode survival @a");
        command("clear @a");
        aimAtSlot(2);
        shot("transparency-before-breaking");
        xdotool("mousedown", "" + LEFT);
        sleep(1500);
        shot("transparency-breaking");
        xdotool("mouseup", "" + LEFT);
        double changed = difference("transparency-before-breaking", "transparency-breaking", 1040, 460, 60, 110);
        check("cracks show with improved transparency (" + Math.round(changed * 100) + "% of the rim)", () -> changed > 0.05);
        double grey = grey("transparency-breaking", 1040, 460, 60, 110);
        check("... and only darken the wood (" + Math.round(grey * 100) + "% grey)", () -> grey < 0.05);
        check("the game goes on with improved transparency", () -> mc.player != null);
        client(() -> Game.improveTransparency(mc, false));
    }

    /** Ten Zoetropes with twelve frames and a big picture each, all in view. */
    private void bench() throws Exception {
        command("gamemode creative @a");
        StringBuilder full = new StringBuilder("[");
        for (int slot = 0; slot < FRAMES.length; slot++)
            full.append(slot == 0 ? "" : ",").append(item(slot, slot % 2 == 0 ? "slime_ball" : "stone"));
        for (int i = 0; i < 10; i++) {
            int x = i % 5 * 5;
            int z = i / 5 * 5;
            machine(x, z, 64, full + "]");
            command("setblock " + (x + 2) + " " + DRUM + " " + z + " createzoetrope:projection_lens[facing=east]{ScrollValue:16}");
        }
        command("fill 30 -60 -10 30 -40 15 minecraft:gray_concrete");
        aim(new double[] {-6, GROUND + 6, 14}, new Vec3(18, GROUND + 3, 0));
        sleep(15_000);
        shot("bench");
        List<Integer> rates = new ArrayList<>();
        for (int second = 0; second < 30; second++) {
            sleep(1000);
            rates.add(client(mc::getFps));
        }
        double average = rates.stream().mapToInt(Integer::intValue).average().orElse(0);
        print(String.format(Locale.ROOT, "%.1f frames per second on average, from %s", average, rates));
        check("there is a frame rate", () -> average > 0);
    }

    // Building

    /** A Zoetrope on a creative motor, or on a plain block when it has to stand still. */
    private void machine(int x, int z, int rpm, String items) {
        command("setblock " + x + " " + GROUND + " " + z + (rpm == 0 ? " create:andesite_casing"
            : " create:creative_motor[facing=up]{ScrollValue:" + rpm + "}"));
        command("setblock " + x + " " + DRUM + " " + z + " createzoetrope:zoetrope{Items:" + items + "}");
    }

    private static String items() {
        StringBuilder items = new StringBuilder("[");
        for (int slot = 0; slot < FRAMES.length; slot++)
            if (FRAMES[slot] != null)
                items.append(slot == 0 ? "" : ",").append(item(slot, FRAMES[slot]));
        return items + "]";
    }

    private static String item(int slot, String name) {
        String map = !name.equals("filled_map") ? ""
            : Game.COMPONENTS ? ",components:{\"minecraft:map_id\":0}" : ",tag:{map:0}";
        return "{Slot:" + slot + "b,id:\"minecraft:" + name + "\"," + (Game.COMPONENTS ? "count:1" : "Count:1b") + map + "}";
    }

    /** Puts something in the player's hand, which is always the first slot of the hotbar. */
    private void hold(String item) {
        type("1");
        command("item replace entity @a hotbar.0 with " + item);
        String name = item.split(" ")[0];
        until(name, () -> heldName().equals(name));
    }

    // Moving and looking

    private void stand(double x, double y, double z, double yaw, double pitch) {
        command(String.format(Locale.ROOT, "tp @a %.4f %.4f %.4f %.4f %.4f", x, y, z, yaw, pitch));
        until("the player to move", () -> mc.player.position().distanceTo(new Vec3(x, y, z)) < 0.6
            && Math.abs(mc.player.getXRot() - pitch) < 0.01);
        sleep(300);
    }

    private void aim(double[] feet, Vec3 target) {
        Vec3 offset = target.subtract(feet[0], feet[1] + 1.62, feet[2]);
        double yaw = Math.toDegrees(Math.atan2(-offset.x, offset.z));
        double pitch = -Math.toDegrees(Math.atan2(offset.y, Math.hypot(offset.x, offset.z)));
        stand(feet[0], feet[1], feet[2], yaw, pitch);
    }

    private void aimAtSlot(int slot) {
        double angle = Math.toRadians(FrameLayout.slotAngle(slot));
        // The top of the outline, which is as high as the frames, or another slot would be in the way
        aim(BESIDE_HAND, new Vec3(0.5 + Math.sin(angle) * 1.1, DRUM + 0.87, 0.5 + Math.cos(angle) * 1.1));
        until("slot " + slot + " to be in view", () -> mc.hitResult instanceof BlockHitResult hit
            && hit.getType() == HitResult.Type.BLOCK && FrameLayout.slotAt(HAND, hit.getLocation()) == slot);
    }

    private void lookAtDrum(int x, int z) {
        aim(new double[] {x + 0.5, GROUND + 0.6, z + 3.2}, new Vec3(x + 0.5, DRUM + 0.3, z + 0.7));
    }

    // Mouse and keyboard

    private void click(int button) {
        until("the mouse to be free", () -> Game.screen(mc) == null && mc.mouseHandler.isMouseGrabbed());
        xdotool("mousedown", "" + button);
        sleep(120);
        xdotool("mouseup", "" + button);
        sleep(300);
    }

    /** In pixels of the screen that is open. */
    private void mouse(int x, int y) {
        xdotool("mousemove", "" + x * GUI_SCALE, "" + y * GUI_SCALE);
        sleep(200);
    }

    private void clickAt(int x, int y) {
        mouse(x, y);
        xdotool("mousedown", "" + LEFT);
        sleep(120);
        xdotool("mouseup", "" + LEFT);
        sleep(300);
    }

    private void type(String key) {
        xdotool("keydown", key);
        sleep(100);
        xdotool("keyup", key);
        sleep(200);
    }

    private static void xdotool(String... arguments) {
        execute("xdotool", arguments);
    }

    // Pictures

    private void shot(String name) {
        sleep(300);
        execute("ffmpeg", "-loglevel", "error", "-y", "-f", "x11grab", "-video_size", WIDTH + "x" + HEIGHT, "-i",
            System.getenv("DISPLAY"), "-frames:v", "1", out.resolve(name + ".png").toString());
    }

    /** Which part of an area looks different in two pictures, from 0 to 1. */
    private double difference(String first, String second, int left, int top, int width, int height) throws Exception {
        BufferedImage a = ImageIO.read(out.resolve(first + ".png").toFile());
        BufferedImage b = ImageIO.read(out.resolve(second + ".png").toFile());
        int changed = 0;
        for (int x = left; x < left + width; x++)
            for (int y = top; y < top + height; y++)
                for (int shift = 0; shift < 24; shift += 8)
                    if (Math.abs((a.getRGB(x, y) >> shift & 255) - (b.getRGB(x, y) >> shift & 255)) > 24) {
                        changed++;
                        break;
                    }
        return changed / (double) (width * height);
    }

    /** Which part of an area is grey, from 0 to 1. The wood isn't, but the texture of the cracks is. */
    private double grey(String name, int left, int top, int width, int height) throws Exception {
        BufferedImage image = ImageIO.read(out.resolve(name + ".png").toFile());
        int grey = 0;
        for (int x = left; x < left + width; x++) {
            for (int y = top; y < top + height; y++) {
                int color = image.getRGB(x, y);
                int red = color >> 16 & 255;
                int green = color >> 8 & 255;
                int blue = color & 255;
                if (Math.max(red, Math.max(green, blue)) - Math.min(red, Math.min(green, blue)) < 24)
                    grey++;
            }
        }
        return grey / (double) (width * height);
    }

    /** How bright an area is on average, from 0 to 255. */
    private double brightness(String name, int left, int top, int width, int height) throws Exception {
        BufferedImage image = ImageIO.read(out.resolve(name + ".png").toFile());
        long total = 0;
        for (int x = left; x < left + width; x++)
            for (int y = top; y < top + height; y++)
                for (int shift = 0; shift < 24; shift += 8)
                    total += image.getRGB(x, y) >> shift & 255;
        return total / 3.0 / (width * height);
    }

    /** How much more red than blue an area is on average, up to 255. */
    private double redness(String name, int left, int top, int width, int height) throws Exception {
        BufferedImage image = ImageIO.read(out.resolve(name + ".png").toFile());
        long total = 0;
        for (int x = left; x < left + width; x++)
            for (int y = top; y < top + height; y++)
                total += (image.getRGB(x, y) >> 16 & 255) - (image.getRGB(x, y) & 255);
        return total / (double) (width * height);
    }

    /** Several pictures in a row, so many a second, next to each other in one file. */
    private void series(String name, int count, double rate) {
        sleep(300);
        int columns = count > 4 ? 4 : 2;
        execute("ffmpeg", "-loglevel", "error", "-y", "-f", "x11grab", "-framerate", "" + rate, "-video_size",
            WIDTH + "x" + HEIGHT, "-i", System.getenv("DISPLAY"), "-frames:v", "1", "-vf",
            "scale=640:-1,tile=" + columns + "x" + (count / columns) + ":nb_frames=" + count,
            out.resolve(name + ".png").toString());
    }

    // The state of the game

    private boolean screenIs(String name) {
        Screen screen = Game.screen(mc);
        return screen != null && screen.getClass().getSimpleName().equals(name);
    }

    private ZoetropeBlockEntity drum(BlockPos pos) {
        return mc.level.getBlockEntity(pos) instanceof ZoetropeBlockEntity zoetrope ? zoetrope : null;
    }

    private ProjectionLensBlockEntity lens(BlockPos pos) {
        return mc.level.getBlockEntity(pos) instanceof ProjectionLensBlockEntity lens ? lens : null;
    }

    private ProjectionLensBlockEntity serverLens(BlockPos pos) {
        return (ProjectionLensBlockEntity) serverPlayer().level().getBlockEntity(pos);
    }

    private String frame(BlockPos pos, int slot) {
        return name(drum(pos).getFrame(slot));
    }

    private String blockName(BlockPos pos) {
        return BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(pos).getBlock()).toString();
    }

    private static String contents(ZoetropeBlockEntity zoetrope) {
        StringBuilder contents = new StringBuilder();
        for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++) {
            FramePose pose = zoetrope.getPose(slot);
            contents.append(name(zoetrope.getFrame(slot))).append(pose);
        }
        return contents.toString();
    }

    private static String name(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    private String heldName() {
        return name(mc.player.getMainHandItem());
    }

    private int count(String item) {
        Inventory inventory = mc.player.getInventory();
        int count = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++)
            if (name(inventory.getItem(slot)).equals(item))
                count += inventory.getItem(slot).getCount();
        return count;
    }

    private ServerPlayer serverPlayer() {
        return mc.getSingleplayerServer().getPlayerList().getPlayers().get(0);
    }

    // Threads

    private <T> T client(Supplier<T> action) {
        return get(CompletableFuture.supplyAsync(action, mc));
    }

    private void client(Runnable action) {
        // Not waited for: making a world and stopping both take over the thread for a while
        mc.execute(action);
    }

    private <T> T server(Supplier<T> action) {
        return get(CompletableFuture.supplyAsync(action, mc.getSingleplayerServer()));
    }

    private void command(String command) {
        IntegratedServer server = mc.getSingleplayerServer();
        server(() -> {
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), command);
            return null;
        });
    }

    private static <T> T get(CompletableFuture<T> future) {
        try {
            return future.get(PATIENCE, TimeUnit.MILLISECONDS);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private boolean comesTrue(BooleanSupplier condition, long patience) {
        long end = System.currentTimeMillis() + patience;
        while (System.currentTimeMillis() < end) {
            if (client(condition::getAsBoolean))
                return true;
            sleep(50);
        }
        return false;
    }

    private void until(String what, BooleanSupplier condition) {
        if (!comesTrue(condition, 5 * PATIENCE))
            throw new IllegalStateException("waited too long for " + what);
    }

    /** Everything after a failed check would fail as well, so this is the end of it. */
    private void check(String what, BooleanSupplier condition) {
        if (!comesTrue(condition, PATIENCE / 2))
            throw new IllegalStateException(what);
        print("ok     " + what);
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void execute(String program, String... arguments) {
        List<String> command = new ArrayList<>(List.of(program));
        command.addAll(List.of(arguments));
        try {
            Process process = new ProcessBuilder(command).inheritIO().start();
            if (!process.waitFor(3, TimeUnit.MINUTES) || process.exitValue() != 0)
                throw new IllegalStateException("failed: " + String.join(" ", command));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static void print(String line) {
        System.out.println("[client-test] " + line);
    }
}
