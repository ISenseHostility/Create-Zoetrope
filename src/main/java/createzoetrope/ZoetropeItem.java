package createzoetrope;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

public class ZoetropeItem extends BlockItem {
    public ZoetropeItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        InteractionResult result = super.place(context);
        Player player = context.getPlayer();
        if (result == InteractionResult.FAIL && player != null && context.getLevel().isClientSide())
            player.sendOverlayMessage(Component.translatable("createzoetrope.message.needs_space")
                .withStyle(ChatFormatting.RED));
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        long frames = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY)
            .nonEmptyItemCopyStream().count();
        // Also shown for poses without items, as those are why it won't stack with a new one
        if (frames > 0 || stack.has(CreateZoetrope.POSES))
            tooltip.accept(Component.translatable("createzoetrope.tooltip.frames", frames, ZoetropeBlockEntity.SLOTS)
                .withStyle(ChatFormatting.GRAY));
    }
}
