package createzoetrope.client;

import java.util.ArrayList;
import java.util.List;
import java.util.SortedSet;

import org.joml.Vector3f;
import org.joml.Vector3fc;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import createzoetrope.ZoetropeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.BlockDestructionProgress;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;

/** The cracks in a zoetrope that is being broken. The game only draws those on the models of blocks. */
final class Cracks {
    private Cracks() {
    }

    /** How far the zoetrope is towards being broken at any of its nine blocks, from 0 to 9, or -1 if it isn't. */
    static int progress(ZoetropeBlockEntity zoetrope) {
        ClientLevel level = Minecraft.getInstance().level;
        // Ponder has a level of its own
        if (zoetrope.getLevel() != level)
            return -1;
        int progress = -1;
        BlockPos center = zoetrope.getBlockPos();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, 0, -1), center.offset(1, 0, 1))) {
            SortedSet<BlockDestructionProgress> blows = VersionSpecific.destructionProgress(level).get(pos.asLong());
            if (blows != null && !blows.isEmpty())
                progress = Math.max(progress, blows.last().getProgress());
        }
        return progress;
    }

    /** Draws the cracks over a model that was just drawn. */
    static void submit(BlockStateModel model, int progress, PoseStack poseStack, SubmitNodeCollector collector) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(), parts);
        collector.order(1).submitCustomGeometry(poseStack, ModelBakery.DESTROY_TYPES.get(progress), (pose, buffer) -> {
            for (BlockStateModelPart part : parts) {
                part.getQuads(null).forEach(quad -> draw(quad, pose, buffer));
                for (Direction side : Direction.values())
                    part.getQuads(side).forEach(quad -> draw(quad, pose, buffer));
            }
        });
    }

    /** Lays the cracks flat on the quad, one texture to a block, whichever way it faces. */
    private static void draw(BakedQuad quad, PoseStack.Pose pose, VertexConsumer buffer) {
        // From the diagonals, as some of the quads are triangles with two corners in the same place
        Vector3f normal = quad.position(2).sub(quad.position(0), new Vector3f())
            .cross(quad.position(3).sub(quad.position(1), new Vector3f())).normalize();
        float x = Math.abs(normal.x);
        float y = Math.abs(normal.y);
        float z = Math.abs(normal.z);
        for (int corner = 0; corner < 4; corner++) {
            Vector3fc at = quad.position(corner);
            float u = x > y && x > z ? at.z() : at.x();
            float v = y >= x && y >= z ? at.z() : at.y();
            buffer.addVertex(pose, at.x(), at.y(), at.z()).setColor(-1).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT)
                .setNormal(pose, normal.x, normal.y, normal.z);
        }
    }
}
