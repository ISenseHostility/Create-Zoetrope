package createzoetrope.client;

import com.mojang.blaze3d.platform.InputConstants;

import createzoetrope.FramePose;
import createzoetrope.Platform;
import createzoetrope.SetPosePacket;
import createzoetrope.ZoetropeBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** The wrench screen: poses one frame at a time, with the drum in view so changes show up as you drag. */
public class PoseScreen extends Screen {
    private static final int WIDTH = 150;
    private static final int HEIGHT = 124;
    private static final int PADDING = 8;
    private static final int ANGLE_STEP = 5;

    private final ZoetropeBlockEntity zoetrope;
    private int slot;
    private FramePose pose;
    private boolean unsent;

    private int left;
    private int top;
    private PoseSlider heightSlider;
    private PoseSlider tiltSlider;
    private PoseSlider turnSlider;

    private PoseScreen(ZoetropeBlockEntity zoetrope, int slot) {
        super(Component.translatable("block.createzoetrope.zoetrope"));
        this.zoetrope = zoetrope;
        this.slot = slot;
        this.pose = zoetrope.getPose(slot);
    }

    public static void open(ZoetropeBlockEntity zoetrope, int slot) {
        Minecraft.getInstance().setScreen(new PoseScreen(zoetrope, slot));
    }

    int slotBeingEdited(ZoetropeBlockEntity zoetrope) {
        return this.zoetrope == zoetrope ? slot : -1;
    }

    @Override
    protected void init() {
        // Off to the side, because the drum is in the middle of the view
        left = width - WIDTH - PADDING;
        top = (height - HEIGHT) / 2;
        int inner = WIDTH - PADDING * 2;
        int x = left + PADDING;

        addRenderableWidget(Button.builder(Component.literal("<"), button -> select(slot - 1))
            .bounds(x, top + 6, 20, 18)
            .tooltip(Tooltip.create(Component.translatable("createzoetrope.screen.previous"))).build());
        addRenderableWidget(Button.builder(Component.literal(">"), button -> select(slot + 1))
            .bounds(x + inner - 20, top + 6, 20, 18)
            .tooltip(Tooltip.create(Component.translatable("createzoetrope.screen.next"))).build());

        Component degrees = Component.literal("°");
        heightSlider = addRenderableWidget(new PoseSlider(x, top + 30, inner, "height",
            Component.translatable("createzoetrope.screen.height.unit"), 0, FramePose.MAX_HEIGHT, 1));
        tiltSlider = addRenderableWidget(new PoseSlider(x, top + 52, inner, "tilt", degrees,
            -FramePose.MAX_ANGLE, FramePose.MAX_ANGLE, ANGLE_STEP));
        turnSlider = addRenderableWidget(new PoseSlider(x, top + 74, inner, "turn", degrees,
            -FramePose.MAX_ANGLE, FramePose.MAX_ANGLE, ANGLE_STEP));

        int half = (inner - 4) / 2;
        addRenderableWidget(Button.builder(Component.translatable("createzoetrope.screen.reset"),
            button -> {
                change(FramePose.DEFAULT);
                showPose();
            }).bounds(x, top + 98, half, 18).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
            .bounds(x + half + 4, top + 98, half, 18).build());
        showPose();
    }

    private void showPose() {
        heightSlider.show(pose.height());
        tiltSlider.show(pose.tilt());
        turnSlider.show(pose.turn());
    }

    private void select(int newSlot) {
        send();
        slot = Mth.positiveModulo(newSlot, ZoetropeBlockEntity.SLOTS);
        pose = zoetrope.getPose(slot);
        showPose();
    }

    private void change(FramePose newPose) {
        if (newPose.equals(pose))
            return;
        pose = newPose;
        unsent = true;
    }

    /** At most once a tick, however fast the slider moves. */
    private void send() {
        if (!unsent)
            return;
        unsent = false;
        Platform.INSTANCE.sendToServer(new SetPosePacket(zoetrope.getBlockPos(), slot, pose));
    }

    @Override
    public void tick() {
        send();
        if (zoetrope.isRemoved() || !SetPosePacket.canEdit(minecraft.player, zoetrope.getBlockPos()))
            onClose();
    }

    @Override
    public void removed() {
        send();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {
        // Kept on top of older updates still arriving from the server, which would make dragging jump back
        zoetrope.previewPose(slot, pose);
        // Just a panel: the usual background would hide the drum
        graphics.fill(left, top, left + WIDTH, top + HEIGHT, 0xD0101010);
        graphics.renderOutline(left, top, WIDTH, HEIGHT, 0xFFB98F44);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
        Component title = Component.translatable("createzoetrope.screen.title", slot + 1, ZoetropeBlockEntity.SLOTS);
        graphics.drawCenteredString(font, title, left + WIDTH / 2, top + 11, 0xFFFFFF);
    }

    /** A slider that moves in whole steps. */
    private class PoseSlider extends AbstractSliderButton {
        private final Component name;
        private final Component unit;
        private final int min;
        private final int max;
        private final int step;

        PoseSlider(int x, int y, int width, String name, Component unit, int min, int max, int step) {
            super(x, y, width, 18, Component.empty(), 0);
            this.name = Component.translatable("createzoetrope.screen." + name);
            this.unit = unit;
            this.min = min;
            this.max = max;
            this.step = step;
        }

        int get() {
            return min + (int) Math.round(value * (max - min) / step) * step;
        }

        /** Moves the slider without counting as a change. */
        void show(int number) {
            value = (number - min) / (double) (max - min);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.empty().append(name).append(String.valueOf(get())).append(unit));
        }

        @Override
        protected void applyValue() {
            show(get());
            change(new FramePose(heightSlider.get(), tiltSlider.get(), turnSlider.get()));
        }

        /** The game's own sliders move by a single pixel, which is less than a step here. */
        @Override
        public boolean keyPressed(int key, int scanCode, int modifiers) {
            if (key != InputConstants.KEY_LEFT && key != InputConstants.KEY_RIGHT)
                return super.keyPressed(key, scanCode, modifiers);
            show(Mth.clamp(get() + (key == InputConstants.KEY_LEFT ? -step : step), min, max));
            applyValue();
            return true;
        }
    }
}
