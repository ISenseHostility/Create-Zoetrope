package createzoetrope.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import createzoetrope.FrameLayout;
import createzoetrope.ProjectionLensBlockEntity;
import createzoetrope.ZoetropeBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the picture on the wall and the beam of light leading to it. The picture stands level with the
 * bottom of the lens and grows upwards, so that making it bigger doesn't push it into the floor.
 */
public class ProjectionLensRenderer
    implements BlockEntityRenderer<ProjectionLensBlockEntity, ProjectionLensRenderer.State> {
    /** Kept clear of the wall, and of each other, so that they don't flicker. */
    private static final float GLOW_OFFSET = 0.02f;
    private static final float PICTURE_OFFSET = 0.04f;
    /** How thick the picture is. Not quite flat, or the faces of a block would flicker. */
    private static final float FLATNESS = 0.01f;
    /** The room left around the frames, compared to a frame of about half a block. */
    private static final float MARGIN = 0.05f;

    /** The corners of the lit glass, just in front of the pane in the block model. */
    private static final float[][] GLASS =
        {{-0.18f, 0.38f, 0.42f}, {0.18f, 0.38f, 0.42f}, {0.18f, 0.74f, 0.42f}, {-0.18f, 0.74f, 0.42f}};

    private static final int LIGHT_RED = 255;
    private static final int LIGHT_GREEN = 238;
    private static final int LIGHT_BLUE = 200;
    private static final int GLASS_ALPHA = 160;
    private static final int GLOW_ALPHA = 50;
    private static final int BEAM_ALPHA = 28;
    private static final int BEAM_END_ALPHA = 4;

    private final ItemModelResolver itemModels;

    public ProjectionLensRenderer(BlockEntityRendererProvider.Context context) {
        itemModels = context.itemModelResolver();
    }

    /** The projector is often behind the viewer, where the game wouldn't draw it otherwise. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    /** The wall can be a full {@link ProjectionLensBlockEntity#RANGE} further away than the lens. */
    @Override
    public int getViewDistance() {
        return BlockEntityRenderer.super.getViewDistance() + ProjectionLensBlockEntity.RANGE;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(ProjectionLensBlockEntity lens, State state, float partialTicks, Vec3 camera,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breaking) {
        BlockEntityRenderer.super.extractRenderState(lens, state, partialTicks, camera, breaking);
        ZoetropeBlockEntity zoetrope = lens.getZoetrope();
        state.projecting = zoetrope != null && zoetrope.isStrobing() && lens.getWallDistance() > 0;
        if (!state.projecting)
            return;
        state.angle = FrameLayout.directionAngle(lens.getFacing());
        state.size = lens.getSize();
        state.wall = lens.getWallDistance() - 0.5f;

        // Fit all of the frames, not just this one, so that the size stays steady while it plays
        int shown = FrameLayout.slotFacing(lens.getFacing(), ZoetropeRenderer.drumAngle(zoetrope, true));
        int highest = 0;
        for (int slot = 0; slot < ZoetropeBlockEntity.SLOTS; slot++) {
            Frame frame = Frame.extract(itemModels, zoetrope, slot);
            if (frame == null)
                continue;
            state.space = Math.max(state.space, frame.space() + MARGIN);
            highest = Math.max(highest, frame.height());
            if (slot == shown)
                state.picture = frame;
        }
        state.scale = state.size / (state.space + highest / 16f);
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!state.projecting)
            return;
        poseStack.translate(0.5f, 0, 0.5f);
        poseStack.last().rotate(Axis.YP.rotationDegrees(state.angle));
        // The lit glass hides the blue pane of the block, which would otherwise tint it
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(),
            (pose, buffer) -> quad(pose, buffer, GLASS[0], GLASS[1], GLASS[2], GLASS[3], GLASS_ALPHA, GLASS_ALPHA));
        // The beam must not do that. Vanilla's own light rays hide what is drawn behind them later, such as
        // maps and water, but these quads don't. It goes after the picture (order 1), or its haze over a map
        // would come and go.
        collector.order(1).submitCustomGeometry(poseStack, RenderTypes.debugQuads(),
            (pose, buffer) -> drawBeam(pose, buffer, state.size, state.wall));
        if (state.picture == null)
            return;
        poseStack.translate(0, state.space / 2 * state.scale, state.wall - PICTURE_OFFSET);
        poseStack.last().rotate(Axis.YP.rotationDegrees(180));
        poseStack.scale(state.scale, state.scale, FLATNESS);
        state.picture.submit(poseStack, collector, LightCoordsUtil.FULL_BRIGHT);
    }

    private static void drawBeam(PoseStack.Pose pose, VertexConsumer buffer, float size, float wall) {
        float half = size / 2;
        float end = wall - GLOW_OFFSET;
        float[][] picture = {{-half, 0, end}, {half, 0, end}, {half, size, end}, {-half, size, end}};

        quad(pose, buffer, picture[0], picture[1], picture[2], picture[3], GLOW_ALPHA, GLOW_ALPHA);
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) % 4;
            quad(pose, buffer, GLASS[i], GLASS[next], picture[next], picture[i], BEAM_ALPHA, BEAM_END_ALPHA);
        }
    }

    /** The two alphas are for its first and last two corners. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float[] a, float[] b, float[] c, float[] d,
                             int alphaAB, int alphaCD) {
        for (float[] corner : new float[][] {a, b, c, d})
            buffer.addVertex(pose, corner[0], corner[1], corner[2])
                .setColor(LIGHT_RED, LIGHT_GREEN, LIGHT_BLUE, corner == a || corner == b ? alphaAB : alphaCD);
    }

    public static class State extends BlockEntityRenderState {
        private boolean projecting;
        private float angle;
        private float size;
        private float wall;
        private float space;
        private float scale;
        private @Nullable Frame picture;
    }
}
