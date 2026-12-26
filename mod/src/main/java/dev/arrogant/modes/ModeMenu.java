package dev.arrogant.modes;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;

/** Client-only entry point. The title screen never edits an existing world's file. */
@EventBusSubscriber(modid = ArrogantModes.ID, value = Dist.CLIENT)
public final class ModeMenu {
    private static final int BUTTON_WIDTH = 112;
    private static final String SCOPE = "仅用于还没有模式记录的本地世界。";

    private ModeMenu() {}

    @SubscribeEvent
    public static void disconnect(ClientPlayerNetworkEvent.LoggingOut event) {
        if (event.getConnection() != null && !event.getConnection().isMemoryConnection()) {
            PackMode.publish(PackMode.CLASSIC);
        }
    }

    @SubscribeEvent
    public static void titleScreen(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof TitleScreen title)) return;
        int right = title.width - BUTTON_WIDTH - 6;
        int x = occupied(event, right) ? 6 : right;
        Button button = Button.builder(label(readDefault()), self ->
                title.getMinecraft().setScreen(new Picker(title, self)))
                .bounds(x, 5, BUTTON_WIDTH, 20).build();
        button.setTooltip(Tooltip.create(Component.literal(SCOPE)));
        event.addListener(button);
    }

    private static boolean occupied(ScreenEvent.Init.Post event, int x) {
        return event.getListenersList().stream().anyMatch(child -> child instanceof AbstractWidget widget
                && widget.visible && widget.getY() < 26 && widget.getRight() >= x);
    }

    private static Component label(PackMode mode) {
        return Component.literal("默认模式：" + (mode == null ? "请设置" : mode.title()));
    }

    private static PackMode readDefault() {
        try {
            return ModeStore.read(ArrogantModes.defaultPath(), PackMode.CLASSIC);
        } catch (IOException e) {
            ArrogantModes.LOG.warn("Cannot read the local mode preference", e);
            return null;
        }
    }

    private static class Picker extends Screen {
        private final Screen parent;
        private final Button opener;
        private final Map<PackMode, Button> options = new EnumMap<>(PackMode.class);
        private final PackMode initial = readDefault();
        private PackMode selected = initial == null ? PackMode.CLASSIC : initial;
        private String error = initial == null ? "无法读取原设置，请重新选择后保存。" : null;
        private Button save;
        private int top;
        private int left;

        Picker(Screen parent, Button opener) {
            super(Component.literal("单人游戏 · 默认整合包模式"));
            this.parent = parent;
            this.opener = opener;
        }

        @Override
        protected void init() {
            top = height / 2 - 103;
            left = width / 2 - 142;
            for (PackMode mode : PackMode.values()) {
                options.put(mode, addRenderableWidget(Button.builder(Component.literal(mode.title()), self -> {
                    selected = mode;
                    error = null;
                    update();
                }).bounds(left, top + 47 + 35 * mode.ordinal(), 76, 22).build()));
            }
            save = addRenderableWidget(Button.builder(Component.literal("保存默认模式"), self -> save())
                    .bounds(left, top + 184, 139, 20).build());
            addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, self -> onClose())
                    .bounds(left + 145, top + 184, 139, 20).build());
            update();
        }

        private void update() {
            save.active = selected != initial || error != null;
            options.forEach((mode, button) -> button.setMessage(selected == mode
                    ? Component.literal("已选 " + mode.title()).withStyle(ChatFormatting.YELLOW)
                    : Component.literal(mode.title())));
        }

        private void save() {
            try {
                ModeStore.write(ArrogantModes.defaultPath(), selected);
                opener.setMessage(label(selected));
                onClose();
            } catch (IOException e) {
                ArrogantModes.LOG.error("Cannot save the local mode preference", e);
                error = "保存失败，请检查配置目录的写入权限。";
            }
        }

        @Override
        public void onClose() {
            minecraft.setScreen(parent);
        }

        @Override
        public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            super.render(graphics, mouseX, mouseY, partialTick);
            int center = width / 2;
            graphics.drawCenteredString(font, title, center, top, 0xFFFFFF);
            graphics.drawCenteredString(font, SCOPE, center, top + 18, 0xCCCCCC);
            graphics.drawCenteredString(font, "多人游戏由服务器决定。", center, top + 30, 0xCCCCCC);
            row(graphics, PackMode.CASUAL, 0x9CECC2, "战斗更轻松，简化关键配方", "低成本制作强力材料与戒指");
            row(graphics, PackMode.CLASSIC, 0xABDBFF, "标准战斗难度与常规配方", "保留整合包原有的成长节奏");
            row(graphics, PackMode.EXPERT, 0xFFBD86, "加强敌人，跨模组加工与合成", "高成本换取更强的材料与戒指");
            graphics.drawCenteredString(font, "已有设置的世界请在任务书中切换，", center, top + 151, 0xDDDDDD);
            graphics.drawCenteredString(font, error != null ? error : "也可在游戏中使用 /acmode 指令。",
                    center, top + 164, error != null ? 0xFF8888 : 0xDDDDDD);
        }

        private void row(GuiGraphics graphics, PackMode mode, int color, String line1, String line2) {
            int y = options.get(mode).getY();
            graphics.drawString(font, line1, left + 88, y, color);
            graphics.drawString(font, line2, left + 88, y + 12, 0xDDDDDD);
        }
    }
}
