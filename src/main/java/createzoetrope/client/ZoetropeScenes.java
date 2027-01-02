package createzoetrope.client;

import com.zurrtum.create.AllItems;
import com.zurrtum.create.catnip.math.Pointing;
import com.zurrtum.create.client.foundation.ponder.CreateSceneBuilder;
import com.zurrtum.create.client.ponder.api.PonderPalette;
import com.zurrtum.create.client.ponder.api.scene.SceneBuilder;
import com.zurrtum.create.client.ponder.api.scene.SceneBuildingUtil;
import com.zurrtum.create.client.ponder.api.scene.Selection;

import createzoetrope.CreateZoetrope;
import createzoetrope.FramePose;
import createzoetrope.LensAim;
import createzoetrope.ProjectionLensBlock;
import createzoetrope.ProjectionLensBlockEntity;
import createzoetrope.ProjectionScreenBlock;
import createzoetrope.ZoetropeBlock;
import createzoetrope.ZoetropeBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * The Ponder scenes. The schematics come from tools/make_ponder.py.
 *
 * <p>Outside of Ponder's editing mode, the text shown in game is taken from the language file, not from here. The keys
 * number the texts of each scene in order, so keep both in step.
 */
public final class ZoetropeScenes {
    private ZoetropeScenes() {
    }

    public static void animating(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("zoetrope", "Animating Items with the Zoetrope");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos drum = util.grid().at(2, 2, 2);
        BlockPos lever = util.grid().at(0, 2, 2);
        Selection drumBlocks = util.select().fromTo(1, 2, 1, 3, 2, 3);
        Selection shafts = util.select().fromTo(2, 1, 2, 2, 1, 4);
        Vec3 front = util.vector().of(2.5, 2.6, 1.45);

        scene.world().showSection(shafts, Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(drumBlocks, Direction.DOWN);
        scene.idle(20);

        scene.overlay().showText(70)
            .text("The Zoetrope holds twelve items around its rim. Each one is a frame of an animation")
            .pointAt(front)
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(80);

        ItemStack slime = new ItemStack(Items.SLIME_BALL);
        scene.overlay().showControls(front, Pointing.DOWN, 50).rightClick().withItem(slime);
        scene.overlay().showText(60)
            .text("Right-click its slots with any item to fill them")
            .pointAt(front)
            .placeNearTarget();
        for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++) {
            int filled = slot;
            scene.world().modifyBlockEntity(drum, ZoetropeBlockEntity.class, zoetrope -> zoetrope.setFrame(filled, slime.copy()));
            scene.idle(4);
        }
        scene.idle(30);

        scene.overlay().showControls(front, Pointing.DOWN, 60).rightClick().withItem(new ItemStack(AllItems.WRENCH));
        scene.overlay().showText(80)
            .text("Using a Wrench, every frame can be raised, tilted and turned on its own")
            .pointAt(front)
            .placeNearTarget()
            .attachKeyFrame();
        for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++) {
            int posed = slot;
            FramePose pose = new FramePose((int) Math.round(14 * Math.sin(Math.PI * slot / ZoetropeBlockEntity.SLOTS)), 0, 0);
            scene.world().modifyBlockEntity(drum, ZoetropeBlockEntity.class, zoetrope -> zoetrope.setPose(posed, pose));
            scene.idle(4);
        }
        scene.idle(50);

        scene.overlay().showControls(front, Pointing.DOWN, 70).rightClick().withItem(new ItemStack(AllItems.CLIPBOARD));
        scene.overlay().showText(90)
            .text("A Clipboard copies the poses of all frames with a right-click, and pastes them onto another Zoetrope with a left-click")
            .pointAt(front)
            .placeNearTarget();
        scene.idle(100);

        scene.world().setKineticSpeed(shafts, 32);
        scene.world().setKineticSpeed(util.select().position(drum), 32);
        scene.effects().rotationSpeedIndicator(drum.below());
        scene.overlay().showText(70)
            .text("Rotating it from below spins the frames. The faster it turns, the faster the animation will play")
            .pointAt(util.vector().blockSurface(drum.below(), Direction.WEST))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(80);

        scene.world().showSection(util.select().fromTo(0, 1, 2, 0, 2, 2), Direction.EAST);
        scene.idle(20);
        scene.world().toggleRedstonePower(util.select().position(lever));
        scene.world().modifyBlock(drum, state -> state.setValue(ZoetropeBlock.POWERED, true), false);
        scene.effects().indicateRedstone(lever);
        scene.overlay().showText(90)
            .colored(PonderPalette.RED)
            .text("A Redstone signal turns on the strobe. The drum now seems to stand still, and the frames come to life")
            .pointAt(util.vector().topOf(lever.below()))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.markAsFinished();
        scene.idle(40);
    }

    public static void projecting(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("projection_lens", "Projecting an Animation onto a Wall");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.75f);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos drum = util.grid().at(2, 2, 4);
        BlockPos lens = util.grid().at(4, 2, 4);
        Selection shafts = util.select().fromTo(2, 1, 4, 2, 1, 8);
        Vec3 picture = util.vector().of(8, 3.5, 4.5);

        scene.world().setKineticSpeed(shafts, 40);
        scene.world().setKineticSpeed(util.select().position(drum), 40);
        scene.world().showSection(shafts, Direction.DOWN);
        scene.world().showSection(util.select().fromTo(1, 2, 3, 3, 2, 5), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(8, 1, 1, 8, 6, 7), Direction.DOWN);
        scene.idle(25);

        scene.overlay().showControls(util.vector().of(3.9, 2.6, 4.5), Pointing.DOWN, 40)
            .rightClick()
            .withItem(new ItemStack(CreateZoetrope.PROJECTION_LENS_ITEM));
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(4, 1, 4, 4, 2, 4), Direction.WEST);
        scene.idle(15);
        scene.world().modifyBlock(drum, state -> state.setValue(ZoetropeBlock.POWERED, true), false);
        scene.overlay().showText(90)
            .text("A Projection Lens can be placed against any side of a Zoetrope. It turns on the strobe by itself")
            .pointAt(util.vector().topOf(lens))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);

        scene.overlay().showText(90)
            .text("The animation plays on the first solid wall in front of it, up to %1$s blocks away", ProjectionLensBlockEntity.RANGE)
            .pointAt(picture)
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);

        scene.overlay().showScrollInput(util.vector().of(4.5, 2.85, 4.5), Direction.UP, 60);
        scene.overlay().showText(80)
            .text("Use the value panel on top of the Lens to change the size of the picture")
            .pointAt(util.vector().of(4.5, 2.85, 4.5))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(40);
        for (int size = 4; size <= 5; size++) {
            int blocks = size;
            scene.world().modifyBlockEntity(lens, ProjectionLensBlockEntity.class, entity -> entity.setSize(blocks));
            scene.idle(20);
        }
        scene.idle(30);

        BlockPos glass = lens.east();
        // By name, as the constants for colored blocks have changed in 26.2
        Block red = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("red_stained_glass"));
        scene.world().setBlock(glass, red.defaultBlockState(), false);
        scene.world().showSection(util.select().position(glass), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(80)
            .text("Stained Glass right in front of the Lens gives the light its color")
            .pointAt(util.vector().topOf(glass))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(90);

        scene.world().hideSection(util.select().position(glass), Direction.UP);
        // The block under the lens is only there for looks, and would catch the picture
        scene.world().hideSection(util.select().position(lens.below()), Direction.SOUTH);
        scene.idle(20);
        scene.world().setBlock(glass, Blocks.AIR.defaultBlockState(), false);
        scene.world().setBlock(lens.below(), Blocks.AIR.defaultBlockState(), false);
        scene.overlay().showControls(util.vector().topOf(lens), Pointing.DOWN, 60).rightClick().withItem(new ItemStack(AllItems.WRENCH));
        scene.idle(10);
        scene.world().modifyBlock(lens, state -> state.setValue(ProjectionLensBlock.AIM, LensAim.DOWN), false);
        scene.overlay().showText(90)
            .text("Right-click a side of the Lens with a Wrench to aim it at the ceiling or the floor instead")
            .pointAt(util.vector().topOf(lens))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.markAsFinished();
        scene.idle(60);
    }

    public static void screening(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("projection_screen", "Showing an Animation on a Projection Screen");
        scene.configureBasePlate(0, 0, 9);
        scene.scaleSceneView(0.75f);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos drum = util.grid().at(2, 2, 4);
        BlockPos lens = util.grid().at(4, 2, 4);
        Selection shafts = util.select().fromTo(2, 1, 4, 2, 1, 8);
        ItemStack screen = new ItemStack(CreateZoetrope.PROJECTION_SCREEN_ITEM);

        scene.world().setKineticSpeed(shafts, 40);
        scene.world().setKineticSpeed(util.select().position(drum), 40);
        scene.world().showSection(shafts, Direction.DOWN);
        scene.world().showSection(util.select().fromTo(1, 2, 3, 3, 2, 5), Direction.DOWN);
        scene.world().showSection(util.select().fromTo(4, 1, 4, 4, 2, 4), Direction.WEST);
        scene.idle(10);
        scene.world().showSection(util.select().fromTo(7, 1, 2, 7, 1, 6), Direction.DOWN);
        scene.idle(20);

        putUpScreen(scene, util, 3);
        scene.world().showSection(util.select().fromTo(7, 2, 3, 7, 4, 5), Direction.DOWN);
        scene.idle(15);
        scene.world().modifyBlock(drum, state -> state.setValue(ZoetropeBlock.POWERED, true), false);
        scene.idle(10);
        scene.overlay().showText(90)
            .text("A Projection Lens doesn't need a wall. A Projection Screen across its light catches the picture, too")
            .pointAt(util.vector().of(7.4, 3.5, 4.5))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);

        scene.overlay().showControls(util.vector().of(7.4, 4.5, 3.3), Pointing.DOWN, 50).rightClick().withItem(screen);
        scene.overlay().showText(80)
            .text("Right-click a Screen with another one to place it on that side. Together, they form one big screen")
            .pointAt(util.vector().of(7.4, 4.2, 3.5))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(30);
        putUpScreen(scene, util, 5);
        scene.world().showSection(util.select().fromTo(7, 2, 2, 7, 6, 2), Direction.SOUTH);
        scene.world().showSection(util.select().fromTo(7, 2, 6, 7, 6, 6), Direction.NORTH);
        scene.world().showSection(util.select().fromTo(7, 5, 3, 7, 6, 5), Direction.DOWN);
        scene.idle(20);
        scene.world().modifyBlockEntity(lens, ProjectionLensBlockEntity.class, entity -> entity.setSize(5));
        scene.idle(40);

        scene.overlay().showText(80)
            .text("The picture starts level with the Lens, so that is where the bottom of the screen goes")
            .pointAt(util.vector().of(7.4, 2.1, 4.5))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(90);

        scene.rotateCameraY(150);
        scene.idle(30);
        scene.overlay().showText(80)
            .text("It can be watched from both sides")
            .pointAt(util.vector().of(7.6, 4.5, 4.5))
            .placeNearTarget()
            .attachKeyFrame();
        scene.idle(100);
        scene.markAsFinished();
        scene.idle(40);
    }

    /** So many blocks wide and high, in the middle of the stage. Ponder doesn't join up blocks by itself. */
    private static void putUpScreen(CreateSceneBuilder scene, SceneBuildingUtil util, int size) {
        int first = 4 - size / 2;
        int last = 4 + size / 2;
        for (int y = 2; y < 2 + size; y++)
            for (int z = first; z <= last; z++)
                scene.world().setBlock(util.grid().at(7, y, z), CreateZoetrope.PROJECTION_SCREEN.defaultBlockState()
                    .setValue(ProjectionScreenBlock.AXIS, Direction.Axis.X)
                    .setValue(BlockStateProperties.DOWN, y > 2).setValue(BlockStateProperties.UP, y < 1 + size)
                    .setValue(BlockStateProperties.NORTH, z > first).setValue(BlockStateProperties.SOUTH, z < last), false);
    }
}
