package ru.econgrowth.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import ru.econgrowth.client.EnterpriseClientState;
import ru.econgrowth.network.EnterprisePayloads;

/** Full-screen, paginated enterprise catalog for compact GUI viewports. */
final class EnterpriseCatalogScreen extends Screen {
    private int page;

    EnterpriseCatalogScreen() {
        super(Text.literal("EconGrowth • Каталог предприятий"));
    }

    @Override
    protected void init() {
        if (client != null && client.getNetworkHandler() != null) {
            ClientPlayNetworking.send(new EnterprisePayloads.RequestSnapshot());
        }
        addDrawableChild(net.minecraft.client.gui.widget.ButtonWidget.builder(
                Text.literal("← Назад"), b -> client.setScreen(EconGrowthScreen.enterprisesScreen()))
                .dimensions(width / 2 - 52, 8, 104, 20).build());
        addDrawableChild(net.minecraft.client.gui.widget.ButtonWidget.builder(
                Text.literal("‹ Предыдущая"), b -> {
                    page = Math.max(0, page - 1);
                }).dimensions(width / 2 - 112, height - 28, 104, 20).build());
        addDrawableChild(net.minecraft.client.gui.widget.ButtonWidget.builder(
                Text.literal("Следующая ›"), b -> {
                    page = Math.min(pageCount() - 1, page + 1);
                }).dimensions(width / 2 + 8, height - 28, 104, 20).build());
    }

    private int pageSize() {
        int rows = Math.max(1, Math.min(5, (height - 110) / 42));
        return rows * 2;
    }

    private int pageCount() {
        return Math.max(1, (EnterpriseClientState.catalog().size() + pageSize() - 1) / pageSize());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button != 0) return false;
        int panelWidth = Math.min(520, width - 24);
        int left = (width - panelWidth) / 2 + 12;
        int available = panelWidth - 24;
        int cardWidth = (available - 8) / 2;
        int panelHeight = Math.min(height - 12, 520);
        int panelTop = (height - panelHeight) / 2;
        int start = page * pageSize();
        var options = EnterpriseClientState.catalog();
        for (int i = 0; i < pageSize() && start + i < options.size(); i++) {
            int x = left + (i % 2) * (cardWidth + 8);
            int y = panelTop + 54 + (i / 2) * 42;
            if (mouseX >= x && mouseX <= x + cardWidth && mouseY >= y && mouseY <= y + 36) {
                if (client != null && client.getNetworkHandler() != null) {
                    ClientPlayNetworking.send(new EnterprisePayloads.PurchaseRequest(options.get(start + i).id()));
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
        // Keep EconGrowth workspaces visually consistent and avoid vanilla menu blur.
        this.renderDarkening(context);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xB9000000);
        int panelWidth = Math.min(520, width - 24);
        int panelHeight = Math.min(height - 12, 520);
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        context.fill(left, top, left + panelWidth, top + panelHeight, 0xF20D1720);
        context.drawBorder(left, top, panelWidth, panelHeight, 0xFFE0B96C);
        context.drawTextWithShadow(textRenderer, Text.literal("КАТАЛОГ ПРЕДПРИЯТИЙ"),
                left + 14, top + 32, 0xFFE7C879);
        var options = EnterpriseClientState.catalog();
        int pageSize = pageSize();
        page = Math.max(0, Math.min(pageCount() - 1, page));
        int start = page * pageSize;
        int panelLeft = left + 12;
        int available = panelWidth - 24;
        int cardWidth = (available - 8) / 2;
        for (int i = 0; i < pageSize && start + i < options.size(); i++) {
            var option = options.get(start + i);
            int x = panelLeft + (i % 2) * (cardWidth + 8);
            int y = top + 54 + (i / 2) * 42;
            boolean hovered = mouseX >= x && mouseX <= x + cardWidth
                    && mouseY >= y && mouseY <= y + 36;
            context.fill(x, y, x + cardWidth, y + 36, hovered ? 0xF04A5960 : 0xE51A2A35);
            context.drawBorder(x, y, cardWidth, 36, hovered ? 0xFFE0B96C : 0xFF718A96);
            String label = EnterpriseClientState.displayName(option.id());
            context.drawTextWithShadow(textRenderer, Text.literal(textRenderer.trimToWidth(label, cardWidth - 12)),
                    x + 6, y + 7, 0xFFF0F5F7);
            context.drawTextWithShadow(textRenderer,
                    Text.literal(EnterpriseClientState.displayCost(option.cost())),
                    x + 6, y + 21, 0xFFE7C879);
        }
        context.drawTextWithShadow(textRenderer,
                Text.literal("Страница " + (page + 1) + " / " + pageCount() + " • Нажми на предприятие для покупки"),
                left + 14, height - 42, 0xFFB8C8D1);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
