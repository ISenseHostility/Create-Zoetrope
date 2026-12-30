package createzoetrope.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zurrtum.create.client.AllPartialModels;
import com.zurrtum.create.client.catnip.animation.AnimationTickHolder;
import com.zurrtum.create.client.catnip.render.CachedBuffers;
import com.zurrtum.create.client.catnip.render.SuperByteBuffer;
import com.zurrtum.create.client.catnip.render.SuperByteBufferRenderState;
import com.zurrtum.create.client.content.kinetics.base.KineticBlockEntityRenderer;
import com.zurrtum.create.client.flywheel.lib.model.baked.PartialModel;

import createzoetrope.CreateZoetrope;
import createzoetrope.FrameLayout;
import createzoetrope.ZoetropeBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the drum and its frames.
 *
 * <p>The strobe isn't tied to the player's real frame rate, which would look different on every
 * computer. Instead {@link FrameLayout#drumAngle} rounds the rotation down to whole slots. The drum has
 * the same shape after each step, so it seems to stand still, while each place on the rim shows the next
 * frame in turn. That is what a strobe does to a real zoetrope.
 */
public class ZoetropeRenderer implements BlockEntityRenderer<ZoetropeBlockEntity, ZoetropeRenderer.State> {
    private static final PartialModel DRUM = PartialModel.of(CreateZoetrope.id("block/zoetrope/drum"));
    private static final PartialModel LAMP_OFF = PartialModel.of(CreateZoetrope.id("block/zoetrope/lamp_off"));
    private static final PartialModel LAMP_ON = PartialModel.of(CreateZoetrope.id("block/zoetrope/lamp_on"));

    private static final float FRAME_RADIUS = 17 / 16f;
    private static final float FRAME_CENTER_HEIGHT = 5 / 16f + 0.28f;
    private static final int HIGHLIGHT_COLOR = 0xFFFFD966;

    private final ItemModelResolver itemModels;

    public ZoetropeRenderer(BlockEntityRendererProvider.Context context) {
        itemModels = context.itemModelResolver();
    }

    /** Loads this class, so the models above are known before the game bakes its models. */
    static void init() {
    }

    static double drumAngle(ZoetropeBlockEntity zoetrope, boolean strobe) {
        return FrameLayout.drumAngle(AnimationTickHolder.getRenderTime(zoetrope.getLevel()), zoetrope.getSpeed(), strobe);
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ZoetropeBlockEntity zoetrope, State state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(zoetrope, state, partialTicks, camera, breaking);
        BlockState blockState = zoetrope.getBlockState();
        boolean strobe = zoetrope.isStrobing();
        state.angle = (float) drumAngle(zoetrope, strobe);
        state.shaftAngle = (float) Math.toDegrees(
            KineticBlockEntityRenderer.getAngleForBe(zoetrope, zoetrope.getBlockPos(), Direction.Axis.Y));
        int color = KineticBlockEntityRenderer.getTintColor(zoetrope);
        state.shaft = lit(CachedBuffers.partialFacing(AllPartialModels.SHAFT_HALF, blockState, Direction.DOWN),
            zoetrope, state.lightCoords).color(color).extractRenderState();
        state.drum = lit(CachedBuffers.partial(DRUM, blockState), zoetrope, state.lightCoords).extractRenderState();
        state.lamp = lit(CachedBuffers.partial(strobe ? LAMP_ON : LAMP_OFF, blockState), zoetrope,
            strobe ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords).extractRenderState();

        state.cracks = Cracks.progress(zoetrope);

        state.highlighted = CreateZoetropeClient.highlightedSlot(zoetrope);
        for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++)
            state.frames[slot] = Frame.extract(itemModels, zoetrope, slot);
    }

    private static SuperByteBuffer lit(SuperByteBuffer model, ZoetropeBlockEntity zoetrope, int light) {
        return model.cardinalLighting(zoetrope.getLevel()).light(light);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        poseStack.rotateAround(Axis.YP.rotationDegrees(state.shaftAngle), 0.5f, 0.5f, 0.5f);
        state.shaft.submit(poseStack, collector);
        poseStack.popPose();

        poseStack.rotateAround(Axis.YP.rotationDegrees(state.angle), 0.5f, 0.5f, 0.5f);
        state.drum.submit(poseStack, collector);
        state.lamp.submit(poseStack, collector);
        if (state.cracks >= 0)
            Cracks.submit(DRUM.get(), state.cracks, poseStack, collector);

        poseStack.translate(0.5f, FRAME_CENTER_HEIGHT, 0.5f);
        for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++) {
            Frame frame = state.frames[slot];
            if (frame == null && slot != state.highlighted)
                continue;
            poseStack.pushPose();
            poseStack.last().rotate(Axis.YP.rotationDegrees(FrameLayout.slotAngle(slot)));
            poseStack.translate(0, 0, FRAME_RADIUS);
            if (slot == state.highlighted)
                collector.submitCustomGeometry(poseStack, RenderTypes.lines(), (pose, buffer) ->
                    Lines.box(pose, buffer, -0.28f, -0.27f, -0.2f, 0.28f, 0.28f, 0.2f, HIGHLIGHT_COLOR));
            if (frame != null)
                frame.submit(poseStack, collector, state.lightCoords);
            poseStack.popPose();
        }
    }

    public static class State extends BlockEntityRenderState {
        private final @Nullable Frame[] frames = new Frame[ZoetropeBlockEntity.SLOTS];
        private SuperByteBufferRenderState shaft;
        private SuperByteBufferRenderState drum;
        private SuperByteBufferRenderState lamp;
        private float shaftAngle;
        private float angle;
        private int highlighted;
        private int cracks;
    }
}
