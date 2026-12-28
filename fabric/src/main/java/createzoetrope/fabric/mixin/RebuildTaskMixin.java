package createzoetrope.fabric.mixin;

import java.util.List;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;

import createzoetrope.ProjectionLensBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Vanilla draws block entities that can be seen from off screen twice (MC-112730), which makes the light of a lens
 * twice as bright. Forge fixes that itself.
 */
@Mixin(targets = "net.minecraft.client.renderer.chunk.ChunkRenderDispatcher$RenderChunk$RebuildTask")
abstract class RebuildTaskMixin {
    @WrapWithCondition(method = "handleBlockEntity", at = @At(value = "INVOKE", target = "Ljava/util/List;add(Ljava/lang/Object;)Z", ordinal = 0))
    private boolean createzoetrope$drawLensOnce(List<?> blockEntities, Object blockEntity) {
        return !(blockEntity instanceof ProjectionLensBlockEntity);
    }
}
