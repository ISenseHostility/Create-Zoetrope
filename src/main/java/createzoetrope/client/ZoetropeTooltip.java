package createzoetrope.client;

import java.util.List;

import com.zurrtum.create.client.foundation.blockEntity.behaviour.tooltip.KineticTooltipBehaviour;
import com.zurrtum.create.client.foundation.utility.CreateLang;

import createzoetrope.FrameLayout;
import createzoetrope.ZoetropeBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** What goggles show for a zoetrope: its frames and how fast they play, then its stress impact. */
class ZoetropeTooltip extends KineticTooltipBehaviour<ZoetropeBlockEntity> {
    ZoetropeTooltip(ZoetropeBlockEntity zoetrope) {
        super(zoetrope);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CreateLang.builder().add(Component.translatable("createzoetrope.goggles.header")).forGoggles(tooltip);
        CreateLang.builder().add(Component.translatable("createzoetrope.goggles.frames",
                blockEntity.countFrames(), ZoetropeBlockEntity.SLOTS))
            .style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
        CreateLang.builder().add(Component.translatable("createzoetrope.goggles.rate",
                String.format("%.1f", FrameLayout.framesPerSecond(blockEntity.getSpeed()))))
            .style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
        super.addToGoggleTooltip(tooltip, isPlayerSneaking);
        return true;
    }
}
