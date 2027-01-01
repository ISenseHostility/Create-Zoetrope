package createzoetrope.client;

import java.util.List;

import com.zurrtum.create.client.api.goggles.IHaveGoggleInformation;
import com.zurrtum.create.client.foundation.blockEntity.behaviour.tooltip.TooltipBehaviour;
import com.zurrtum.create.client.foundation.utility.CreateLang;

import createzoetrope.ProjectionLensBlockEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** What goggles show for a lens: the size of its picture, or the reason there isn't one. */
class ProjectionLensTooltip extends TooltipBehaviour<ProjectionLensBlockEntity> implements IHaveGoggleInformation {
    ProjectionLensTooltip(ProjectionLensBlockEntity lens) {
        super(lens);
    }

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        CreateLang.builder().add(Component.translatable("createzoetrope.goggles.lens")).forGoggles(tooltip);
        if (blockEntity.getZoetrope() == null)
            problem(tooltip, Component.translatable("createzoetrope.goggles.lens.no_zoetrope"));
        else if (blockEntity.getWallDistance() == 0)
            problem(tooltip, Component.translatable(switch (blockEntity.getAim()) {
                case AHEAD -> "createzoetrope.goggles.lens.no_wall";
                case UP -> "createzoetrope.goggles.lens.no_ceiling";
                case DOWN -> "createzoetrope.goggles.lens.no_floor";
            }, ProjectionLensBlockEntity.RANGE));
        else
            CreateLang.builder().add(Component.translatable("createzoetrope.goggles.lens.size",
                    blockEntity.getSize(), blockEntity.getSize()))
                .style(ChatFormatting.GRAY).forGoggles(tooltip, 1);
        return true;
    }

    private static void problem(List<Component> tooltip, Component text) {
        CreateLang.builder().add(text).style(ChatFormatting.GOLD).forGoggles(tooltip, 1);
    }
}
