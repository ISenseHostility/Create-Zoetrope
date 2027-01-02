package createzoetrope.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.KineticStats;
import com.simibubi.create.foundation.item.TooltipModifier;

import createzoetrope.CreateZoetrope;
import createzoetrope.FrameLayout;
import createzoetrope.ZoetropeBlock;
import createzoetrope.ZoetropeBlockEntity;
import net.createmod.catnip.lang.FontHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderers;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** The client's side of setting up the mod, as far as both loaders share it. */
public final class CreateZoetropeClient {
    private CreateZoetropeClient() {
    }

    /** To be called before the game loads its models. */
    public static void registerModels() {
        ZoetropeRenderer.init();
    }

    /** To be called once everything is registered. */
    public static void setup() {
        BlockEntityRenderers.register(CreateZoetrope.ZOETROPE_BE.get(), ZoetropeRenderer::new);
        BlockEntityRenderers.register(CreateZoetrope.PROJECTION_LENS_BE.get(), ProjectionLensRenderer::new);
        addTooltip(CreateZoetrope.ZOETROPE_ITEM.get());
        addTooltip(CreateZoetrope.PROJECTION_LENS_ITEM.get());
        addTooltip(CreateZoetrope.PROJECTION_SCREEN_ITEM.get());
        PonderIndex.addPlugin(new ZoetropePonderPlugin());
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
        if (mc.screen instanceof PoseScreen screen)
            return screen.slotBeingEdited(zoetrope);
        if (mc.screen != null || mc.options.hideGui || !(mc.hitResult instanceof BlockHitResult hit)
            || !zoetrope.getBlockPos().equals(ZoetropeBlock.centerAt(mc.level, hit.getBlockPos())))
            return -1;
        return FrameLayout.slotAt(zoetrope.getBlockPos(), hit.getLocation());
    }

    /**
     * Outlines the whole deck, instead of whichever of its nine blocks is being looked at.
     *
     * @return whether it did, and so the game's own outline shouldn't be drawn
     */
    public static boolean highlight(BlockPos target, Vec3 camera, PoseStack poseStack, MultiBufferSource buffers) {
        BlockPos center = ZoetropeBlock.centerAt(Minecraft.getInstance().level, target);
        if (center == null)
            return false;
        poseStack.pushPose();
        poseStack.translate(center.getX() + 0.5 - camera.x, center.getY() - camera.y, center.getZ() + 0.5 - camera.z);
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        float radius = 22.6f / 16;
        for (float y : new float[] {2.5f / 16, 6 / 16f}) {
            for (int side = 0; side < ZoetropeBlockEntity.SLOTS; side++) {
                double from = Math.toRadians((side - 0.5) * FrameLayout.STEP);
                double to = Math.toRadians((side + 0.5) * FrameLayout.STEP);
                line(lines, poseStack.last(), radius * (float) Math.sin(from), radius * (float) Math.cos(from),
                    radius * (float) Math.sin(to), radius * (float) Math.cos(to), y);
            }
        }
        poseStack.popPose();
        return true;
    }

    private static void line(VertexConsumer lines, PoseStack.Pose pose, float x0, float z0, float x1, float z1, float y) {
        float length = (float) Math.hypot(x1 - x0, z1 - z0);
        float nx = (x1 - x0) / length;
        float nz = (z1 - z0) / length;
        lines.vertex(pose.pose(), x0, y, z0).color(0, 0, 0, 0.4f).normal(pose.normal(), nx, 0, nz).endVertex();
        lines.vertex(pose.pose(), x1, y, z1).color(0, 0, 0, 0.4f).normal(pose.normal(), nx, 0, nz).endVertex();
    }
}
