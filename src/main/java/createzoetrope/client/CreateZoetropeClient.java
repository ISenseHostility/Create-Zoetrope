package createzoetrope.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.zurrtum.create.api.behaviour.BlockEntityBehaviour;
import com.zurrtum.create.client.catnip.lang.FontHelper;
import com.zurrtum.create.client.foundation.blockEntity.behaviour.audio.KineticAudioBehaviour;
import com.zurrtum.create.client.foundation.item.ItemDescription;
import com.zurrtum.create.client.foundation.item.KineticStats;
import com.zurrtum.create.client.foundation.item.TooltipModifier;
import com.zurrtum.create.client.ponder.foundation.PonderIndex;

import createzoetrope.CreateZoetrope;
import createzoetrope.FrameLayout;
import createzoetrope.ZoetropeBlock;
import createzoetrope.ZoetropeBlockEntity;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.BlockEntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class CreateZoetropeClient implements ClientModInitializer {
    private static final int OUTLINE_COLOR = ARGB.black(102);

    @Override
    public void onInitializeClient() {
        ZoetropeRenderer.init();
        BlockEntityRendererRegistry.register(CreateZoetrope.ZOETROPE_BE, ZoetropeRenderer::new);
        BlockEntityRendererRegistry.register(CreateZoetrope.PROJECTION_LENS_BE, ProjectionLensRenderer::new);

        BlockEntityBehaviour.addClient(CreateZoetrope.ZOETROPE_BE, KineticAudioBehaviour::new);
        BlockEntityBehaviour.addClient(CreateZoetrope.ZOETROPE_BE, ZoetropeTooltip::new);
        BlockEntityBehaviour.addClient(CreateZoetrope.PROJECTION_LENS_BE, ProjectionLensTooltip::new);
        BlockEntityBehaviour.addClient(CreateZoetrope.PROJECTION_LENS_BE, PictureSizePanel::create);

        addTooltip(CreateZoetrope.ZOETROPE_ITEM);
        addTooltip(CreateZoetrope.PROJECTION_LENS_ITEM);
        addTooltip(CreateZoetrope.PROJECTION_SCREEN_ITEM);
        PonderIndex.addPlugin(new ZoetropePonderPlugin());

        ZoetropeBlock.poseScreen = PoseScreen::open;
        LevelRenderEvents.BEFORE_BLOCK_OUTLINE.register(CreateZoetropeClient::highlight);
    }

    /** Create's usual "Hold Shift" summary, plus stress figures where they apply. */
    private static void addTooltip(Item item) {
        TooltipModifier.REGISTRY.register(item, new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE)
            .andThen(TooltipModifier.mapNull(KineticStats.create(item))));
    }

    /** The slot to outline on a drum that is standing still, or -1. */
    static int highlightedSlot(ZoetropeBlockEntity zoetrope) {
        Minecraft mc = Minecraft.getInstance();
        if (zoetrope.getSpeed() != 0 || mc.player == null || mc.player.isSpectator())
            return -1;
        Screen screen = VersionSpecific.currentScreen();
        if (screen instanceof PoseScreen poseScreen)
            return poseScreen.slotBeingEdited(zoetrope);
        if (screen != null || VersionSpecific.isHudHidden() || !(mc.hitResult instanceof BlockHitResult hit)
            || !zoetrope.getBlockPos().equals(ZoetropeBlock.centerAt(mc.level, hit.getBlockPos())))
            return -1;
        return FrameLayout.slotAt(zoetrope.getBlockPos(), hit.getLocation());
    }

    /** Outlines the whole deck, instead of whichever of its nine blocks is being looked at. */
    private static boolean highlight(LevelRenderContext context, BlockOutlineRenderState outline) {
        BlockPos center = ZoetropeBlock.centerAt(Minecraft.getInstance().level, outline.pos());
        if (center == null)
            return true;
        Vec3 camera = context.levelState().cameraRenderState.pos;
        PoseStack poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(center.getX() + 0.5 - camera.x, center.getY() - camera.y, center.getZ() + 0.5 - camera.z);
        VersionSpecific.drawOutline(context, CreateZoetropeClient::drawDeck);
        poseStack.popPose();
        return false;
    }

    private static void drawDeck(PoseStack.Pose pose, VertexConsumer buffer) {
        float radius = 22.6f / 16;
        for (float y : new float[] {2.5f / 16, 6 / 16f}) {
            for (int side = 0; side < ZoetropeBlockEntity.SLOTS; side++) {
                double from = Math.toRadians((side - 0.5) * FrameLayout.STEP);
                double to = Math.toRadians((side + 0.5) * FrameLayout.STEP);
                Lines.line(pose, buffer, radius * (float) Math.sin(from), y, radius * (float) Math.cos(from),
                    radius * (float) Math.sin(to), y, radius * (float) Math.cos(to), OUTLINE_COLOR);
            }
        }
    }
}
