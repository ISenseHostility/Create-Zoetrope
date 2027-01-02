package createzoetrope.client;

import org.jspecify.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;

import createzoetrope.FrameLayout;
import createzoetrope.LensAim;
import createzoetrope.ProjectionLensBlockEntity;
import createzoetrope.ProjectionScreenBlock;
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
 * bottom of the lens and grows upwards, so that making it bigger doesn't push it into the floor. On a
 * ceiling or a floor, the middle of the picture is right above or below the lens.
 */
public class ProjectionLensRenderer
    implements BlockEntityRenderer<ProjectionLensBlockEntity, ProjectionLensRenderer.State> {
    /** Kept clear of the wall, and of each other, so that they don't flicker. */
    private static final float GLOW_OFFSET = 0.02f;
    private static final float PICTURE_OFFSET = 0.04f;
    /** How thick the picture is. Not quite flat, or the faces of a block would flicker. */
    private static final float FLATNESS = 0.01f;
    private static final float SCREEN_THICKNESS = 2 * ProjectionScreenBlock.HALF_THICKNESS;
    /** The room left around the frames, compared to a frame of about half a block. */
    private static final float MARGIN = 0.05f;

    /** The corners of the lit glass, just in front of the pane in the block models. */
    private static final float[][] GLASS_AHEAD = corners(0.18f, 0.38f, 0.74f, 0.42f);
    private static final float[][] GLASS_UP = corners(0.18f, -0.43f, -0.225f, 0.295f);
    private static final float[][] GLASS_DOWN = corners(0.18f, 0.225f, 0.43f, 0.17f);

    private static final int GLASS_ALPHA = 160;
    private static final int GLOW_ALPHA = 50;
    private static final int BEAM_ALPHA = 28;
    /** Colors are darker than plain light, so they need more of it to be seen. */
    private static final int COLORED_GLOW_ALPHA = 100;
    private static final int COLORED_BEAM_ALPHA = 56;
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
        state.aim = lens.getAim();
        state.color = lens.getLightColor();
        state.size = lens.getSize();
        state.onScreen = lens.isOnScreen();
        state.wall = lens.getWallDistance() - (state.onScreen ? ProjectionScreenBlock.HALF_THICKNESS : 0.5f);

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
        float[][] glass = switch (state.aim) {
            case AHEAD -> GLASS_AHEAD;
            case UP -> GLASS_UP;
            case DOWN -> GLASS_DOWN;
        };
        float bottom = 0;
        if (state.aim != LensAim.AHEAD) {
            // Tips the light over around the middle of the lens. The normals stay as they are, or the game would shade
            // the picture like the underside of something, and it would be a lot darker than on a wall.
            poseStack.translate(0, 0.5f, 0);
            poseStack.last().pose().rotate(Axis.XP.rotationDegrees(state.aim == LensAim.UP ? -90 : 90));
            bottom = -state.size / 2;
        }
        float[][] picture = corners(state.size / 2, bottom, bottom + state.size, state.wall - GLOW_OFFSET);
        float[][] behind = !state.onScreen ? null
            : corners(state.size / 2, bottom, bottom + state.size, state.wall + SCREEN_THICKNESS + GLOW_OFFSET);
        // The lit glass hides the blue pane of the block, which would otherwise tint it
        collector.submitCustomGeometry(poseStack, RenderTypes.lightning(),
            (pose, buffer) -> quad(pose, buffer, state.color, glass[0], glass[1], glass[2], glass[3], GLASS_ALPHA, GLASS_ALPHA));
        // The beam must not do that. Vanilla's own light rays hide what is drawn behind them later, such as
        // maps and water, but these quads don't. It goes after the picture (order 1), or its haze over a map
        // would come and go.
        collector.order(1).submitCustomGeometry(poseStack, RenderTypes.debugQuads(),
            (pose, buffer) -> drawBeam(pose, buffer, state.color, glass, picture, behind));
        if (state.picture == null)
            return;
        poseStack.translate(0, bottom + state.space / 2 * state.scale, 0);
        submitPicture(state, poseStack, collector, state.wall - PICTURE_OFFSET, 180);
        // The right way round for whoever stands behind the screen, instead of mirrored
        if (state.onScreen)
            submitPicture(state, poseStack, collector, state.wall + SCREEN_THICKNESS + PICTURE_OFFSET, 0);
    }

    private static void submitPicture(State state, PoseStack poseStack, SubmitNodeCollector collector, float distance,
                                      float angle) {
        poseStack.pushPose();
        poseStack.translate(0, 0, distance);
        poseStack.last().rotate(Axis.YP.rotationDegrees(angle));
        poseStack.scale(state.scale, state.scale, FLATNESS);
        state.picture.submit(poseStack, collector, LightCoordsUtil.FULL_BRIGHT);
        poseStack.popPose();
    }

    private static void drawBeam(PoseStack.Pose pose, VertexConsumer buffer, int color, float[][] glass,
                                 float[][] picture, float @Nullable [][] behind) {
        boolean plain = color == ProjectionLensBlockEntity.PLAIN_LIGHT;
        int glowAlpha = plain ? GLOW_ALPHA : COLORED_GLOW_ALPHA;
        int beamAlpha = plain ? BEAM_ALPHA : COLORED_BEAM_ALPHA;
        quad(pose, buffer, color, picture[0], picture[1], picture[2], picture[3], glowAlpha, glowAlpha);
        if (behind != null)
            quad(pose, buffer, color, behind[0], behind[1], behind[2], behind[3], glowAlpha, glowAlpha);
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) % 4;
            quad(pose, buffer, color, glass[i], glass[next], picture[next], picture[i], beamAlpha, BEAM_END_ALPHA);
        }
    }

    /** An upright square, from its bottom left corner around. */
    private static float[][] corners(float halfWidth, float bottom, float top, float distance) {
        return new float[][] {{-halfWidth, bottom, distance}, {halfWidth, bottom, distance}, {halfWidth, top, distance},
            {-halfWidth, top, distance}};
    }

    /** The two alphas are for its first and last two corners. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int color, float[] a, float[] b, float[] c,
                             float[] d, int alphaAB, int alphaCD) {
        for (float[] corner : new float[][] {a, b, c, d})
            buffer.addVertex(pose, corner[0], corner[1], corner[2])
                .setColor((corner == a || corner == b ? alphaAB : alphaCD) << 24 | color);
    }

    public static class State extends BlockEntityRenderState {
        private boolean projecting;
        private boolean onScreen;
        private float angle;
        private LensAim aim;
        private int color;
        private float size;
        private float wall;
        private float space;
        private float scale;
        private @Nullable Frame picture;
    }
}
