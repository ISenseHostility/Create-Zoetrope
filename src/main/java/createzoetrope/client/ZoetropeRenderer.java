package createzoetrope.client;

import java.util.SortedSet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.SheetedDecalTextureGenerator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import com.mojang.math.Axis;
import com.simibubi.create.AllPartialModels;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;

import createzoetrope.CreateZoetrope;
import createzoetrope.FrameLayout;
import createzoetrope.ZoetropeBlockEntity;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.animation.AnimationTickHolder;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws the drum and its frames.
 *
 * <p>The strobe isn't tied to the player's real frame rate, which would look different on every
 * computer. Instead {@link FrameLayout#drumAngle} rounds the rotation down to whole slots. The drum has
 * the same shape after each step, so it seems to stand still, while each place on the rim shows the next
 * frame in turn. That is what a strobe does to a real zoetrope.
 */
public class ZoetropeRenderer extends SafeBlockEntityRenderer<ZoetropeBlockEntity> {
    private static final PartialModel DRUM = PartialModel.of(CreateZoetrope.id("block/zoetrope/drum"));
    private static final PartialModel LAMP_OFF = PartialModel.of(CreateZoetrope.id("block/zoetrope/lamp_off"));
    private static final PartialModel LAMP_ON = PartialModel.of(CreateZoetrope.id("block/zoetrope/lamp_on"));

    private static final float FRAME_RADIUS = 17 / 16f;
    private static final float FRAME_CENTER_HEIGHT = 5 / 16f + 0.28f;

    public ZoetropeRenderer(BlockEntityRendererProvider.Context context) {
    }

    /** Loads this class, so the models above are known before the game bakes its models. */
    static void init() {
    }

    static double drumAngle(ZoetropeBlockEntity zoetrope, boolean strobe) {
        return FrameLayout.drumAngle(AnimationTickHolder.getRenderTime(zoetrope.getLevel()), zoetrope.getSpeed(), strobe);
    }

    @Override
    protected void renderSafe(ZoetropeBlockEntity zoetrope, float partialTicks, PoseStack poseStack,
                              MultiBufferSource buffers, int light, int overlay) {
        BlockState state = zoetrope.getBlockState();
        boolean strobe = zoetrope.isStrobing();
        double angle = drumAngle(zoetrope, strobe);
        float radians = (float) Math.toRadians(angle);

        KineticBlockEntityRenderer.standardKineticRotationTransform(
                CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, state, Direction.DOWN), zoetrope, light)
            .renderInto(poseStack, buffers.getBuffer(RenderType.solid()));
        KineticBlockEntityRenderer.kineticRotationTransform(
                CachedBuffers.partial(DRUM, state), zoetrope, Direction.Axis.Y, radians, light)
            .renderInto(poseStack, withCracks(zoetrope, poseStack, buffers).getBuffer(RenderType.solid()));
        KineticBlockEntityRenderer.kineticRotationTransform(
                CachedBuffers.partial(strobe ? LAMP_ON : LAMP_OFF, state), zoetrope, Direction.Axis.Y, radians,
                strobe ? LightTexture.FULL_BRIGHT : light)
            .renderInto(poseStack, buffers.getBuffer(RenderType.solid()));

        int highlighted = CreateZoetropeClient.highlightedSlot(zoetrope);
        for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++) {
            ItemStack stack = zoetrope.getFrame(slot);
            if (stack.isEmpty() && slot != highlighted)
                continue;
            poseStack.pushPose();
            poseStack.translate(0.5, 0, 0.5);
            poseStack.mulPose(Axis.YP.rotationDegrees((float) angle + FrameLayout.slotAngle(slot)));
            poseStack.translate(0, FRAME_CENTER_HEIGHT, FRAME_RADIUS);
            if (slot == highlighted)
                LevelRenderer.renderLineBox(poseStack, buffers.getBuffer(RenderType.lines()),
                    -0.28, -0.27, -0.2, 0.28, 0.28, 0.2, 1, 0.85f, 0.4f, 1);
            if (!stack.isEmpty())
                FrameRenderer.render(zoetrope, slot, poseStack, buffers, light);
            poseStack.popPose();
        }
    }

    /**
     * Adds the cracks for a zoetrope that is being broken at one of its edges. The game does the same by itself for
     * the block that has the renderer, which is the centre.
     */
    private static MultiBufferSource withCracks(ZoetropeBlockEntity zoetrope, PoseStack poseStack, MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        // Ponder has a level of its own
        if (zoetrope.getLevel() != mc.level)
            return buffers;
        int progress = -1;
        BlockPos center = zoetrope.getBlockPos();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1)))
            if (!pos.equals(center))
                progress = Math.max(progress, breakProgress(pos));
        if (progress < 0)
            return buffers;
        VertexConsumer cracks = new SheetedDecalTextureGenerator(
            mc.renderBuffers().crumblingBufferSource().getBuffer(ModelBakery.DESTROY_TYPES.get(progress)), poseStack.last(), 1);
        return type -> VertexMultiConsumer.create(cracks, buffers.getBuffer(type));
    }

    private static int breakProgress(BlockPos pos) {
        SortedSet<BlockDestructionProgress> blows = Minecraft.getInstance().levelRenderer.destructionProgress.get(pos.asLong());
        return blows == null || blows.isEmpty() ? -1 : blows.last().getProgress();
    }
}
