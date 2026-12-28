package createzoetrope.client;

import com.mojang.blaze3d.vertex.PoseStack;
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
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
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
            .renderInto(poseStack, buffers.getBuffer(RenderType.solid()));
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
}
