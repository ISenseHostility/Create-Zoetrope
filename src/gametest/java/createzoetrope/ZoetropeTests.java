package createzoetrope;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import com.zurrtum.create.AllBlocks;
import com.zurrtum.create.AllItems;
import com.zurrtum.create.content.equipment.toolbox.ToolboxBlockEntity;
import com.zurrtum.create.content.kinetics.motor.CreativeMotorBlock;
import com.zurrtum.create.content.logistics.box.PackageItem;
import com.zurrtum.create.content.logistics.funnel.FunnelBlock;
import com.zurrtum.create.foundation.utility.BlockHelper;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.fabricmc.fabric.api.transfer.v1.item.ItemStorage;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

public class ZoetropeTests {
    private static final String STRUCTURE = "createzoetrope:empty";
    private static final BlockPos CENTER = new BlockPos(4, 3, 4);

    // Building and breaking

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void fillsItsFootprint(GameTestHelper helper) {
        place(helper);
        helper.startSequence().thenExecuteAfter(2, () -> assertFootprint(helper, true)).thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void breakingAnEdgeDropsItOnceWithEverythingInside(GameTestHelper helper) {
        place(helper);
        helper.startSequence()
            .thenExecuteAfter(2, () -> {
                fill(helper);
                helper.getLevel().destroyBlock(helper.absolutePos(CENTER.offset(1, 0, -1)), true);
            })
            .thenExecuteAfter(2, () -> {
                assertFootprint(helper, false);
                assertFilled(helper, onlyDrop(helper));
            })
            .thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void explosionDropsItOnce(GameTestHelper helper) {
        place(helper);
        helper.startSequence()
            .thenExecuteAfter(2, () -> {
                fill(helper);
                Vec3 at = helper.absoluteVec(Vec3.atCenterOf(CENTER.above()));
                helper.getLevel().explode(null, at.x, at.y, at.z, 4, Level.ExplosionInteraction.BLOCK);
                // read before the blast can fling the drop out of the test area
                assertFilled(helper, onlyDrop(helper));
            })
            .thenExecuteAfter(2, () -> assertFootprint(helper, false))
            .thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void anEmptyOneStacksWithNewOnes(GameTestHelper helper) {
        place(helper);
        helper.startSequence()
            .thenExecuteAfter(2, () -> helper.getLevel().destroyBlock(helper.absolutePos(CENTER), true))
            .thenExecuteAfter(2, () -> helper.assertTrue(ItemStack.isSameItemSameComponents(onlyDrop(helper),
                new ItemStack(CreateZoetrope.ZOETROPE_ITEM)), "an unused zoetrope should drop as a plain item"))
            .thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void placingAFilledItemRestoresIt(GameTestHelper helper) {
        ZoetropeBlockEntity first = place(helper);
        fill(helper);
        ItemStack item = first.asItem();
        helper.setBlock(CENTER, Blocks.AIR);
        ZoetropeBlockEntity second = place(helper);
        second.applyComponentsFromItemStack(item);
        assertFilled(helper, second);
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void survivesSavingAndLoading(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        fill(helper);
        CompoundTag tag = zoetrope.saveWithFullMetadata(helper.getLevel().registryAccess());
        BlockEntity loaded = BlockEntity.loadStatic(zoetrope.getBlockPos(), zoetrope.getBlockState(), tag,
            helper.getLevel().registryAccess());
        assertFilled(helper, (ZoetropeBlockEntity) loaded);
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void needsAClearSpace(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack stack = new ItemStack(CreateZoetrope.ZOETROPE_ITEM);
        BlockPlaceContext context = new BlockPlaceContext(helper.getLevel(), player, InteractionHand.MAIN_HAND, stack,
            new BlockHitResult(helper.absoluteVec(Vec3.atCenterOf(CENTER)), Direction.UP, helper.absolutePos(CENTER), false));
        BlockPos corner = CENTER.offset(-1, 0, 1);
        helper.setBlock(corner, Blocks.STONE);
        helper.assertTrue(CreateZoetrope.ZOETROPE.getStateForPlacement(context) == null, "placed over a stone block");
        helper.setBlock(corner, Blocks.SHORT_GRASS);
        helper.assertTrue(CreateZoetrope.ZOETROPE.getStateForPlacement(context) != null, "blocked by grass");
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void waterDoesNotWashItAway(GameTestHelper helper) {
        place(helper);
        helper.startSequence()
            .thenExecuteAfter(2, () -> helper.setBlock(CENTER.offset(1, 1, 0), Blocks.WATER))
            .thenExecuteAfter(40, () -> assertFootprint(helper, true))
            .thenSucceed();
    }

    // Frames

    /** Aims at every slot from above, as a player would, and checks the click the server would receive. */
    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void everySlotCanBeClicked(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        helper.startSequence().thenExecuteAfter(2, () -> {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            Vec3 middle = Vec3.atBottomCenterOf(zoetrope.getBlockPos());
            for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++) {
                double angle = Math.toRadians(FrameLayout.slotAngle(slot));
                Vec3 frame = middle.add(Math.sin(angle) * 1.06, 0.6, Math.cos(angle) * 1.06);
                Vec3 eye = middle.add(Math.sin(angle) * 3, 1.8, Math.cos(angle) * 3);
                BlockHitResult hit = helper.getLevel().clip(new ClipContext(eye, eye.add(frame.subtract(eye).scale(2)),
                    ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, CollisionContext.empty()));
                Vec3 offset = hit.getLocation().subtract(Vec3.atCenterOf(hit.getBlockPos()));
                helper.assertTrue(Math.abs(offset.x) <= 1 && Math.abs(offset.y) <= 1 && Math.abs(offset.z) <= 1,
                    "the server would reject the click on slot " + slot);

                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.SLIME_BALL, 2));
                click(helper, player, hit);
                helper.assertTrue(zoetrope.getFrame(slot).is(Items.SLIME_BALL), "clicking slot " + slot + " missed it");
                helper.assertTrue(player.getMainHandItem().getCount() == 1, "should use exactly one item");
            }
        }).thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void swapsAndTakesFramesWithoutLosingItems(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        BlockHitResult south = hitSlotZero(zoetrope);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE));
        click(helper, player, south);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        click(helper, player, south);
        helper.assertTrue(zoetrope.getFrame(0).is(Items.STICK), "should have swapped in the stick");
        helper.assertTrue(player.getInventory().countItem(Items.APPLE) == 1, "should have handed the apple back");

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        click(helper, player, south);
        helper.assertTrue(zoetrope.getFrame(0).isEmpty(), "should have emptied the slot");
        helper.assertTrue(player.getMainHandItem().is(Items.STICK), "should have handed the stick over");
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void refusesFilledContainers(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (Item item : List.of(Items.SHULKER_BOX, CreateZoetrope.ZOETROPE_ITEM)) {
            ItemStack full = new ItemStack(item);
            full.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIRT))));
            player.setItemInHand(InteractionHand.MAIN_HAND, full);
            click(helper, player, hitSlotZero(zoetrope));
            helper.assertTrue(zoetrope.getFrame(0).isEmpty(), "accepted a filled " + item);
            helper.assertTrue(player.getMainHandItem() == full && full.getCount() == 1, "lost a filled " + item);
        }
        helper.succeed();
    }

    /** Create has containers of its own, which don't keep their items where the game does. */
    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void refusesFilledPackagesAndToolboxes(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack emptyToolbox = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("create", "brown_toolbox")));
        for (ItemStack full : List.of(PackageItem.containing(List.of(new ItemStack(Items.DIRT))), filledToolbox(helper, emptyToolbox))) {
            player.setItemInHand(InteractionHand.MAIN_HAND, full);
            click(helper, player, hitSlotZero(zoetrope));
            helper.assertTrue(zoetrope.getFrame(0).isEmpty(), "accepted a filled " + full.getItem());
            helper.assertTrue(player.getMainHandItem() == full && full.getCount() == 1, "lost a filled " + full.getItem());
            helper.assertFalse(zoetrope.getContainer().canPlaceItem(0, full), "a hopper could put in a filled " + full.getItem());
        }
        helper.assertTrue(zoetrope.getContainer().canPlaceItem(0, emptyToolbox), "refused an empty toolbox");
        helper.succeed();
    }

    /** One that was filled as a block and then picked up. */
    private static ItemStack filledToolbox(GameTestHelper helper, ItemStack toolbox) {
        BlockPos pos = CENTER.above(3);
        helper.setBlock(pos, ((BlockItem) toolbox.getItem()).getBlock());
        ToolboxBlockEntity entity = helper.getBlockEntity(pos, ToolboxBlockEntity.class);
        entity.inventory.setItem(0, new ItemStack(Items.DIRT));
        ItemStack filled = toolbox.copy();
        filled.applyComponents(entity.collectComponents());
        helper.setBlock(pos, Blocks.AIR);
        return filled;
    }

    // Clipboard

    /** With real clicks, because they have to be caught before they reach the block. */
    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void aClipboardCopiesThePosesFromEveryBlock(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        ServerPlayer player = FakePlayer.get(helper.getLevel());
        Vec3 beside = Vec3.atCenterOf(zoetrope.getBlockPos()).add(0, 0, 2.5);
        player.setPos(beside.x, beside.y, beside.z);
        ItemStack clipboard = new ItemStack(AllItems.CLIPBOARD);
        player.setItemInHand(InteractionHand.MAIN_HAND, clipboard);
        helper.startSequence().thenExecuteAfter(2, () -> {
            for (int x = -1; x <= 1; x++) {
                for (int z = -1; z <= 1; z++) {
                    fill(helper);
                    BlockPos pos = zoetrope.getBlockPos().offset(x, 0, z);
                    player.gameMode.useItemOn(player, helper.getLevel(), clipboard, InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
                    assertFilled(helper, zoetrope);

                    // Now something else is in there, which has to stay
                    for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++) {
                        zoetrope.setFrame(slot, new ItemStack(Items.APPLE));
                        zoetrope.setPose(slot, FramePose.DEFAULT);
                    }
                    player.gameMode.handleBlockBreakAction(pos, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                        Direction.UP, 320, 0);
                    assertFootprint(helper, true);
                    for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++) {
                        helper.assertTrue(zoetrope.getPose(slot).equals(samplePose(slot)),
                            "did not paste the pose of slot " + slot + " at " + x + ", " + z);
                        helper.assertTrue(zoetrope.getFrame(slot).is(Items.APPLE), "changed the item in slot " + slot);
                    }
                }
            }
        }).thenSucceed();
    }

    /** The clipboard also keeps the settings of other blocks. */
    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void aClipboardWithoutPosesChangesNothing(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        fill(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        helper.assertTrue(!zoetrope.readFromClipboard(TagValueInput.create(ProblemReporter.DISCARDING,
            helper.getLevel().registryAccess(), new CompoundTag()), player, Direction.UP, false), "pasted poses that were never copied");
        assertFilled(helper, zoetrope);
        helper.succeed();
    }

    // Rotation and strobe

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void turnsWithAShaftBelowAndLocksItsFrames(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        helper.setBlock(CENTER.below(), AllBlocks.CREATIVE_MOTOR.defaultBlockState()
            .setValue(CreativeMotorBlock.FACING, Direction.UP));
        helper.startSequence().thenExecuteAfter(5, () -> {
            helper.assertTrue(Math.abs(zoetrope.getSpeed()) == 16, "expected 16 RPM, got " + zoetrope.getSpeed());
            helper.assertTrue(zoetrope.calculateStressApplied() == 2, "expected a stress impact of 2");
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE));
            click(helper, player, hitSlotZero(zoetrope));
            helper.assertTrue(zoetrope.getFrame(0).isEmpty(), "changed a frame while spinning");
        }).thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void redstoneAtTheRimWorksTheStrobe(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        BlockPos besideCorner = CENTER.offset(2, 0, 1);
        helper.startSequence()
            .thenExecuteAfter(2, () -> fill(helper))
            .thenExecute(() -> helper.setBlock(besideCorner, Blocks.REDSTONE_BLOCK))
            .thenExecuteAfter(1, () -> helper.assertBlockProperty(CENTER, ZoetropeBlock.POWERED, true))
            .thenExecute(() -> helper.setBlock(besideCorner, Blocks.AIR))
            .thenExecuteAfter(1, () -> helper.assertBlockProperty(CENTER, ZoetropeBlock.POWERED, false))
            .thenExecute(() -> assertFilled(helper, zoetrope))
            .thenSucceed();
    }

    /** The point of the whole mod: fixed places on the rim, showing the frames in order. */
    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void strobeShowsFramesInOrder(GameTestHelper helper) {
        double rpm = 64;
        double ticksPerFrame = 20 / FrameLayout.framesPerSecond(rpm);
        int previous = -1;
        for (int frame = 0; frame < 30; frame++) {
            int shown = -1;
            for (double part : new double[] {0.1, 0.5, 0.9}) {
                double angle = FrameLayout.drumAngle((frame + part) * ticksPerFrame, rpm, true);
                helper.assertTrue(angle % FrameLayout.STEP == 0, "the drum stopped between two slots");
                int front = -1;
                for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++)
                    if ((Math.round(angle + FrameLayout.slotAngle(slot)) % 360 + 360) % 360 == 0)
                        front = slot;
                helper.assertTrue(shown == -1 || shown == front, "the picture changed part way through a frame");
                shown = front;
            }
            helper.assertTrue(previous == -1 || shown == (previous + 1) % ZoetropeBlockEntity.SLOTS,
                "expected the frame after " + previous + ", got " + shown);
            previous = shown;
        }
        helper.succeed();
    }

    // Machines

    @GameTest(structure = STRUCTURE, maxTicks = 200)
    public void aHopperFillsTheSlotsInOrder(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        ItemStack full = new ItemStack(Items.SHULKER_BOX);
        full.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(new ItemStack(Items.DIRT))));
        helper.startSequence().thenIdle(2)
            .thenExecute(() -> {
                zoetrope.setFrame(1, new ItemStack(Items.EGG));
                hopper(helper, CENTER.offset(2, 0, 1), Direction.WEST, new ItemStack(Items.APPLE), full, new ItemStack(Items.STICK, 2));
            })
            .thenWaitUntil(() -> helper.assertTrue(zoetrope.countFrames() == 4, "expected 4 frames, got " + zoetrope.countFrames()))
            .thenExecuteAfter(20, () -> {
                List<Item> expected = List.of(Items.APPLE, Items.EGG, Items.STICK, Items.STICK, Items.AIR);
                for (int slot = 0; slot < expected.size(); slot++)
                    helper.assertTrue(zoetrope.getFrame(slot).is(expected.get(slot)) && zoetrope.getFrame(slot).getCount() <= 1,
                        "slot " + slot + " has " + zoetrope.getFrame(slot));
                HopperBlockEntity hopper = helper.getBlockEntity(CENTER.offset(2, 0, 1), HopperBlockEntity.class);
                helper.assertTrue(ItemStack.matches(hopper.getItem(1), full), "the filled shulker box is gone");
                helper.assertTrue(hopper.countItem(Items.APPLE) + hopper.countItem(Items.STICK) == 0, "an item was copied");
            })
            .thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 200)
    public void aHopperWaitsUntilTheDrumStandsStill(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        motor(helper);
        helper.startSequence()
            .thenWaitUntil(() -> helper.assertTrue(zoetrope.getSpeed() != 0, "it does not turn"))
            .thenExecute(() -> hopper(helper, CENTER.above(), Direction.DOWN, new ItemStack(Items.APPLE)))
            .thenExecuteAfter(40, () -> helper.assertTrue(!zoetrope.hasFrames(), "a frame was put in while spinning"))
            .thenExecute(() -> helper.setBlock(CENTER.below(), Blocks.AIR))
            .thenWaitUntil(() -> helper.assertTrue(zoetrope.getFrame(0).is(Items.APPLE), "the apple did not go in"))
            .thenSucceed();
    }

    /** One that was there before hoppers worked at all must not take an animation apart. */
    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void aHopperUnderTheRimTakesNothing(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        fill(helper);
        hopper(helper, CENTER.offset(1, -1, 1), Direction.DOWN);
        hopper(helper, CENTER.offset(1, -1, 0), Direction.DOWN);
        helper.startSequence().thenExecuteAfter(40, () -> assertFilled(helper, zoetrope)).thenSucceed();
    }

    /** Create's funnels do this through whatever the loader has for moving items. */
    @GameTest(structure = STRUCTURE, maxTicks = 300)
    public void funnelsPutFramesInAndTakeThemOut(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        BlockPos in = CENTER.offset(1, 1, 1);
        BlockPos out = CENTER.offset(-2, 0, 1);
        helper.startSequence().thenIdle(2)
            .thenExecute(() -> {
                helper.setBlock(in, funnel(Direction.UP, false));
                zoetrope.setPose(0, samplePose(3));
            })
            .thenExecuteAfter(10, () -> {
                Vec3 at = helper.absoluteVec(Vec3.atCenterOf(in));
                ItemEntity thrown = new ItemEntity(helper.getLevel(), at.x, at.y + 0.5, at.z, new ItemStack(Items.APPLE, 3), 0, 0, 0);
                helper.getLevel().addFreshEntity(thrown);
            })
            .thenWaitUntil(() -> helper.assertTrue(zoetrope.countFrames() == 3, "expected 3 frames, got " + zoetrope.countFrames()))
            .thenExecute(() -> {
                helper.assertTrue(zoetrope.getFrame(0).getCount() == 1, "more than one item in a slot");
                helper.setBlock(in, Blocks.AIR);
                helper.setBlock(out, funnel(Direction.WEST, true));
            })
            .thenWaitUntil(() -> helper.assertTrue(zoetrope.countFrames() == 0, "still has " + zoetrope.countFrames() + " frames"))
            .thenExecute(() -> {
                int apples = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(CENTER)).inflate(4))
                    .stream().filter(item -> item.getItem().is(Items.APPLE)).mapToInt(item -> item.getItem().getCount()).sum();
                helper.assertTrue(apples == 3, "put in 3 apples, and got " + apples + " back");
                helper.assertTrue(zoetrope.getPose(0).equals(samplePose(3)), "the pose left with the item");
            })
            .thenSucceed();
    }

    /** Create Fly doesn't use it, but other mods find their way to the slots through Fabric's own lookup. */
    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void otherModsFindTheSlots(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        helper.startSequence().thenExecuteAfter(2, () -> {
            for (BlockPos pos : List.of(CENTER, CENTER.offset(1, 0, 1))) {
                Storage<ItemVariant> slots = ItemStorage.SIDED.find(helper.getLevel(), helper.absolutePos(pos), Direction.UP);
                helper.assertTrue(slots != null, "found no slots at " + pos);
                int before = zoetrope.countFrames();
                try (Transaction transaction = Transaction.openOuter()) {
                    helper.assertTrue(slots.insert(ItemVariant.of(Items.APPLE), 2, transaction) == 2, "refused two apples");
                }
                helper.assertTrue(zoetrope.countFrames() == before, "kept what was only tried out");
                try (Transaction transaction = Transaction.openOuter()) {
                    slots.insert(ItemVariant.of(Items.APPLE), 2, transaction);
                    transaction.commit();
                }
                helper.assertTrue(zoetrope.countFrames() == before + 2, "did not put in two apples");
            }
        }).thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void aFunnelOnTopTakesAFrameOut(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        helper.startSequence().thenIdle(2)
            .thenExecute(() -> {
                zoetrope.setFrame(5, new ItemStack(Items.APPLE));
                helper.setBlock(CENTER.above(), funnel(Direction.UP, true));
            })
            .thenWaitUntil(() -> helper.assertTrue(zoetrope.countFrames() == 0, "the frame is still in there"))
            .thenSucceed();
    }

    /** Funnels and the like remember what they are attached to. */
    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void aBrokenZoetropeTakesNoMoreItems(GameTestHelper helper) {
        place(helper);
        FrameContainer slots = new FrameContainer(helper.getLevel(), helper.absolutePos(CENTER));
        helper.assertTrue(slots.canPlaceItem(0, new ItemStack(Items.APPLE)), "refused an apple");
        helper.setBlock(CENTER, Blocks.AIR);
        helper.assertTrue(!slots.canPlaceItem(0, new ItemStack(Items.APPLE)), "took an apple after it was gone");
        helper.assertTrue(slots.isEmpty() && slots.getItem(0).isEmpty(), "still has frames");
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 200)
    public void aComparatorReadsWhichFrameALensShows(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        BlockPos lens = CENTER.east(2);
        BlockPos comparator = lens.north();
        List<Integer> signals = new ArrayList<>();
        helper.setBlock(comparator.below(), Blocks.STONE);
        helper.startSequence().thenIdle(2)
            .thenExecute(() -> {
                helper.setBlock(lens, CreateZoetrope.PROJECTION_LENS.defaultBlockState().setValue(ProjectionLensBlock.FACING, Direction.EAST));
                helper.setBlock(comparator, Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.SOUTH));
            })
            .thenWaitUntil(() -> {
                int expected = 1 + FrameLayout.slotFacing(Direction.EAST, 0);
                helper.assertTrue(signal(helper, comparator) == expected, "expected " + expected + " while it stands still, got "
                    + signal(helper, comparator));
            })
            .thenExecute(() -> motor(helper))
            .thenWaitUntil(() -> helper.assertTrue(zoetrope.getSpeed() == 16, "it does not turn"))
            .thenIdle(10)
            // 6.25 ticks for each frame, so this sees more than a whole turn
            .thenExecuteFor(90, () -> {
                int signal = signal(helper, comparator);
                if (signals.isEmpty() || signals.getLast() != signal)
                    signals.add(signal);
            })
            .thenExecute(() -> {
                helper.assertTrue(signals.size() >= 13, "expected a whole turn, got " + signals);
                for (int i = 1; i < signals.size(); i++)
                    helper.assertTrue(signals.get(i) == signals.get(i - 1) % ZoetropeBlockEntity.SLOTS + 1, "not in order: " + signals);
                helper.setBlock(CENTER, Blocks.AIR);
            })
            .thenWaitUntil(() -> helper.assertTrue(signal(helper, comparator) == 0, "still a signal without a zoetrope"))
            .thenSucceed();
    }

    // Projection

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void aLensFitsTheSideThatWasClickedAndTurnsOnTheStrobe(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        GameTestSequence sequence = helper.startSequence().thenIdle(2);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos lens = CENTER.relative(side, 2);
            sequence.thenExecute(() -> {
                // on a corner block of the drum, to one side of where the lens has to end up
                BlockPos clicked = helper.absolutePos(CENTER.relative(side).relative(side.getClockWise()));
                Vec3 at = Vec3.atCenterOf(zoetrope.getBlockPos()).add(Vec3.atLowerCornerOf(side.getUnitVec3i()).scale(1.2))
                    .add(Vec3.atLowerCornerOf(side.getClockWise().getUnitVec3i()).scale(0.6));
                BlockHitResult hit = new BlockHitResult(at, Direction.UP, clicked, false);
                ItemStack stack = new ItemStack(CreateZoetrope.PROJECTION_LENS_ITEM);
                player.setItemInHand(InteractionHand.MAIN_HAND, stack);
                click(helper, player, hit);
                stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
                helper.assertBlockProperty(lens, ProjectionLensBlock.FACING, side);
                helper.assertTrue(!zoetrope.hasFrames(), "the lens was put in as a frame");
                ProjectionLensBlockEntity entity = helper.getBlockEntity(lens, ProjectionLensBlockEntity.class);
                helper.assertTrue(entity.getZoetrope() == zoetrope, "the lens did not find its zoetrope");
            }).thenExecuteAfter(1, () -> {
                helper.assertBlockProperty(CENTER, ZoetropeBlock.POWERED, true);
                helper.setBlock(lens, Blocks.AIR);
            }).thenExecuteAfter(1, () -> helper.assertBlockProperty(CENTER, ZoetropeBlock.POWERED, false));
        }
        sequence.thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void turningALensAwayTurnsOffTheStrobe(GameTestHelper helper) {
        place(helper);
        BlockPos lens = CENTER.north(2);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AllItems.WRENCH));
        helper.startSequence().thenIdle(2)
            .thenExecute(() -> helper.setBlock(lens, CreateZoetrope.PROJECTION_LENS))
            .thenExecuteAfter(1, () -> {
                helper.assertBlockProperty(CENTER, ZoetropeBlock.POWERED, true);
                BlockPos pos = helper.absolutePos(lens);
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
                player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
                helper.assertBlockProperty(lens, ProjectionLensBlock.FACING, Direction.EAST);
            })
            .thenExecuteAfter(1, () -> helper.assertBlockProperty(CENTER, ZoetropeBlock.POWERED, false))
            .thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void aLensLooksThroughGlassToTheFirstWall(GameTestHelper helper) {
        BlockPos pos = new BlockPos(0, 3, 4);
        helper.setBlock(pos, CreateZoetrope.PROJECTION_LENS.defaultBlockState()
            .setValue(ProjectionLensBlock.FACING, Direction.EAST));
        helper.setBlock(pos.east(3), Blocks.GLASS);
        helper.setBlock(pos.east(6), Blocks.STONE);
        helper.setBlock(pos.east(8), Blocks.STONE);
        ProjectionLensBlockEntity lens = helper.getBlockEntity(pos, ProjectionLensBlockEntity.class);
        helper.assertTrue(lens.findWall() == 6, "expected the wall 6 blocks away, got " + lens.findWall());
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void aWrenchOnItsSideAimsALens(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = place(helper);
        zoetrope.setFrame(0, new ItemStack(Items.APPLE));
        BlockPos pos = CENTER.south(2);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AllItems.WRENCH));
        GameTestSequence sequence = helper.startSequence().thenIdle(2)
            .thenExecute(() -> helper.setBlock(pos, CreateZoetrope.PROJECTION_LENS.defaultBlockState()
                .setValue(ProjectionLensBlock.FACING, Direction.SOUTH)))
            .thenExecute(() -> helper.getBlockEntity(pos, ProjectionLensBlockEntity.class).setSize(9));
        for (LensAim aim : List.of(LensAim.UP, LensAim.DOWN, LensAim.AHEAD)) {
            sequence.thenExecuteAfter(1, () -> {
                BlockPos at = helper.absolutePos(pos);
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(at), Direction.EAST, at, false);
                player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            }).thenExecuteAfter(1, () -> {
                helper.assertBlockProperty(pos, ProjectionLensBlock.AIM, aim);
                helper.assertBlockProperty(pos, ProjectionLensBlock.FACING, Direction.SOUTH);
                helper.assertBlockProperty(CENTER, ZoetropeBlock.POWERED, true);
                ProjectionLensBlockEntity lens = helper.getBlockEntity(pos, ProjectionLensBlockEntity.class);
                helper.assertTrue(lens.getZoetrope() == zoetrope && lens.getFrameNumber() == 1, "lost its zoetrope");
                helper.assertTrue(lens.getSize() == 9, "forgot its size");
            });
        }
        sequence.thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void anAimedLensLooksForTheCeilingOrTheFloor(GameTestHelper helper) {
        helper.setBlock(CENTER.east(2), Blocks.STONE);
        helper.setBlock(CENTER.above(1), Blocks.GLASS);
        helper.setBlock(CENTER.above(4), Blocks.STONE);
        helper.setBlock(CENTER.below(1), Blocks.AIR);
        helper.setBlock(CENTER.below(2), Blocks.STONE);
        for (LensAim aim : LensAim.values()) {
            int distance = aimedLens(helper, aim).findWall();
            int expected = aim == LensAim.UP ? 4 : 2;
            helper.assertTrue(distance == expected, "aimed " + aim + ", expected " + expected + " blocks, got " + distance);
        }
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void onlyStainedGlassRightInFrontColorsTheLight(GameTestHelper helper) {
        for (LensAim aim : LensAim.values()) {
            BlockPos front = CENTER.relative(aim.bend(Direction.EAST));
            int plain = aimedLens(helper, aim).findLightColor();
            for (String glass : List.of("red_stained_glass", "red_stained_glass_pane")) {
                helper.setBlock(front, BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(glass)));
                int color = aimedLens(helper, aim).findLightColor();
                helper.assertTrue(color == (DyeColor.RED.getTextureDiffuseColor() & 0xFFFFFF), glass + " made the light " + Integer.toHexString(color));
                helper.setBlock(front, Blocks.GLASS);
                helper.assertTrue(aimedLens(helper, aim).findLightColor() == plain, "clear glass colored the light");
                helper.setBlock(front, Blocks.AIR);
            }
            helper.setBlock(front.relative(aim.bend(Direction.EAST)), BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("red_stained_glass")));
            helper.assertTrue(aimedLens(helper, aim).findLightColor() == plain, "a window further away colored the light");
        }
        helper.succeed();
    }

    private static ProjectionLensBlockEntity aimedLens(GameTestHelper helper, LensAim aim) {
        helper.setBlock(CENTER, CreateZoetrope.PROJECTION_LENS.defaultBlockState()
            .setValue(ProjectionLensBlock.FACING, Direction.EAST).setValue(ProjectionLensBlock.AIM, aim));
        return helper.getBlockEntity(CENTER, ProjectionLensBlockEntity.class);
    }

    /** The picture has to be the frame a player sees on that side of the drum. */
    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void aLensShowsTheFrameOnItsSide(GameTestHelper helper) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            Vec3 rim = Vec3.atCenterOf(BlockPos.ZERO).add(Vec3.atLowerCornerOf(side.getUnitVec3i()));
            int still = FrameLayout.slotAt(BlockPos.ZERO, rim);
            helper.assertTrue(FrameLayout.slotFacing(side, 0) == still, "wrong frame on the " + side + " side");
            helper.assertTrue(FrameLayout.slotFacing(side, FrameLayout.STEP) == (still + 1) % ZoetropeBlockEntity.SLOTS,
                "should move on to the next frame on the " + side + " side");
        }
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void aLensRemembersItsSize(GameTestHelper helper) {
        helper.setBlock(CENTER, CreateZoetrope.PROJECTION_LENS);
        ProjectionLensBlockEntity lens = helper.getBlockEntity(CENTER, ProjectionLensBlockEntity.class);
        helper.assertTrue(lens.getSize() == 3, "expected a new lens to be set to 3, got " + lens.getSize());
        lens.setSize(7);
        CompoundTag tag = lens.saveWithFullMetadata(helper.getLevel().registryAccess());
        BlockEntity loaded = BlockEntity.loadStatic(lens.getBlockPos(), lens.getBlockState(), tag, helper.getLevel().registryAccess());
        helper.assertTrue(((ProjectionLensBlockEntity) loaded).getSize() == 7, "forgot its size");
        helper.succeed();
    }

    // The screen

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void aScreenCatchesOnlyTheLightThatGoesStraightThroughIt(GameTestHelper helper) {
        BlockPos pos = new BlockPos(0, 3, 4);
        helper.setBlock(pos, CreateZoetrope.PROJECTION_LENS.defaultBlockState().setValue(ProjectionLensBlock.FACING, Direction.EAST));
        helper.setBlock(pos.east(3), screen(Direction.Axis.Z));
        helper.setBlock(pos.east(5), screen(Direction.Axis.X));
        helper.setBlock(pos.east(7), Blocks.STONE);
        ProjectionLensBlockEntity lens = helper.getBlockEntity(pos, ProjectionLensBlockEntity.class);
        helper.assertTrue(lens.findWall() == 5, "expected the screen 5 blocks away, got " + lens.findWall());
        helper.setBlock(pos.east(5), Blocks.AIR);
        helper.assertTrue(lens.findWall() == 7, "expected the wall 7 blocks away, got " + lens.findWall());
        for (LensAim aim : List.of(LensAim.UP, LensAim.DOWN)) {
            BlockPos above = CENTER.relative(aim.bend(Direction.EAST));
            helper.setBlock(above, screen(Direction.Axis.X));
            int distance = aimedLens(helper, aim).findWall();
            helper.assertTrue(distance != 1, "a screen caught the light along its edge, aimed " + aim);
            helper.setBlock(above, Blocks.AIR);
        }
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void screensSideBySideJoinUp(GameTestHelper helper) {
        for (BlockPos pos : List.of(CENTER, CENTER.above(), CENTER.south()))
            helper.setBlock(pos, screen(Direction.Axis.X));
        // One in front, and one that hangs the other way
        helper.setBlock(CENTER.east(), screen(Direction.Axis.X));
        helper.setBlock(CENTER.north(), screen(Direction.Axis.Z));
        assertJoined(helper, CENTER, Direction.UP, Direction.SOUTH);
        assertJoined(helper, CENTER.above(), Direction.DOWN);
        assertJoined(helper, CENTER.south(), Direction.NORTH);
        assertJoined(helper, CENTER.east());
        assertJoined(helper, CENTER.north());
        helper.setBlock(CENTER.above(), Blocks.AIR);
        assertJoined(helper, CENTER, Direction.SOUTH);

        // Create's schematics turn blocks without letting them look at each other
        BlockState corner = helper.getBlockState(CENTER);
        BlockState turned = corner.rotate(Rotation.CLOCKWISE_90);
        helper.assertTrue(turned == screen(Direction.Axis.Z).setValue(BlockStateProperties.WEST, true), "turned into " + turned);
        helper.assertTrue(turned.rotate(Rotation.COUNTERCLOCKWISE_90) == corner, "did not turn back");
        BlockState mirrored = corner.mirror(Mirror.LEFT_RIGHT);
        helper.assertTrue(mirrored == screen(Direction.Axis.X).setValue(BlockStateProperties.NORTH, true), "mirrored into " + mirrored);
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void clickingAScreenWithAnotherOneMakesItBigger(GameTestHelper helper) {
        helper.setBlock(CENTER, screen(Direction.Axis.Z));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CreateZoetrope.PROJECTION_SCREEN_ITEM, 4));
        BlockPos pos = helper.absolutePos(CENTER);
        Vec3 front = Vec3.atCenterOf(pos).add(0, 0, 0.1);
        BlockHitResult right = new BlockHitResult(front.add(0.4, 0.1, 0), Direction.SOUTH, pos, false);
        click(helper, player, right);
        click(helper, player, right);
        click(helper, player, new BlockHitResult(front.add(0.1, 0.4, 0), Direction.SOUTH, pos, false));
        assertJoined(helper, CENTER, Direction.EAST, Direction.UP);
        assertJoined(helper, CENTER.east(), Direction.WEST, Direction.EAST);
        assertJoined(helper, CENTER.east(2), Direction.WEST);
        assertJoined(helper, CENTER.above(), Direction.DOWN);
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "should have used 3, has " + player.getMainHandItem().getCount() + " of 4 left");

        // With something in the way, it goes on the next side instead
        helper.setBlock(CENTER.east(3), Blocks.STONE);
        click(helper, player, right);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "did not use the last one");
        helper.assertTrue(helper.getBlockState(CENTER.east(3)).is(Blocks.STONE), "replaced a stone block");
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void aWrenchTurnsAScreen(GameTestHelper helper) {
        helper.setBlock(CENTER, screen(Direction.Axis.Z));
        helper.setBlock(CENTER.north(), screen(Direction.Axis.X));
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AllItems.WRENCH));
        BlockPos pos = helper.absolutePos(CENTER);
        BlockHitResult front = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0, 0.1), Direction.SOUTH, pos, false);
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, front));
        helper.assertBlockProperty(CENTER, ProjectionScreenBlock.AXIS, Direction.Axis.X);
        assertJoined(helper, CENTER, Direction.NORTH);
        assertJoined(helper, CENTER.north(), Direction.SOUTH);
        helper.succeed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void aBrokenScreenDropsItself(GameTestHelper helper) {
        helper.setBlock(CENTER, screen(Direction.Axis.Z));
        helper.getLevel().destroyBlock(helper.absolutePos(CENTER), true);
        helper.assertTrue(onlyDrop(helper).is(CreateZoetrope.PROJECTION_SCREEN_ITEM), "dropped " + onlyDrop(helper));
        helper.succeed();
    }

    private static BlockState screen(Direction.Axis axis) {
        return CreateZoetrope.PROJECTION_SCREEN.defaultBlockState().setValue(ProjectionScreenBlock.AXIS, axis);
    }

    private static void assertJoined(GameTestHelper helper, BlockPos pos, Direction... sides) {
        BlockState state = helper.getBlockState(pos);
        helper.assertTrue(state.is(CreateZoetrope.PROJECTION_SCREEN), "no screen at " + pos + ", but " + state);
        for (Direction side : Direction.values())
            helper.assertTrue(state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side)) == List.of(sides).contains(side),
                "wrong on the " + side + " side of " + pos + ": " + state);
    }

    // Schematics

    /** The way Create's Schematicannon builds a block, and the way it does in creative. */
    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void aSchematicKeepsThePosesButNeverTheItems(GameTestHelper helper) {
        ZoetropeBlockEntity original = place(helper);
        fill(helper);
        CompoundTag data = BlockHelper.prepareBlockEntityData(helper.getLevel(), original.getBlockState(), original);
        helper.setBlock(CENTER, Blocks.AIR);
        BlockHelper.placeSchematicBlock(helper.getLevel(), CreateZoetrope.ZOETROPE.defaultBlockState(), helper.absolutePos(CENTER),
            new ItemStack(CreateZoetrope.ZOETROPE_ITEM), data);
        ZoetropeBlockEntity copy = helper.getBlockEntity(CENTER, ZoetropeBlockEntity.class);
        helper.assertTrue(copy != original && copy.countFrames() == 0, "copied " + copy.countFrames() + " items");
        for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++)
            helper.assertTrue(copy.getPose(slot).equals(samplePose(slot)), "lost the pose of slot " + slot);
        helper.startSequence().thenExecuteAfter(2, () -> assertFootprint(helper, true)).thenSucceed();
    }

    @GameTest(structure = STRUCTURE, maxTicks = 100)
    public void everyBlockCanBeCrafted(GameTestHelper helper) {
        for (String name : List.of("zoetrope", "projection_lens", "projection_screen")) {
            ResourceKey<Recipe<?>> key = ResourceKey.create(Registries.RECIPE, CreateZoetrope.id(name));
            Recipe<?> recipe = helper.getLevel().recipeAccess().byKey(key).map(RecipeHolder::value).orElse(null);
            helper.assertTrue(recipe != null, "the recipe for the " + name + " did not load");
            helper.assertTrue(!recipe.placementInfo().isImpossibleToPlace(), "an ingredient of the " + name + " does not exist");
        }
        helper.succeed();
    }

    // Helpers

    private static ZoetropeBlockEntity place(GameTestHelper helper) {
        helper.setBlock(CENTER, CreateZoetrope.ZOETROPE);
        return helper.getBlockEntity(CENTER, ZoetropeBlockEntity.class);
    }

    private static void motor(GameTestHelper helper) {
        helper.setBlock(CENTER.below(), AllBlocks.CREATIVE_MOTOR.defaultBlockState().setValue(CreativeMotorBlock.FACING, Direction.UP));
    }

    private static void hopper(GameTestHelper helper, BlockPos pos, Direction facing, ItemStack... items) {
        helper.setBlock(pos, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, facing));
        HopperBlockEntity hopper = helper.getBlockEntity(pos, HopperBlockEntity.class);
        for (int slot = 0; slot < items.length; slot++)
            hopper.setItem(slot, items[slot].copy());
    }

    private static BlockState funnel(Direction facing, boolean extracting) {
        return AllBlocks.ANDESITE_FUNNEL.defaultBlockState().setValue(FunnelBlock.FACING, facing)
            .setValue(FunnelBlock.EXTRACTING, extracting);
    }

    private static int signal(GameTestHelper helper, BlockPos comparator) {
        return helper.getBlockEntity(comparator, ComparatorBlockEntity.class).getOutputSignal();
    }

    private static ItemStack sampleFrame(int slot) {
        return new ItemStack(slot % 2 == 0 ? Items.SLIME_BALL : Items.CREEPER_HEAD);
    }

    private static FramePose samplePose(int slot) {
        return new FramePose(slot, slot * 10, -slot * 15);
    }

    private static void fill(GameTestHelper helper) {
        ZoetropeBlockEntity zoetrope = helper.getBlockEntity(CENTER, ZoetropeBlockEntity.class);
        for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++) {
            zoetrope.setFrame(slot, sampleFrame(slot));
            zoetrope.setPose(slot, samplePose(slot));
        }
    }

    private static void assertFilled(GameTestHelper helper, ZoetropeBlockEntity zoetrope) {
        for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++) {
            helper.assertTrue(ItemStack.matches(zoetrope.getFrame(slot), sampleFrame(slot)), "wrong item in slot " + slot);
            helper.assertTrue(zoetrope.getPose(slot).equals(samplePose(slot)), "wrong pose in slot " + slot);
        }
    }

    private static void assertFilled(GameTestHelper helper, ItemStack item) {
        ZoetropeBlockEntity zoetrope = new ZoetropeBlockEntity(BlockPos.ZERO, CreateZoetrope.ZOETROPE.defaultBlockState());
        zoetrope.applyComponentsFromItemStack(item);
        assertFilled(helper, zoetrope);
    }

    private static ItemStack onlyDrop(GameTestHelper helper) {
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class,
            new AABB(helper.absolutePos(CENTER)).inflate(4));
        helper.assertTrue(drops.size() == 1 && drops.getFirst().getItem().getCount() == 1,
            "expected a single item, got " + drops.stream().map(ItemEntity::getItem).toList());
        return drops.getFirst().getItem();
    }

    private static void assertFootprint(GameTestHelper helper, boolean present) {
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                BlockState expected = !present ? Blocks.AIR.defaultBlockState()
                    : x == 0 && z == 0 ? CreateZoetrope.ZOETROPE.defaultBlockState()
                    : ZoetropeEdgeBlock.stateFor(x, z);
                BlockState actual = helper.getBlockState(CENTER.offset(x, 0, z));
                helper.assertTrue(actual == expected, "expected " + expected + " at " + x + ", " + z + ", got " + actual);
            }
        }
    }

    private static BlockHitResult hitSlotZero(ZoetropeBlockEntity zoetrope) {
        BlockPos pos = zoetrope.getBlockPos();
        return new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.375, 0.45), Direction.UP, pos, false);
    }

    private static void click(GameTestHelper helper, Player player, BlockHitResult hit) {
        helper.getLevel().getBlockState(hit.getBlockPos()).useItemOn(player.getMainHandItem(), helper.getLevel(), player,
            InteractionHand.MAIN_HAND, hit);
    }

    /** Ponder reads schematics as they are, without converting them from an older Minecraft version. */
    @GameTest(structure = STRUCTURE)
    public void ponderSchematicsMatchThisVersion(GameTestHelper helper) throws IOException {
        for (String name : List.of("zoetrope", "projection_lens", "projection_screen")) {
            StructureTemplate schematic = new StructureTemplate();
            try (InputStream file = CreateZoetrope.class.getResourceAsStream("/assets/createzoetrope/ponder/" + name + ".nbt")) {
                schematic.load(BuiltInRegistries.BLOCK, NbtIo.readCompressed(file, NbtAccounter.unlimitedHeap()));
            }
            for (Block block : List.of(CreateZoetrope.ZOETROPE, CreateZoetrope.ZOETROPE_EDGE, Blocks.SNOW_BLOCK)) {
                int expected = block == CreateZoetrope.ZOETROPE ? 1 : 8;
                int found = schematic.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), block).size();
                helper.assertTrue(found >= expected, name + ".nbt has only " + found + " of " + block);
            }
            // Ponder leaves out whatever the scene puts higher up than what is in the schematic
            int screens = schematic.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), CreateZoetrope.PROJECTION_SCREEN).size();
            helper.assertTrue(screens == (name.equals("projection_screen") ? 25 : 0), name + ".nbt has " + screens + " screens");
        }
        helper.succeed();
    }
}
