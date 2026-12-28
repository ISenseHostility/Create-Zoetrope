package createzoetrope.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Minecraft;

/** Draws lines as wide as the game's own block outlines. */
final class Lines {
    private Lines() {
    }

    static void line(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0,
                     float x1, float y1, float z1, int color) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        float width = Minecraft.getInstance().getWindow().getAppropriateLineWidth();
        buffer.addVertex(pose, x0, y0, z0).setColor(color)
            .setNormal(pose, dx / length, dy / length, dz / length).setLineWidth(width);
        buffer.addVertex(pose, x1, y1, z1).setColor(color)
            .setNormal(pose, dx / length, dy / length, dz / length).setLineWidth(width);
    }

    static void box(PoseStack.Pose pose, VertexConsumer buffer, float x0, float y0, float z0,
                    float x1, float y1, float z1, int color) {
        for (float y : new float[] {y0, y1}) {
            line(pose, buffer, x0, y, z0, x1, y, z0, color);
            line(pose, buffer, x1, y, z0, x1, y, z1, color);
            line(pose, buffer, x1, y, z1, x0, y, z1, color);
            line(pose, buffer, x0, y, z1, x0, y, z0, color);
        }
        for (float x : new float[] {x0, x1})
            for (float z : new float[] {z0, z1})
                line(pose, buffer, x, y0, z, x, y1, z, color);
    }
}
