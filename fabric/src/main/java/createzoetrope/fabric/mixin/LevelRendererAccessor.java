package createzoetrope.fabric.mixin;

import java.util.SortedSet;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.server.level.BlockDestructionProgress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** To draw cracks on a zoetrope that is broken at an edge. */
@Mixin(LevelRenderer.class)
public interface LevelRendererAccessor {
    @Accessor("destructionProgress")
    Long2ObjectMap<SortedSet<BlockDestructionProgress>> createzoetrope$getDestructionProgress();
}
