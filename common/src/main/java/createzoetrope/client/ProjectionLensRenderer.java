package createzoetrope.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;

import createzoetrope.FrameLayout;
import createzoetrope.LensAim;
import createzoetrope.ProjectionLensBlockEntity;
import createzoetrope.ProjectionScreenBlock;
import createzoetrope.ZoetropeBlockEntity;
import net.createmod.catnip.render.SuperRenderTypeBuffer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;

/**
 * Draws the picture on the wall and the beam of light leading to it. The picture stands level with the
 * bottom of the lens and grows upwards, so that making it bigger doesn't push it into the floor. On a
 * ceiling or a floor, the middle of the picture is right above or below the lens.
 */
public class ProjectionLensRenderer extends SafeBlockEntityRenderer<ProjectionLensBlockEntity> {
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

    private static final int GLOW_ALPHA = 50;
    private static final int BEAM_ALPHA = 28;
    /** Colors are darker than plain light, so they need more of it to be seen. */
    private static final int COLORED_GLOW_ALPHA = 100;
    private static final int COLORED_BEAM_ALPHA = 56;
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
        boolean onScreen = lens.isOnScreen();
        float wall = lens.getWallDistance() - (onScreen ? ProjectionScreenBlock.HALF_THICKNESS : 0.5f);
        float behind = wall + SCREEN_THICKNESS;

        poseStack.pushPose();
        poseStack.translate(0.5, 0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(FrameLayout.directionAngle(lens.getFacing())));
        float[][] glass = switch (lens.getAim()) {
            case AHEAD -> GLASS_AHEAD;
            case UP -> GLASS_UP;
            case DOWN -> GLASS_DOWN;
        };
        float bottom = 0;
        if (lens.getAim() != LensAim.AHEAD) {
            // Tips the light over around the middle of the lens. The normals stay as they are, or the game would shade
            // the picture like the underside of something, and it would be a lot darker than on a wall.
            poseStack.translate(0, 0.5, 0);
            poseStack.last().pose().rotate(Axis.XP.rotationDegrees(lens.getAim() == LensAim.UP ? -90 : 90));
            bottom = -size / 2;
        }
        renderLight(poseStack.last(), lightBuffer(buffers), lens.getLightColor(), glass,
            corners(size / 2, bottom, bottom + size, wall - GLOW_OFFSET),
            onScreen ? corners(size / 2, bottom, bottom + size, behind + GLOW_OFFSET) : null);
        renderPicture(zoetrope, lens.getFacing(), size, bottom, wall - PICTURE_OFFSET, 180, poseStack, buffers);
        // The right way round for whoever stands behind the screen, instead of mirrored
        if (onScreen)
            renderPicture(zoetrope, lens.getFacing(), size, bottom, behind + PICTURE_OFFSET, 0, poseStack, buffers);
        poseStack.popPose();
    }

    private static void renderPicture(ZoetropeBlockEntity zoetrope, Direction side, float size, float bottom, float distance,
                                      float angle, PoseStack poseStack, MultiBufferSource buffers) {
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
        poseStack.pushPose();
        poseStack.translate(0, bottom + space / 2 * scale, distance);
        poseStack.mulPose(Axis.YP.rotationDegrees(angle));
        // Without the normals: this version doesn't shorten them again, and cut off that much, they would make the picture
        // brighter or darker with every move of the camera
        poseStack.last().pose().scale(scale, scale, FLATNESS);
        FrameRenderer.render(zoetrope, slot, poseStack, buffers, LightTexture.FULL_BRIGHT);
        poseStack.popPose();
    }

    /** Ponder draws this before the wall, which would then cover the light, so there it has to go in last. */
    private static VertexConsumer lightBuffer(MultiBufferSource buffers) {
        return buffers instanceof SuperRenderTypeBuffer ponder ? ponder.getLateBuffer(LightType.INSTANCE)
            : buffers.getBuffer(LightType.INSTANCE);
    }

    private static void renderLight(PoseStack.Pose pose, VertexConsumer buffer, int color, float[][] glass,
                                    float[][] picture, float[][] behind) {
        boolean plain = color == ProjectionLensBlockEntity.PLAIN_LIGHT;
        int glowAlpha = plain ? GLOW_ALPHA : COLORED_GLOW_ALPHA;
        int beamAlpha = plain ? BEAM_ALPHA : COLORED_BEAM_ALPHA;
        quad(pose, buffer, color, picture[0], picture[1], picture[2], picture[3], glowAlpha, glowAlpha);
        if (behind != null)
            quad(pose, buffer, color, behind[0], behind[1], behind[2], behind[3], glowAlpha, glowAlpha);
        quad(pose, buffer, color, glass[0], glass[1], glass[2], glass[3], 160, 160);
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

    /** A quad as two triangles, visible from both sides. The two alphas are for its first and last two corners. */
    private static void quad(PoseStack.Pose pose, VertexConsumer buffer, int color, float[] a, float[] b, float[] c,
                             float[] d, int alphaAB, int alphaCD) {
        float[][] corners = {a, b, c, a, c, d, c, b, a, d, c, a};
        for (float[] corner : corners)
            buffer.vertex(pose.pose(), corner[0], corner[1], corner[2])
                .color((corner == a || corner == b ? alphaAB : alphaCD) << 24 | color)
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
