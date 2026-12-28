package createzoetrope.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;

import createzoetrope.FrameLayout;
import createzoetrope.ProjectionLensBlockEntity;
import createzoetrope.ZoetropeBlockEntity;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/**
 * Draws the picture on the wall and the beam of light leading to it. The picture stands level with the
 * bottom of the lens and grows upwards, so that making it bigger doesn't push it into the floor.
 */
public class ProjectionLensRenderer extends SafeBlockEntityRenderer<ProjectionLensBlockEntity> {
    /** Kept clear of the wall, and of each other, so that they don't flicker. */
    private static final float GLOW_OFFSET = 0.02f;
    private static final float PICTURE_OFFSET = 0.04f;
    /** How thick the picture is. Not quite flat, or the faces of a block would flicker. */
    private static final float FLATNESS = 0.01f;
    /** The room left around the frames, compared to a frame of about half a block. */
    private static final float MARGIN = 0.05f;

    private static final int LIGHT_RED = 255;
    private static final int LIGHT_GREEN = 238;
    private static final int LIGHT_BLUE = 200;
    private static final int GLOW_ALPHA = 50;
    private static final int BEAM_ALPHA = 28;
    private static final int BEAM_END_ALPHA = 4;

    public ProjectionLensRenderer(BlockEntityRendererProvider.Context context) {
    }

    /** The projector is often behind the viewer, where the game wouldn't draw it otherwise. */
    @Override
    public boolean shouldRenderOffScreen(ProjectionLensBlockEntity lens) {
        return true;
    }

    /** The wall can be a full {@link ProjectionLensBlockEntity#RANGE} further away than the lens. */
    @Override
    public int getViewDistance() {
        return super.getViewDistance() + ProjectionLensBlockEntity.RANGE;
    }

    @Override
    protected void renderSafe(ProjectionLensBlockEntity lens, float partialTicks, PoseStack poseStack,
                              MultiBufferSource buffers, int light, int overlay) {
        ZoetropeBlockEntity zoetrope = lens.getZoetrope();
        if (zoetrope == null || !zoetrope.isStrobing() || lens.getWallDistance() == 0)
            return;
        float size = lens.getSize();
        float wall = lens.getWallDistance() - 0.5f;

        poseStack.pushPose();
        poseStack.translate(0.5, 0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(FrameLayout.directionAngle(lens.getFacing())));
        renderLight(poseStack.last(), lightBuffer(buffers), size, wall);
        renderPicture(zoetrope, lens.getFacing(), size, wall, poseStack, buffers);
        poseStack.popPose();
    }

    private static void renderPicture(ZoetropeBlockEntity zoetrope, Direction side, float size, float wall,
                                      PoseStack poseStack, MultiBufferSource buffers) {
        int slot = FrameLayout.slotFacing(side, ZoetropeRenderer.drumAngle(zoetrope, true));
        if (zoetrope.getFrame(slot).isEmpty())
            return;

        // Fit all of the frames, not just this one, so that the size stays steady while it plays
        float space = 0;
        int highest = 0;
        for (int i = 0; i < ZoetropeBlockEntity.SLOTS; i++) {
            if (zoetrope.getFrame(i).isEmpty())
                continue;
            space = Math.max(space, FrameRenderer.space(zoetrope, i) + MARGIN);
            highest = Math.max(highest, zoetrope.getPose(i).height());
        }
        float scale = size / (space + highest / 16f);
        poseStack.translate(0, space / 2 * scale, wall - PICTURE_OFFSET);
        poseStack.mulPose(Axis.YP.rotationDegrees(180));
        poseStack.scale(scale, scale, FLATNESS);
        FrameRenderer.render(zoetrope, slot, poseStack, buffers, LightTexture.FULL_BRIGHT);
    }

    /** Ponder draws this before the wall, which would then cover the light, so there it has to go in last. */
    private static VertexConsumer lightBuffer(MultiBufferSource buffers) {
        return buffers instanceof SuperRenderTypeBuffer ponder ? ponder.getLateBuffer(LightType.INSTANCE)
            : buffers.getBuffer(LightType.INSTANCE);
    }

    private static void renderLight(PoseStack.Pose pose, VertexConsumer buffer, float size, float wall) {
        float half = size / 2;
        float end = wall - GLOW_OFFSET;
        float[][] glass = {{-0.18f, 0.38f, 0.42f}, {0.18f, 0.38f, 0.42f}, {0.18f, 0.74f, 0.42f}, {-0.18f, 0.74f, 0.42f}};
        float[][] picture = {{-half, 0, end}, {half, 0, end}, {half, size, end}, {-half, size, end}};

        quad(pose, buffer, picture[0], picture[1], picture[2], picture[3], GLOW_ALPHA, GLOW_ALPHA);
        quad(pose, buffer, glass[0], glass[1], glass[2], glass[3], 160, 160);
        for (int i = 0; i < 4; i++) {
            int next = (i + 1) % 4;
            quad(pose, buffer, glass[i], glass[next], picture[next], picture[i], BEAM_ALPHA, BEAM_END_ALPHA);
        }
    }

    /** A quad as two triangles, visible from both sides. The two alphas are for its first and last two corners. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, float[] a, float[] b, float[] c, float[] d,
                             int alphaAB, int alphaCD) {
        float[][] corners = {a, b, c, a, c, d, c, b, a, d, c, a};
        for (float[] corner : corners)
            buffer.vertex(pose.pose(), corner[0], corner[1], corner[2])
                .color(LIGHT_RED, LIGHT_GREEN, LIGHT_BLUE, corner == a || corner == b ? alphaAB : alphaCD)
                .endVertex();
    }

    /** Adds to whatever is behind it. Like lightning, but without hiding what is drawn behind it afterwards. */
    private static final class LightType extends RenderType {
        private static final RenderType INSTANCE = new LightType();

        private LightType() {
            super("createzoetrope_light", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.TRIANGLES, 1536, false, false,
                () -> {
                    RENDERTYPE_LIGHTNING_SHADER.setupRenderState();
                    LIGHTNING_TRANSPARENCY.setupRenderState();
                    LEQUAL_DEPTH_TEST.setupRenderState();
                    COLOR_WRITE.setupRenderState();
                },
                () -> {
                    COLOR_WRITE.clearRenderState();
                    LEQUAL_DEPTH_TEST.clearRenderState();
                    LIGHTNING_TRANSPARENCY.clearRenderState();
                    RENDERTYPE_LIGHTNING_SHADER.clearRenderState();
                });
        }
    }
}
