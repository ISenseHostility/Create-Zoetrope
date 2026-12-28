package createzoetrope.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import createzoetrope.FramePose;
import createzoetrope.ZoetropeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.MapRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

/** A single frame, ready to be drawn. Used for both the drum and the pictures projected from it. */
final class Frame {
    /** How big a frame is, in blocks. */
    private static final float SIZE = 0.55f;
    /** Item models show blocks at half size, so they need more scaling to match flat items. */
    private static final float BLOCK_SCALE = 1f;
    private static final float BLOCK_SIZE = 0.5f;
    /** Flat items are a sixteenth of a block thick. */
    private static final double MAX_FLAT_THICKNESS = 0.1;

    private final FramePose pose;
    private final ItemStackRenderState item = new ItemStackRenderState();
    private final boolean flat;
    private @Nullable MapRenderState map;

    private Frame(ItemModelResolver models, ItemStack stack, ZoetropeBlockEntity zoetrope, int slot) {
        pose = zoetrope.getPose(slot);
        models.updateForTopItem(item, stack, ItemDisplayContext.FIXED, zoetrope.getLevel(), null, slot);
        flat = item.getModelBoundingBox().getZsize() < MAX_FLAT_THICKNESS;

        MapId mapId = stack.get(DataComponents.MAP_ID);
        MapItemSavedData data = MapItem.getSavedData(mapId, zoetrope.getLevel());
        if (data != null) {
            map = new MapRenderState();
            Minecraft.getInstance().getMapRenderer().extractRenderState(mapId, data, map);
        }
    }

    /** The frame in a slot, or null if it is empty. */
    static @Nullable Frame extract(ItemModelResolver models, ZoetropeBlockEntity zoetrope, int slot) {
        ItemStack stack = zoetrope.getFrame(slot);
        return stack.isEmpty() ? null : new Frame(models, stack, zoetrope, slot);
    }

    /** Draws the frame facing along +Z, and centred on the origin before its own pose is applied. */
    void submit(PoseStack poseStack, SubmitNodeCollector collector, int light) {
        poseStack.pushPose();
        poseStack.translate(0, pose.height() / 16f, 0);
        // Items are drawn facing away from the viewer, as in an item frame, so turn them outwards
        poseStack.last().rotate(Axis.YP.rotationDegrees(180 + pose.turn()));
        poseStack.last().rotate(Axis.ZP.rotationDegrees(pose.tilt()));
        if (map != null) {
            submitMap(map, poseStack, collector, light);
        } else {
            float scale = flat ? SIZE : BLOCK_SCALE;
            poseStack.scale(scale, scale, scale);
            item.submit(poseStack, collector, light, OverlayTexture.NO_OVERLAY, 0);
        }
        poseStack.popPose();
    }

    int height() {
        return pose.height();
    }

    /** How much room the frame takes up, including the corners that stick out when it is tilted or turned. */
    float space() {
        return corners(pose.tilt()) * (flat ? SIZE : BLOCK_SIZE * corners(pose.turn()));
    }

    /** How much wider a square gets by being rotated. */
    private static float corners(int degrees) {
        double radians = Math.toRadians(degrees);
        return (float) (Math.abs(Math.cos(radians)) + Math.abs(Math.sin(radians)));
    }

    private static void submitMap(MapRenderState map, PoseStack poseStack, SubmitNodeCollector collector, int light) {
        poseStack.last().rotate(Axis.ZP.rotationDegrees(180));
        float scale = SIZE / MapItem.IMAGE_WIDTH;
        // Both sides, so a map that turns doesn't vanish halfway round
        for (int side = 0; side < 2; side++) {
            poseStack.pushPose();
            poseStack.last().rotate(Axis.YP.rotationDegrees(side * 180));
            poseStack.scale(scale, scale, scale);
            poseStack.translate(-MapItem.IMAGE_WIDTH / 2f, -MapItem.IMAGE_HEIGHT / 2f, -0.5f);
            Minecraft.getInstance().getMapRenderer().render(map, poseStack, collector, true, light);
            poseStack.popPose();
        }
    }
}
