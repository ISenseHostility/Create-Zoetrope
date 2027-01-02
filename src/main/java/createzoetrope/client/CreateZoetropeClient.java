package createzoetrope.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.KineticStats;
import com.simibubi.create.foundation.item.TooltipModifier;

import createzoetrope.CreateZoetrope;
import createzoetrope.FrameLayout;
import createzoetrope.ZoetropeBlock;
import createzoetrope.ZoetropeBlockEntity;
import net.createmod.catnip.lang.FontHelper;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.common.NeoForge;

@Mod(value = CreateZoetrope.ID, dist = Dist.CLIENT)
public class CreateZoetropeClient {
    public CreateZoetropeClient(IEventBus modBus) {
        ZoetropeRenderer.init();
        modBus.addListener(CreateZoetropeClient::clientSetup);
        modBus.addListener(CreateZoetropeClient::registerRenderers);
        NeoForge.EVENT_BUS.addListener(CreateZoetropeClient::highlight);
    }

    private static void clientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            addTooltip(CreateZoetrope.ZOETROPE_ITEM.get());
            addTooltip(CreateZoetrope.PROJECTION_LENS_ITEM.get());
            addTooltip(CreateZoetrope.PROJECTION_SCREEN_ITEM.get());
            PonderIndex.addPlugin(new ZoetropePonderPlugin());
        });
    }

    /** Create's usual "Hold Shift" summary, plus stress figures where they apply. */
    private static void addTooltip(Item item) {
        TooltipModifier.REGISTRY.register(item, new ItemDescription.Modifier(item, FontHelper.Palette.STANDARD_CREATE)
            .andThen(TooltipModifier.mapNull(KineticStats.create(item))));
    }

    private static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(CreateZoetrope.ZOETROPE_BE.get(), ZoetropeRenderer::new);
        event.registerBlockEntityRenderer(CreateZoetrope.PROJECTION_LENS_BE.get(), ProjectionLensRenderer::new);
    }

    /** The slot to outline on a drum that is standing still, or -1. */
    static int highlightedSlot(ZoetropeBlockEntity zoetrope) {
        Minecraft mc = Minecraft.getInstance();
        if (zoetrope.getSpeed() != 0 || mc.player == null || mc.player.isSpectator())
            return -1;
        if (mc.screen instanceof PoseScreen screen)
            return screen.slotBeingEdited(zoetrope);
        if (mc.screen != null || mc.options.hideGui || !(mc.hitResult instanceof BlockHitResult hit)
            || !zoetrope.getBlockPos().equals(ZoetropeBlock.centerAt(mc.level, hit.getBlockPos())))
            return -1;
        return FrameLayout.slotAt(zoetrope.getBlockPos(), hit.getLocation());
    }

    /** Outlines the whole deck, instead of whichever of its nine blocks is being looked at. */
    private static void highlight(RenderHighlightEvent.Block event) {
        BlockPos center = ZoetropeBlock.centerAt(Minecraft.getInstance().level, event.getTarget().getBlockPos());
        if (center == null)
            return;
        event.setCanceled(true);
        Vec3 camera = event.getCamera().getPosition();
        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(center.getX() + 0.5 - camera.x, center.getY() - camera.y, center.getZ() + 0.5 - camera.z);
        VertexConsumer lines = event.getMultiBufferSource().getBuffer(RenderType.lines());
        float radius = 22.6f / 16;
        for (float y : new float[] {2.5f / 16, 6 / 16f}) {
            for (int side = 0; side < ZoetropeBlockEntity.SLOTS; side++) {
                double from = Math.toRadians((side - 0.5) * FrameLayout.STEP);
                double to = Math.toRadians((side + 0.5) * FrameLayout.STEP);
                line(lines, poseStack.last(), radius * (float) Math.sin(from), radius * (float) Math.cos(from),
                    radius * (float) Math.sin(to), radius * (float) Math.cos(to), y);
            }
        }
        poseStack.popPose();
    }

    private static void line(VertexConsumer lines, PoseStack.Pose pose, float x0, float z0, float x1, float z1, float y) {
        float length = (float) Math.hypot(x1 - x0, z1 - z0);
        float nx = (x1 - x0) / length;
        float nz = (z1 - z0) / length;
        lines.addVertex(pose, x0, y, z0).setColor(0, 0, 0, 0.4f).setNormal(pose, nx, 0, nz);
        lines.addVertex(pose, x1, y, z1).setColor(0, 0, 0, 0.4f).setNormal(pose, nx, 0, nz);
    }
}
