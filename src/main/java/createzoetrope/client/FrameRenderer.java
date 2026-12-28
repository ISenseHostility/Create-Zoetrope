package createzoetrope.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import createzoetrope.FramePose;
import createzoetrope.ZoetropeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** Draws a single frame, for both the drum and the pictures projected from it. */
final class FrameRenderer {
    /** How big a frame is, in blocks. */
    private static final float SIZE = 0.55f;
    /** Item models show blocks at half size, so they need more scaling to match flat items. */
    private static final float BLOCK_SCALE = 1f;
    private static final float BLOCK_SIZE = 0.5f;

    private FrameRenderer() {
    }

    /** Draws one frame, facing along +Z and centred on the origin before its own pose is applied. */
    static void render(ZoetropeBlockEntity zoetrope, int slot, PoseStack poseStack, MultiBufferSource buffers, int light) {
        ItemStack stack = zoetrope.getFrame(slot);
        if (stack.isEmpty())
            return;
        FramePose pose = zoetrope.getPose(slot);
        poseStack.translate(0, pose.height() / 16f, 0);
        // Items are drawn facing away from the viewer, as in an item frame, so turn them outwards
        poseStack.mulPose(Axis.YP.rotationDegrees(180 + pose.turn()));
        poseStack.mulPose(Axis.ZP.rotationDegrees(pose.tilt()));

        MapId mapId = stack.get(DataComponents.MAP_ID);
        MapItemSavedData map = MapItem.getSavedData(mapId, zoetrope.getLevel());
        if (map != null) {
            renderMap(mapId, map, poseStack, buffers, light);
            return;
        }

        ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
        BakedModel model = itemRenderer.getModel(stack, zoetrope.getLevel(), null, slot);
        float scale = model.isGui3d() ? BLOCK_SCALE : SIZE;
        poseStack.scale(scale, scale, scale);
        itemRenderer.render(stack, ItemDisplayContext.FIXED, false, poseStack, buffers, light,
            OverlayTexture.NO_OVERLAY, model);
    }

    /** How much room a frame takes up, including the corners that stick out when it is tilted or turned. */
    static float space(ZoetropeBlockEntity zoetrope, int slot) {
        ItemStack stack = zoetrope.getFrame(slot);
        FramePose pose = zoetrope.getPose(slot);
        boolean block = Minecraft.getInstance().getItemRenderer().getModel(stack, zoetrope.getLevel(), null, slot).isGui3d();
        return corners(pose.tilt()) * (block ? BLOCK_SIZE * corners(pose.turn()) : SIZE);
    }

    /** How much wider a square gets by being rotated. */
    private static float corners(int degrees) {
        double radians = Math.toRadians(degrees);
        return (float) (Math.abs(Math.cos(radians)) + Math.abs(Math.sin(radians)));
    }

    private static void renderMap(MapId id, MapItemSavedData map, PoseStack poseStack, MultiBufferSource buffers,
                                  int light) {
        poseStack.mulPose(Axis.ZP.rotationDegrees(180));
        float scale = SIZE / MapItem.IMAGE_WIDTH;
        // Both sides, so a map that turns doesn't vanish halfway round
        for (int side = 0; side < 2; side++) {
            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(side * 180));
            poseStack.scale(scale, scale, scale);
            poseStack.translate(-MapItem.IMAGE_WIDTH / 2f, -MapItem.IMAGE_HEIGHT / 2f, -0.5f);
            Minecraft.getInstance().gameRenderer.getMapRenderer().render(poseStack, buffers, id, map, true, light);
            poseStack.popPose();
        }
    }
}
