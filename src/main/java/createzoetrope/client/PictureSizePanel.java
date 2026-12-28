package createzoetrope.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.zurrtum.create.api.behaviour.BlockEntityBehaviour;
import com.zurrtum.create.client.foundation.blockEntity.behaviour.ValueBoxTransform;
import com.zurrtum.create.client.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour;

import createzoetrope.FrameLayout;
import createzoetrope.ProjectionLensBlock;
import createzoetrope.ProjectionLensBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Where the value panel for the picture's size sits: on top of the lens. */
class PictureSizePanel extends ValueBoxTransform {
    static BlockEntityBehaviour<?> create(ProjectionLensBlockEntity lens) {
        return new ScrollValueBehaviour<>(Component.translatable("createzoetrope.lens.size"), lens, new PictureSizePanel());
    }

    @Override
    public Vec3 getLocalOffset(BlockState state) {
        return new Vec3(0.5, 13.5 / 16, 0.5);
    }

    @Override
    public void rotate(BlockState state, PoseStack poseStack) {
        PoseStack.Pose pose = poseStack.last();
        pose.rotate(Axis.YP.rotationDegrees(FrameLayout.directionAngle(state.getValue(ProjectionLensBlock.FACING)) + 180));
        pose.rotate(Axis.XP.rotationDegrees(90));
    }
}
