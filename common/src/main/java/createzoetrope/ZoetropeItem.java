package createzoetrope;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public class ZoetropeItem extends BlockItem {
    public ZoetropeItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        InteractionResult result = super.place(context);
        Player player = context.getPlayer();
        if (result == InteractionResult.FAIL && player != null && context.getLevel().isClientSide)
            player.displayClientMessage(Component.translatable("createzoetrope.message.needs_space")
                .withStyle(ChatFormatting.RED), true);
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        CompoundTag tag = getBlockEntityData(stack);
        // Also shown for poses without items, as those are why it won't stack with a new one
        if (tag == null)
            return;
        int frames = ZoetropeBlockEntity.countFrames(tag);
        if (frames > 0 || tag.contains(ZoetropeBlockEntity.POSES_TAG))
            tooltip.add(Component.translatable("createzoetrope.tooltip.frames", frames, ZoetropeBlockEntity.SLOTS)
                .withStyle(ChatFormatting.GRAY));
    }
}
