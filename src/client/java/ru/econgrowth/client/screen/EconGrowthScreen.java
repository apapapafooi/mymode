package ru.econgrowth.client.screen;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import ru.econgrowth.client.BankClientState;
import ru.econgrowth.client.MarketClientState;
import ru.econgrowth.client.EnterpriseClientState;
import ru.econgrowth.network.BankingPayloads;
import ru.econgrowth.network.MarketPayloads;
import ru.econgrowth.network.EnterprisePayloads;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * First client-side UI vertical slice.
 *
 * This screen intentionally contains navigation and presentation only.
 * Economic values and operations are not fabricated or mutated on the client.
 */
public final class EconGrowthScreen extends Screen {
    private static final Identifier PANEL =
            Identifier.of("econgrowth", "textures/gui/panel_frame.png");
    private static final Identifier CARD =
            Identifier.of("econgrowth", "textures/gui/card_frame.png");

    private final Section section;
    private TextFieldWidget recipientField;
    private TextFieldWidget amountField;
    private TextFieldWidget enterpriseQuantityField;
    private TextFieldWidget marketQuantityField;

    public EconGrowthScreen() {
        this(Section.HOME);
    }

    private EconGrowthScreen(Section section) {
        super(Text.literal("EconGrowth 2.0"));
        this.section = section;
    }

    @Override
    protected void init() {
        int panelWidth = panelWidth();
        int left = (this.width - panelWidth) / 2;
        int buttonWidth = Math.min(132, (panelWidth - 56) / 3);
        int gap = 10;
        int total = buttonWidth * 3 + gap * 2;
        int startX = this.width / 2 - total / 2;
        int buttonY = this.height / 2 + 28;

        if (section == Section.BANK) {
            recipientField = new TextFieldWidget(this.textRenderer, this.width / 2 - 150,
                    this.height / 2 - 10, 140, 20, Text.literal("Получатель"));
            recipientField.setMaxLength(16);
            recipientField.setPlaceholder(Text.literal("Ник игрока"));
            amountField = new TextFieldWidget(this.textRenderer, this.width / 2 + 5,
                    this.height / 2 - 10, 90, 20, Text.literal("Сумма"));
            amountField.setMaxLength(19);
            amountField.setPlaceholder(Text.literal("Сумма, мон."));
            addDrawableChild(recipientField);
            addDrawableChild(amountField);
            addDrawableChild(ButtonWidget.builder(Text.literal("Перевести"), button -> submitTransfer())
                    .dimensions(this.width / 2 + 102, this.height / 2 - 10, 86, 20).build());
            if (this.client != null && this.client.getNetworkHandler() != null) {
                ClientPlayNetworking.send(new BankingPayloads.RequestBalance());
            }
        } else if (section == Section.HOME) {
            addDrawableChild(ButtonWidget.builder(Text.literal("Банк"),
                    button -> open(Section.BANK))
                    .dimensions(startX, buttonY, buttonWidth, 28).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Рынок"),
                    button -> open(Section.MARKET))
                    .dimensions(startX + buttonWidth + gap, buttonY, buttonWidth, 28).build());
            addDrawableChild(ButtonWidget.builder(Text.literal("Предприятия"),
                    button -> open(Section.ENTERPRISES))
                    .dimensions(startX + (buttonWidth + gap) * 2, buttonY, buttonWidth, 28).build());
        } else {
            if (section == Section.MARKET && this.client != null
                    && this.client.getNetworkHandler() != null) {
                MarketClientState.reset();
                ClientPlayNetworking.send(new MarketPayloads.RequestSnapshot());
                marketQuantityField = new TextFieldWidget(this.textRenderer,
                        this.width / 2 - 70, this.height / 2 + 88, 60, 20,
                        Text.literal("Количество"));
                marketQuantityField.setMaxLength(7);
                marketQuantityField.setText("64");
                addDrawableChild(marketQuantityField);
                addDrawableChild(ButtonWidget.builder(Text.literal("Продать из руки"), button -> sellHeldItem())
                        .dimensions(this.width / 2 - 4, this.height / 2 + 88, 116, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Обновить рынок"), button ->
                                ClientPlayNetworking.send(new MarketPayloads.RequestSnapshot()))
                        .dimensions(this.width / 2 - 70, this.height / 2 + 116, 140, 22).build());
            } else if (section == Section.ENTERPRISES && this.client != null
                    && this.client.getNetworkHandler() != null) {
                EnterpriseClientState.reset();
                ClientPlayNetworking.send(new EnterprisePayloads.RequestSnapshot());

                enterpriseQuantityField = new TextFieldWidget(this.textRenderer,
                        this.width / 2 - 34, this.height / 2 + 52, 68, 20,
                        Text.literal("Количество"));
                enterpriseQuantityField.setMaxLength(7);
                enterpriseQuantityField.setText("1");
                enterpriseQuantityField.setPlaceholder(Text.literal("Кол-во"));
                addDrawableChild(enterpriseQuantityField);

                int actionWidth = 90;
                int actionGap = 6;
                int actionStart = this.width / 2 - (actionWidth * 4 + actionGap * 3) / 2;
                int actionY = this.height / 2 + 78;
                addDrawableChild(ButtonWidget.builder(Text.literal("Запустить"), button -> startFirstEnterprise())
                        .dimensions(actionStart, actionY, actionWidth, 22).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Следующее предприятие"), button -> {
                            EnterpriseClientState.nextEnterprise();
                            if (this.client != null && this.client.player != null) {
                                this.client.player.sendMessage(Text.literal(
                                        "Выбрано предприятие " + EnterpriseClientState.selectedEnterpriseNumber()
                                                + " из " + EnterpriseClientState.ownedEnterpriseCount()), false);
                            }
                        })
                        .dimensions(this.width / 2 - 70, this.height / 2 + 104, 140, 20).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Положить"), button -> transferHeldItem(true))
                        .dimensions(actionStart + actionWidth + actionGap, actionY, actionWidth, 22).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Забрать"), button -> transferHeldItem(false))
                        .dimensions(actionStart + (actionWidth + actionGap) * 2, actionY, actionWidth, 22).build());
                addDrawableChild(ButtonWidget.builder(Text.literal("Улучшить"), button -> upgradeSelectedEnterprise())
                        .dimensions(actionStart + (actionWidth + actionGap) * 3, actionY, actionWidth, 22).build());
            }
            addDrawableChild(ButtonWidget.builder(Text.literal("Назад"),
                    button -> open(Section.HOME))
                    .dimensions(this.width / 2 - 70,
                            this.height / 2 + (section == Section.ENTERPRISES ? 128
                                    : section == Section.MARKET ? 146 : 72),
                            140, 28).build());
        }

        addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"),
                button -> close())
                .dimensions(this.width / 2 - 42,
                        this.height / 2 + (section == Section.ENTERPRISES ? 158
                        : section == Section.MARKET ? 178 : 112),
                        84, 20).build());
    }

    private static String formatMoney(long units) {
        return (units / 100) + "." + String.format(java.util.Locale.ROOT, "%02d", units % 100)
                + " мон.";
    }

    private void sellHeldItem() {
        if (this.client == null || this.client.getNetworkHandler() == null) return;
        int quantity;
        try {
            quantity = Integer.parseInt(marketQuantityField == null
                    ? "0" : marketQuantityField.getText().trim());
        } catch (NumberFormatException exception) {
            if (this.client.player != null) {
                this.client.player.sendMessage(Text.literal("Количество должно быть целым числом."), false);
            }
            return;
        }
        if (quantity <= 0 || quantity > 1_000_000) {
            if (this.client.player != null) {
                this.client.player.sendMessage(Text.literal("Количество должно быть от 1 до 1000000."), false);
            }
            return;
        }
        ClientPlayNetworking.send(new MarketPayloads.SellRequest(quantity));
    }

    private void submitTransfer() {
        if (recipientField == null || amountField == null || this.client == null
                || this.client.getNetworkHandler() == null) {
            return;
        }
        try {
            long amount = new java.math.BigDecimal(
                    amountField.getText().trim().replace(',', '.')).movePointRight(2).longValueExact();
            if (amount <= 0 || recipientField.getText().isBlank()) {
                BankClientState.update(BankClientState.balance(), "Укажи ник и сумму больше нуля.");
                return;
            }
            ClientPlayNetworking.send(new BankingPayloads.TransferRequest(
                    recipientField.getText().trim(), amount));
        } catch (NumberFormatException | ArithmeticException exception) {
            BankClientState.update(BankClientState.balance(),
                    "Укажи сумму в монетах, максимум два знака после запятой.");
        }
    }

    private void startFirstEnterprise() {
        if (this.client == null || this.client.getNetworkHandler() == null) return;
        var enterpriseId = EnterpriseClientState.firstEnterpriseId();
        if (enterpriseId.isEmpty()) {
            if (this.client.player != null) {
                this.client.player.sendMessage(Text.literal("Сначала приобрети предприятие."), false);
            }
            return;
        }
        ClientPlayNetworking.send(new EnterprisePayloads.StartRequest(enterpriseId.get().toString()));
    }

    private void upgradeSelectedEnterprise() {
        if (this.client == null || this.client.getNetworkHandler() == null) return;
        var enterpriseId = EnterpriseClientState.firstEnterpriseId();
        if (enterpriseId.isEmpty()) {
            if (this.client.player != null) {
                this.client.player.sendMessage(Text.literal("Сначала приобрети предприятие."), false);
            }
            return;
        }
        ClientPlayNetworking.send(new EnterprisePayloads.UpgradeRequest(enterpriseId.get().toString()));
    }

    private void transferHeldItem(boolean deposit) {
        if (this.client == null || this.client.getNetworkHandler() == null
                || this.client.player == null) return;
        var enterpriseId = EnterpriseClientState.firstEnterpriseId();
        if (enterpriseId.isEmpty()) {
            this.client.player.sendMessage(Text.literal("Сначала приобрети предприятие."), false);
            return;
        }
        var held = this.client.player.getMainHandStack();
        if (held.isEmpty()) {
            this.client.player.sendMessage(Text.literal("Возьми предмет в основную руку."), false);
            return;
        }
        int quantity;
        try {
            quantity = Integer.parseInt(enterpriseQuantityField == null
                    ? "1" : enterpriseQuantityField.getText().trim());
        } catch (NumberFormatException exception) {
            this.client.player.sendMessage(Text.literal("Количество должно быть целым числом."), false);
            return;
        }
        if (quantity <= 0 || quantity > 1_000_000) {
            this.client.player.sendMessage(Text.literal("Количество должно быть от 1 до 1000000."), false);
            return;
        }
        String itemId = net.minecraft.registry.Registries.ITEM.getId(held.getItem()).toString();
        ClientPlayNetworking.send(new EnterprisePayloads.WarehouseTransferRequest(
                enterpriseId.get().toString(), itemId, quantity, deposit));
    }

    private void open(Section target) {
        if (this.client != null) {
            this.client.setScreen(new EconGrowthScreen(target));
        }
    }

    private int panelWidth() {
        return Math.min(520, Math.max(300, this.width - 32));
    }

    private int panelHeight() {
        if (section == Section.ENTERPRISES) {
            return Math.min(480, Math.max(420, this.height - 32));
        }
        if (section == Section.MARKET) {
            return Math.min(420, Math.max(360, this.height - 32));
        }
        return Math.min(300, Math.max(220, this.height - 32));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);

        int panelWidth = panelWidth();
        int panelHeight = panelHeight();
        int left = (this.width - panelWidth) / 2;
        int top = (this.height - panelHeight) / 2;

        drawNineSlice(context, PANEL, left, top, panelWidth, panelHeight, 8);

        context.drawText(this.textRenderer, Text.literal("EconGrowth"),
                left + 24, top + 22, 0xF0F5F7, false);
        context.drawText(this.textRenderer, Text.literal("2.0"),
                left + 174, top + 22, 0xE7C879, false);
        context.drawText(this.textRenderer, Text.literal("Развивай экономику. Строй будущее."),
                left + 24, top + 42, 0xB8C8D1, false);

        if (section == Section.HOME) {
            drawHome(context, left, top, panelWidth);
        } else {
            drawSection(context, left, top, panelWidth);
        }

        context.drawText(this.textRenderer,
                Text.literal("ECONGROWTH 2.0  •  ЭКОНОМИКА РАСТЁТ ВМЕСТЕ С ТОБОЙ"),
                left + 24, top + panelHeight - 22, 0x879AA6, false);

        super.render(context, mouseX, mouseY, delta);
    }

    private void drawHome(DrawContext context, int left, int top, int width) {
        int cardY = top + 94;
        int cardWidth = (width - 64) / 3;
        String[] numbers = {"01", "02", "03"};
        String[] names = {"Банк", "Рынок", "Предприятия"};
        String[] descriptions = {"Счета и переводы", "Товары и цены", "Производство и рост"};

        for (int i = 0; i < 3; i++) {
            int x = left + 16 + i * (cardWidth + 8);
            drawNineSlice(context, CARD, x, cardY, cardWidth, 100, 7);
            context.drawText(this.textRenderer, Text.literal(numbers[i]),
                    x + 14, cardY + 13, 0xE7C879, false);
            context.drawText(this.textRenderer, Text.literal(names[i]),
                    x + 14, cardY + 43, 0xF0F5F7, false);
            context.drawText(this.textRenderer, Text.literal(descriptions[i]),
                    x + 14, cardY + 66, 0xB8C8D1, false);
        }

        context.drawText(this.textRenderer,
                Text.literal("Зимний сезон начинается с больших начинаний."),
                left + 24, top + 220, 0xE6EEF2, false);
        context.drawText(this.textRenderer,
                Text.literal("Продавай ресурсы, чтобы открыть своё первое предприятие."),
                left + 24, top + 238, 0xA8BAC5, false);
    }

    private void drawSection(DrawContext context, int left, int top, int width) {
        context.drawText(this.textRenderer, Text.literal(section.title),
                left + 24, top + 92, 0xF0F5F7, false);
        context.drawText(this.textRenderer, Text.literal(section.description),
                left + 24, top + 116, 0xB8C8D1, false);
        if (section == Section.BANK) {
            context.drawText(this.textRenderer,
                    Text.literal("Баланс: " + formatMoney(BankClientState.balance())),
                    left + 24, top + 150, 0xE7C879, false);
            context.drawText(this.textRenderer, Text.literal(BankClientState.message()),
                    left + 24, top + 174, 0xB8C8D1, false);
            context.drawText(this.textRenderer,
                    Text.literal("Переводы доступны игрокам, находящимся на сервере."),
                    left + 24, top + 198, 0xA8BAC5, false);
        } else if (section == Section.MARKET) {
            String[] lines = MarketClientState.snapshot().split("\\n");
            int lineY = top + 140;
            for (int i = 0; i < Math.min(lines.length, 10); i++) {
                context.drawText(this.textRenderer, Text.literal(lines[i]),
                        left + 24, lineY + i * 16, i == 0 ? 0xE7C879 : 0xB8C8D1, false);
            }
        } else if (section == Section.ENTERPRISES) {
            String[] lines = EnterpriseClientState.selectedSnapshot().split("\\n");
            int lineY = top + 144;
            int displayedLines = 0;
            for (String rawLine : lines) {
                if (rawLine.startsWith("ID: ") || displayedLines >= 5) continue;
                String line = rawLine;
                if (line.length() > 68) line = line.substring(0, 65) + "...";
                context.drawText(this.textRenderer, Text.literal(line),
                        left + 24, lineY + displayedLines * 13,
                        displayedLines == 0 ? 0xE7C879 : 0xB8C8D1, false);
                displayedLines++;
            }

            context.drawText(this.textRenderer, Text.literal("ДОСТУПНЫ ДЛЯ ПОКУПКИ"),
                    left + 24, top + 214, 0xE7C879, false);
            var options = EnterpriseClientState.catalog();
            int optionWidth = (width - 56) / 2;
            for (int i = 0; i < Math.min(options.size(), 4); i++) {
                var option = options.get(i);
                int column = i % 2;
                int row = i / 2;
                int x = left + 24 + column * (optionWidth + 8);
                int y = top + 230 + row * 23;
                context.fill(x, y, x + optionWidth, y + 20, 0xD91B2B34);
                context.drawBorder(x, y, optionWidth, 20, 0xFF536B78);
                String label = EnterpriseClientState.displayName(option.id());
                context.drawText(this.textRenderer,
                        Text.literal(label + " • " + EnterpriseClientState.displayCost(option.cost())),
                        x + 6, y + 6, 0xF0F5F7, false);
            }
            if (options.isEmpty()) {
                context.drawText(this.textRenderer,
                        Text.literal("Нет доступных определений предприятий в datapack."),
                        left + 24, top + 232, 0xA8BAC5, false);
            } else if (options.size() > 4) {
                context.drawText(this.textRenderer,
                        Text.literal("Показаны первые 4 варианта."),
                        left + 24, top + 278, 0x879AA6, false);
            }
        }
    }

    private static void drawNineSlice(DrawContext context, Identifier texture,
                                      int x, int y, int width, int height, int border) {
        int sourceSize = 64;
        int centerSource = sourceSize - border * 2;
        int centerWidth = width - border * 2;
        int centerHeight = height - border * 2;

        // Corners
        context.drawTexture(texture, x, y, 0, 0, border, border, sourceSize, sourceSize);
        context.drawTexture(texture, x + width - border, y, sourceSize - border, 0,
                border, border, sourceSize, sourceSize);
        context.drawTexture(texture, x, y + height - border, 0, sourceSize - border,
                border, border, sourceSize, sourceSize);
        context.drawTexture(texture, x + width - border, y + height - border,
                sourceSize - border, sourceSize - border, border, border, sourceSize, sourceSize);

        // Edges and center
        context.drawTexture(texture, x + border, y, border, 0, centerWidth, border,
                sourceSize, sourceSize);
        context.drawTexture(texture, x + border, y + height - border, border,
                sourceSize - border, centerWidth, border, sourceSize, sourceSize);
        context.drawTexture(texture, x, y + border, 0, border, border, centerHeight,
                sourceSize, sourceSize);
        context.drawTexture(texture, x + width - border, y + border,
                sourceSize - border, border, border, centerHeight, sourceSize, sourceSize);
        context.drawTexture(texture, x + border, y + border, border, border,
                centerWidth, centerHeight, sourceSize, sourceSize);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && section == Section.ENTERPRISES
                && this.client != null && this.client.getNetworkHandler() != null) {
            int panelWidth = panelWidth();
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight()) / 2;
            int optionWidth = (panelWidth - 56) / 2;
            var options = EnterpriseClientState.catalog();
            for (int i = 0; i < Math.min(options.size(), 4); i++) {
                int column = i % 2;
                int row = i / 2;
                int x = left + 24 + column * (optionWidth + 8);
                int y = top + 230 + row * 23;
                if (mouseX >= x && mouseX <= x + optionWidth
                        && mouseY >= y && mouseY <= y + 20) {
                    ClientPlayNetworking.send(new EnterprisePayloads.PurchaseRequest(
                            options.get(i).id()));
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private enum Section {
        HOME("", ""),
        BANK("Банк", "Банковские счета и переводы"),
        MARKET("Рынок", "Общий рынок товаров, спроса и цен"),
        ENTERPRISES("Предприятия", "Производство, склады и модернизация");

        private final String title;
        private final String description;

        Section(String title, String description) {
            this.title = title;
            this.description = description;
        }
    }
}
