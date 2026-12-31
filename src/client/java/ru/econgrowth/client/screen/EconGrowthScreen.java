package ru.econgrowth.client.screen;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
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
    private static final String BUILD_TAG = "2.0-rc";

    private final Section section;
    private TextFieldWidget recipientField;
    private TextFieldWidget amountField;
    private TextFieldWidget enterpriseQuantityField;
    private TextFieldWidget marketQuantityField;
    private TextFieldWidget marketSearchField;
    private ButtonWidget marketBuyButton;
    private TextFieldWidget procurementBudgetField;
    private TextFieldWidget autoSaleReserveField;
    private TextFieldWidget autoSaleLimitField;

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
        int buttonY = (this.height - panelHeight()) / 2 + panelHeight() - 64;

        if (section == Section.BANK) {
            int bankGap = 8;
            int availableWidth = panelWidth - 36;
            int recipientWidth = Math.min(140, (int) ((availableWidth - bankGap * 2) * 0.42));
            int amountWidth = Math.min(90, (int) ((availableWidth - bankGap * 2) * 0.27));
            int transferWidth = Math.min(86,
                    availableWidth - recipientWidth - amountWidth - bankGap * 2);
            int bankGroupWidth = recipientWidth + amountWidth + transferWidth + bankGap * 2;
            int bankStart = this.width / 2 - bankGroupWidth / 2;
            int bankY = panelHeight() < 300
                    ? (this.height - panelHeight()) / 2 + panelHeight() - 52
                    : this.height / 2 + 44;

            recipientField = new TextFieldWidget(this.textRenderer, bankStart,
                    bankY, recipientWidth, 20, Text.literal("Получатель"));
            recipientField.setMaxLength(16);
            recipientField.setPlaceholder(Text.literal("Ник игрока"));
            amountField = new TextFieldWidget(this.textRenderer, bankStart + recipientWidth + bankGap,
                    bankY, amountWidth, 20, Text.literal("Сумма"));
            amountField.setMaxLength(19);
            amountField.setPlaceholder(Text.literal("Сумма, мон."));
            addDrawableChild(recipientField);
            addDrawableChild(amountField);
            addDrawableChild(themedButton(Text.literal("Перевести"), button -> submitTransfer())
                    .dimensions(bankStart + recipientWidth + bankGap + amountWidth + bankGap,
                            bankY, transferWidth, 20).build());
            if (this.client != null && this.client.getNetworkHandler() != null) {
                ClientPlayNetworking.send(new BankingPayloads.RequestBalance());
            }
        } else if (section == Section.HOME) {
            if (this.client != null && this.client.getNetworkHandler() != null) {
                ClientPlayNetworking.send(new BankingPayloads.RequestBalance());
                EnterpriseClientState.reset();
                ClientPlayNetworking.send(new EnterprisePayloads.RequestSnapshot());
            }
            addDrawableChild(themedButton(Text.literal("Банк"),
                    button -> open(Section.BANK))
                    .dimensions(startX, buttonY, buttonWidth, 28).build());
            addDrawableChild(themedButton(Text.literal("Рынок"),
                    button -> open(Section.MARKET))
                    .dimensions(startX + buttonWidth + gap, buttonY, buttonWidth, 28).build());
            addDrawableChild(themedButton(Text.literal("Предприятия"),
                    button -> open(Section.ENTERPRISES))
                    .dimensions(startX + (buttonWidth + gap) * 2, buttonY, buttonWidth, 28).build());
        } else {
            if (section == Section.MARKET && this.client != null
                    && this.client.getNetworkHandler() != null) {
                MarketClientState.reset();
                ClientPlayNetworking.send(new MarketPayloads.RequestSnapshot());
                int marketPanelTop = (this.height - panelHeight()) / 2;
                int marketPanelWidth = panelWidth();
                int marketGroupWidth = Math.min(252, marketPanelWidth - 40);
                int marketStart = this.width / 2 - marketGroupWidth / 2;
                int marketControlY = marketPanelTop + panelHeight() - (panelHeight() < 300 ? 60 : 112);
                if (panelHeight() >= 300) {
                    int searchWidth = Math.min(170, marketGroupWidth - 96);
                    marketSearchField = new TextFieldWidget(this.textRenderer,
                            marketStart, marketPanelTop + 108, searchWidth, 20, Text.literal("Поиск"));
                    marketSearchField.setMaxLength(32);
                    marketSearchField.setPlaceholder(Text.literal("Найти товар…"));
                    marketSearchField.setText(MarketClientState.searchQuery());
                    marketSearchField.setChangedListener(MarketClientState::setSearchQuery);
                    addDrawableChild(marketSearchField);
                    addDrawableChild(themedButton(Text.literal(MarketClientState.sortLabel()),
                                    button -> {
                                        MarketClientState.cycleSortMode();
                                        button.setMessage(Text.literal(MarketClientState.sortLabel()));
                                    })
                            .dimensions(marketStart + searchWidth + 8, marketPanelTop + 108,
                                    marketGroupWidth - searchWidth - 8, 20).build());
                }
                int quantityWidth = Math.min(60, marketGroupWidth / 3);
                int sellWidth = marketGroupWidth - quantityWidth - 8;
                marketQuantityField = new TextFieldWidget(this.textRenderer,
                        marketStart, marketControlY, quantityWidth, 20, Text.literal("Количество"));
                marketQuantityField.setMaxLength(7);
                marketQuantityField.setText("64");
                addDrawableChild(marketQuantityField);
                addDrawableChild(themedButton(Text.literal("Продать из руки"), button -> sellHeldItem())
                        .dimensions(marketStart + quantityWidth + 8, marketControlY, sellWidth, 20).build());
                marketBuyButton = themedButton(Text.literal("Купить выбранный товар"), button -> buySelectedMarketGood())
                        .dimensions(marketStart, marketControlY + 24, marketGroupWidth, 20).build();
                marketBuyButton.active = false;
                addDrawableChild(marketBuyButton);
                if (panelHeight() >= 300) {
                    addDrawableChild(themedButton(Text.literal("Выполнить ежедневный контракт"),
                                    button -> fulfillDailyContract())
                            .dimensions(marketStart, marketControlY + 48, marketGroupWidth, 20).build());
                }
                int pageButtonY = marketControlY - 24;
                int pageButtonWidth = 72;
                int pageGroupWidth = pageButtonWidth * 2 + 96;
                int pageStartX = this.width / 2 - pageGroupWidth / 2;
                addDrawableChild(themedButton(Text.literal("◀ Назад"),
                                button -> MarketClientState.previousPage(marketPageSize(), marketGoods().size()))
                        .dimensions(pageStartX, pageButtonY, pageButtonWidth, 20).build());
                addDrawableChild(themedButton(Text.literal("Вперёд ▶"),
                                button -> MarketClientState.nextPage(marketPageSize(), marketGoods().size()))
                        .dimensions(pageStartX + pageGroupWidth - pageButtonWidth,
                                pageButtonY, pageButtonWidth, 20).build());
            } else if (section == Section.ENTERPRISES && this.client != null
                    && this.client.getNetworkHandler() != null) {
                EnterpriseClientState.reset();
                ClientPlayNetworking.send(new EnterprisePayloads.RequestSnapshot());

                int panelLeft = (this.width - panelWidth()) / 2;
                int panelTop = (this.height - panelHeight()) / 2;
                int actionGap = 6;
                boolean compactActions = panelWidth() < 480;
                int actionWidth = compactActions ? (panelWidth() - 56 - actionGap) / 2 : 90;
                int actionY = panelTop + panelHeight() - enterpriseActionOffset();

                // On narrow screens use a two-column action grid instead of
                // forcing four buttons and the quantity field into one row.
                int quantityX = compactActions
                        ? this.width / 2 - 30
                        : this.width / 2 - (actionWidth * 4 + actionGap * 3) / 2 - 33;
                enterpriseQuantityField = new TextFieldWidget(this.textRenderer,
                        quantityX, compactActions ? actionY - 26 : actionY,
                        60, 20, Text.literal("Количество"));
                enterpriseQuantityField.setMaxLength(7);
                enterpriseQuantityField.setText("1");
                enterpriseQuantityField.setPlaceholder(Text.literal("Кол-во"));
                addDrawableChild(enterpriseQuantityField);

                int actionStart = compactActions ? panelLeft + 24
                        : this.width / 2 - (actionWidth * 4 + actionGap * 3) / 2 + 33;
                addDrawableChild(themedButton(Text.literal("Запустить"), button -> startFirstEnterprise())
                        .dimensions(actionStart, actionY, actionWidth, 22).build());
                addDrawableChild(themedButton(Text.literal("Положить"), button -> transferHeldItem(true))
                        .dimensions(actionStart + (compactActions ? actionWidth + actionGap : actionWidth + actionGap),
                                actionY, actionWidth, 22).build());
                int secondRowY = compactActions ? actionY + 26 : actionY;
                int secondRowX = compactActions ? actionStart : actionStart + (actionWidth + actionGap) * 2;
                addDrawableChild(themedButton(Text.literal("Забрать"), button -> transferHeldItem(false))
                        .dimensions(secondRowX, secondRowY, actionWidth, 22).build());
                addDrawableChild(themedButton(Text.literal("Улучшить"), button -> upgradeSelectedEnterprise())
                        .dimensions(compactActions ? secondRowX + actionWidth + actionGap
                                : secondRowX + actionWidth + actionGap, secondRowY, actionWidth, 22).build());

                if (panelHeight() >= 300) {
                    int logisticsY = panelTop + panelHeight() - 50;
                    int logisticsWidth = compactActions ? panelWidth() - 48 : 156;
                    int logisticsX = compactActions ? panelLeft + 24 : this.width / 2 - logisticsWidth / 2;
                    addDrawableChild(themedButton(Text.literal("Переместить на след. склад"),
                            button -> transferSelectedGoodsToNextEnterprise())
                            .dimensions(logisticsX, logisticsY, logisticsWidth, 20).build());
                }

                if (panelHeight() >= 430) {
                var procurement = EnterpriseClientState.selectedProcurement();
                int procurementY = panelTop + 286;
                int procurementStart = panelLeft + 24;
                int procurementWidth = panelWidth() - 48;
                int toggleWidth = Math.min(132, Math.max(100, procurementWidth / 3));
                int cycleWidth = 72;
                int budgetWidth = Math.min(112, Math.max(80, procurementWidth / 4));
                int saveWidth = Math.min(92, Math.max(72, procurementWidth - toggleWidth - cycleWidth - budgetWidth - 18));
                addDrawableChild(themedButton(Text.literal(procurement.enabled() ? "Автоснабжение: ВКЛ" : "Автоснабжение: ВЫКЛ"),
                        button -> {
                            boolean enabled = !EnterpriseClientState.selectedProcurement().enabled();
                            sendProcurementSettings(enabled, readProcurementBudget(),
                                    EnterpriseClientState.selectedProcurement().targetCycles());
                            button.setMessage(Text.literal(enabled ? "Автоснабжение: ВКЛ" : "Автоснабжение: ВЫКЛ"));
                        })
                        .dimensions(procurementStart, procurementY, toggleWidth, 20).build());
                addDrawableChild(themedButton(Text.literal("−"),
                        button -> sendProcurementSettings(EnterpriseClientState.selectedProcurement().enabled(),
                                readProcurementBudget(), Math.max(1,
                                        EnterpriseClientState.selectedProcurement().targetCycles() - 1)))
                        .dimensions(procurementStart + toggleWidth + 5, procurementY, 20, 20).build());
                addDrawableChild(themedButton(Text.literal("Циклы"),
                        button -> sendProcurementSettings(EnterpriseClientState.selectedProcurement().enabled(),
                                readProcurementBudget(),
                                EnterpriseClientState.selectedProcurement().targetCycles() % 4 + 1))
                        .dimensions(procurementStart + toggleWidth + 27, procurementY, cycleWidth - 22, 20).build());
                addDrawableChild(themedButton(Text.literal("+"),
                        button -> sendProcurementSettings(EnterpriseClientState.selectedProcurement().enabled(),
                                readProcurementBudget(), Math.min(4,
                                        EnterpriseClientState.selectedProcurement().targetCycles() + 1)))
                        .dimensions(procurementStart + toggleWidth + cycleWidth - 1, procurementY, 20, 20).build());
                int budgetX = procurementStart + toggleWidth + cycleWidth + 24;
                procurementBudgetField = new TextFieldWidget(this.textRenderer, budgetX,
                        procurementY, budgetWidth, 20, Text.literal("Лимит"));
                procurementBudgetField.setMaxLength(12);
                procurementBudgetField.setText(String.format(java.util.Locale.ROOT, "%.2f",
                        procurement.maximumSpendUnits() / 100.0));
                procurementBudgetField.setPlaceholder(Text.literal("Монеты"));
                addDrawableChild(procurementBudgetField);
                addDrawableChild(themedButton(Text.literal("Сохранить"),
                        button -> sendProcurementSettings(procurement.enabled(),
                                readProcurementBudget(), procurement.targetCycles()))
                        .dimensions(budgetX + budgetWidth + 5, procurementY, saveWidth, 20).build());
                int routeControlWidth = panelWidth() - 48;
                int routeGap = 6;
                int routeButtonWidth = Math.max(72, (routeControlWidth - routeGap * 2) / 3);
                int routeButtonY = panelTop + 310;
                int routeButtonX = panelLeft + 24;
                addDrawableChild(themedButton(Text.literal(
                                EnterpriseClientState.selectedInternalSupplyEnabled()
                                        ? "Свои поставки: ВКЛ" : "Свои поставки: ВЫКЛ"),
                        button -> {
                            boolean enabled = !EnterpriseClientState.selectedInternalSupplyEnabled();
                            sendInternalSupplyToggle(enabled);
                            button.setMessage(Text.literal(enabled ? "Свои поставки: ВКЛ" : "Свои поставки: ВЫКЛ"));
                        })
                        .dimensions(routeButtonX, routeButtonY, routeButtonWidth, 20).build());
                String preferredSourceLabel = EnterpriseClientState.selectedPreferredSourceLabel();
                addDrawableChild(themedButton(Text.literal(preferredSourceLabel),
                        button -> cyclePreferredSupplier())
                        .dimensions(routeButtonX + routeButtonWidth + routeGap,
                                routeButtonY, routeButtonWidth, 20).build());
                addDrawableChild(themedButton(Text.literal(
                                EnterpriseClientState.selectedFallbackSourcesEnabled()
                                        ? "Резервные склады: ВКЛ" : "Только приоритет"),
                        button -> {
                            boolean enabled = !EnterpriseClientState.selectedFallbackSourcesEnabled();
                            toggleFallbackSources();
                            button.setMessage(Text.literal(enabled ? "Резервные склады: ВКЛ" : "Только приоритет"));
                        })
                        .dimensions(routeButtonX + (routeButtonWidth + routeGap) * 2,
                                routeButtonY, routeButtonWidth, 20).build());
                var selectedTariff = EnterpriseClientState.selectedSaleTariff();
                addDrawableChild(themedButton(Text.literal(
                                "Тариф продажи: " + selectedTariff.displayName()
                                        + " (" + (selectedTariff.feeBasisPoints() / 100.0) + "%)"),
                        button -> cycleEnterpriseSaleTariff())
                        .dimensions(panelLeft + 24, panelTop + 358, 250, 20).build());
                var autoSale = EnterpriseClientState.selectedAutoSale();
                int autoSaleY = panelTop + 334;
                int autoSaleStart = panelLeft + 24;
                int autoSaleWidth = panelWidth() - 48;
                int autoSaleToggleWidth = Math.min(132, Math.max(100, autoSaleWidth / 3));
                int reserveWidth = 58;
                int limitWidth = 66;
                int autoSaleSaveWidth = Math.max(64,
                        autoSaleWidth - autoSaleToggleWidth - reserveWidth - limitWidth - 24);
                addDrawableChild(themedButton(Text.literal(autoSale.enabled()
                                ? "Автопродажа: ВКЛ" : "Автопродажа: ВЫКЛ"),
                        button -> {
                            boolean enabled = !EnterpriseClientState.selectedAutoSale().enabled();
                            sendAutoSaleSettings(enabled, readAutoSaleReserve(), readAutoSaleLimit());
                            button.setMessage(Text.literal(enabled ? "Автопродажа: ВКЛ" : "Автопродажа: ВЫКЛ"));
                        })
                        .dimensions(autoSaleStart, autoSaleY, autoSaleToggleWidth, 20).build());
                autoSaleReserveField = new TextFieldWidget(this.textRenderer,
                        autoSaleStart + autoSaleToggleWidth + 5, autoSaleY, reserveWidth, 20,
                        Text.literal("Резерв"));
                autoSaleReserveField.setMaxLength(7);
                autoSaleReserveField.setText(Integer.toString(autoSale.reservePerGood()));
                autoSaleReserveField.setPlaceholder(Text.literal("Резерв"));
                addDrawableChild(autoSaleReserveField);
                autoSaleLimitField = new TextFieldWidget(this.textRenderer,
                        autoSaleStart + autoSaleToggleWidth + reserveWidth + 10, autoSaleY,
                        limitWidth, 20, Text.literal("Лимит"));
                autoSaleLimitField.setMaxLength(7);
                autoSaleLimitField.setText(Integer.toString(autoSale.maximumItemsPerCycle()));
                autoSaleLimitField.setPlaceholder(Text.literal("Лимит"));
                addDrawableChild(autoSaleLimitField);
                addDrawableChild(themedButton(Text.literal("Сохранить"),
                        button -> sendAutoSaleSettings(autoSale.enabled(),
                                readAutoSaleReserve(), readAutoSaleLimit()))
                        .dimensions(autoSaleStart + autoSaleToggleWidth + reserveWidth
                                + limitWidth + 15, autoSaleY, autoSaleSaveWidth, 20).build());
                String specializationId = EnterpriseClientState.selectedSpecializationId();
                addDrawableChild(themedButton(Text.literal(
                                "Специализация: " + EnterpriseClientState.specializationLabel(specializationId)),
                        button -> cycleEnterpriseSpecialization())
                        .dimensions(panelLeft + 24, panelTop + 382, 250, 20).build());
                }

                int catalogPageSize = Math.max(1, enterpriseVisibleOptions());
                int catalogPagerY = panelTop + enterpriseOptionStartOffset() - 20;
                int catalogPagerX = panelLeft + panelWidth() - 70;
                addDrawableChild(themedButton(Text.literal("‹"),
                                button -> EnterpriseClientState.previousCatalogPage(catalogPageSize))
                        .dimensions(catalogPagerX, catalogPagerY, 24, 18).build());
                addDrawableChild(themedButton(Text.literal("›"),
                                button -> EnterpriseClientState.nextCatalogPage(catalogPageSize))
                        .dimensions(catalogPagerX + 28, catalogPagerY, 24, 18).build());

                if (panelHeight() >= 300) {
                    addDrawableChild(themedButton(Text.literal("Продать со склада"),
                            button -> sellSelectedWarehouseGoods())
                            .dimensions(this.width / 2 - 146, panelTop + panelHeight() - 76,
                                    140, 20).build());
                    addDrawableChild(themedButton(Text.literal("Следующее предприятие"), button -> {
                                EnterpriseClientState.nextEnterprise();
                                EnterpriseClientState.selectWarehouseItemId("");
                                if (this.client != null && this.client.player != null) {
                                    this.client.player.sendMessage(Text.literal(
                                            "Выбрано предприятие " + EnterpriseClientState.selectedEnterpriseNumber()
                                                    + " из " + EnterpriseClientState.ownedEnterpriseCount()), false);
                                }
                                if (this.client != null && this.client.getNetworkHandler() != null) {
                                    ClientPlayNetworking.send(new EnterprisePayloads.RequestSnapshot());
                                }
                            })
                             .dimensions(this.width / 2 + 6, panelTop + panelHeight() - 76,
                                    140, 20).build());
                }
            }
            if (panelHeight() >= 300) {
                addDrawableChild(themedButton(Text.literal("Назад"),
                        button -> open(Section.HOME))
                        .dimensions(this.width / 2 - 70,
                                (this.height - panelHeight()) / 2 + panelHeight() - 38,
                                140, 28).build());
            }
        }

        int closeX = (this.width - panelWidth()) / 2 + panelWidth() - 108;
        int closeY = (this.height - panelHeight()) / 2 + 18;
        addDrawableChild(themedButton(Text.literal("Закрыть"), button -> close())
                .dimensions(closeX, closeY, 84, 20).build());
    }

    private static ThemedButtonBuilder themedButton(Text label, ButtonWidget.PressAction action) {
        return new ThemedButtonBuilder(label, action);
    }

    private static final class ThemedButtonBuilder {
        private final Text label;
        private final ButtonWidget.PressAction action;
        private int x;
        private int y;
        private int width;
        private int height;

        private ThemedButtonBuilder(Text label, ButtonWidget.PressAction action) {
            this.label = label;
            this.action = action;
        }

        private ThemedButtonBuilder dimensions(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            return this;
        }

        private EconGrowthButtonWidget build() {
            return new EconGrowthButtonWidget(x, y, width, height, label, action);
        }
    }

    private static String formatMoney(long units) {
        return (units / 100) + "." + String.format(java.util.Locale.ROOT, "%02d", units % 100)
                + " мон.";
    }

    private void fulfillDailyContract() {
        if (this.client == null || this.client.getNetworkHandler() == null) return;
        ClientPlayNetworking.send(new MarketPayloads.ContractFulfillRequest());
    }

    private void buySelectedMarketGood() {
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
        ClientPlayNetworking.send(new MarketPayloads.BuyRequest(
                MarketClientState.selectedGoodItemId(), quantity));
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

    private void cycleEnterpriseSpecialization() {
        if (this.client == null || this.client.getNetworkHandler() == null) return;
        var enterpriseId = EnterpriseClientState.firstEnterpriseId();
        if (enterpriseId.isEmpty()) {
            if (this.client.player != null) {
                this.client.player.sendMessage(Text.literal("Сначала приобрети предприятие."), false);
            }
            return;
        }
        ClientPlayNetworking.send(new EnterprisePayloads.SpecializationRequest(
                enterpriseId.get().toString(), EnterpriseClientState.nextSpecializationId()));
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

    private void transferSelectedGoodsToNextEnterprise() {
        if (this.client == null || this.client.getNetworkHandler() == null
                || this.client.player == null) return;
        var source = EnterpriseClientState.firstEnterpriseId();
        var destination = EnterpriseClientState.nextEnterpriseId();
        String itemId = EnterpriseClientState.selectedWarehouseItemId();
        if (source.isEmpty() || destination.isEmpty()) {
            this.client.player.sendMessage(Text.literal(
                    "Для внутренней логистики нужны как минимум два предприятия."), false);
            return;
        }
        if (itemId.isBlank()) {
            this.client.player.sendMessage(Text.literal(
                    "Сначала выбери предмет на складе исходного предприятия."), false);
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
        ClientPlayNetworking.send(new EnterprisePayloads.InterEnterpriseTransferRequest(
                source.get().toString(), destination.get().toString(), itemId, quantity));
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

    private long readProcurementBudget() {
        if (procurementBudgetField == null) return EnterpriseClientState.selectedProcurement().maximumSpendUnits();
        try {
            long units = new java.math.BigDecimal(procurementBudgetField.getText().trim().replace(',', '.'))
                    .movePointRight(2).longValueExact();
            if (units < 0 || units > 1_000_000_000L) throw new ArithmeticException("out of range");
            return units;
        } catch (NumberFormatException | ArithmeticException exception) {
            if (this.client != null && this.client.player != null) {
                this.client.player.sendMessage(Text.literal(
                        "Лимит укажи числом от 0 до 10000000.00 монет."), false);
            }
            return -1L;
        }
    }

    private void sendInternalSupplyToggle(boolean enabled) {
        if (this.client == null || this.client.getNetworkHandler() == null) return;
        var enterpriseId = EnterpriseClientState.firstEnterpriseId();
        if (enterpriseId.isEmpty()) return;
        var procurement = EnterpriseClientState.selectedProcurement();
        ClientPlayNetworking.send(new EnterprisePayloads.ProcurementSettingsRequest(
                enterpriseId.get().toString(), procurement.enabled(), enabled,
                EnterpriseClientState.selectedPreferredSourceId().map(java.util.UUID::toString).orElse(""),
                EnterpriseClientState.selectedFallbackSourcesEnabled(),
                EnterpriseClientState.selectedDonorReserveCycles(),
                procurement.maximumSpendUnits(), procurement.targetCycles()));
    }

    private void cyclePreferredSupplier() {
        if (this.client == null || this.client.getNetworkHandler() == null) return;
        var enterpriseId = EnterpriseClientState.firstEnterpriseId();
        if (enterpriseId.isEmpty()) return;
        var procurement = EnterpriseClientState.selectedProcurement();
        ClientPlayNetworking.send(new EnterprisePayloads.ProcurementSettingsRequest(
                enterpriseId.get().toString(), procurement.enabled(),
                EnterpriseClientState.selectedInternalSupplyEnabled(),
                EnterpriseClientState.nextPreferredSourceChoice(),
                EnterpriseClientState.selectedFallbackSourcesEnabled(),
                EnterpriseClientState.selectedDonorReserveCycles(),
                procurement.maximumSpendUnits(), procurement.targetCycles()));
    }

    private void toggleFallbackSources() {
        if (this.client == null || this.client.getNetworkHandler() == null) return;
        var enterpriseId = EnterpriseClientState.firstEnterpriseId();
        if (enterpriseId.isEmpty()) return;
        var procurement = EnterpriseClientState.selectedProcurement();
        ClientPlayNetworking.send(new EnterprisePayloads.ProcurementSettingsRequest(
                enterpriseId.get().toString(), procurement.enabled(),
                EnterpriseClientState.selectedInternalSupplyEnabled(),
                EnterpriseClientState.selectedPreferredSourceId().map(java.util.UUID::toString).orElse(""),
                !EnterpriseClientState.selectedFallbackSourcesEnabled(),
                EnterpriseClientState.selectedDonorReserveCycles(),
                procurement.maximumSpendUnits(), procurement.targetCycles()));
    }

    private void sendProcurementSettings(boolean enabled, long maximumSpendUnits, int targetCycles) {
        if (this.client == null || this.client.getNetworkHandler() == null) return;
        if (maximumSpendUnits < 0 || targetCycles < 1 || targetCycles > 4) return;
        var enterpriseId = EnterpriseClientState.firstEnterpriseId();
        if (enterpriseId.isEmpty()) {
            if (this.client.player != null) this.client.player.sendMessage(
                    Text.literal("Сначала приобрети предприятие."), false);
            return;
        }
        ClientPlayNetworking.send(new EnterprisePayloads.ProcurementSettingsRequest(
                enterpriseId.get().toString(), enabled,
                EnterpriseClientState.selectedInternalSupplyEnabled(),
                EnterpriseClientState.selectedPreferredSourceId().map(java.util.UUID::toString).orElse(""),
                EnterpriseClientState.selectedFallbackSourcesEnabled(),
                EnterpriseClientState.selectedDonorReserveCycles(),
                maximumSpendUnits, targetCycles));
    }

    private int readAutoSaleReserve() {
        return readAutoSaleInteger(autoSaleReserveField,
                EnterpriseClientState.selectedAutoSale().reservePerGood(), 0, "резерв");
    }

    private int readAutoSaleLimit() {
        return readAutoSaleInteger(autoSaleLimitField,
                EnterpriseClientState.selectedAutoSale().maximumItemsPerCycle(), 1, "лимит");
    }

    private int readAutoSaleInteger(TextFieldWidget field, int fallback, int minimum, String label) {
        if (field == null) return fallback;
        try {
            int value = Integer.parseInt(field.getText().trim());
            if (value < minimum || value > 1_000_000) throw new NumberFormatException("out of range");
            return value;
        } catch (NumberFormatException exception) {
            if (this.client != null && this.client.player != null) {
                this.client.player.sendMessage(Text.literal(
                        "Автопродажа: " + label + " должен быть числом от "
                                + minimum + " до 1000000."), false);
            }
            return -1;
        }
    }

    private void cycleEnterpriseSaleTariff() {
        if (this.client == null || this.client.getNetworkHandler() == null) return;
        var enterpriseId = EnterpriseClientState.firstEnterpriseId();
        if (enterpriseId.isEmpty()) return;
        var next = EnterpriseClientState.selectedSaleTariff().next();
        ClientPlayNetworking.send(new EnterprisePayloads.SaleTariffRequest(
                enterpriseId.get().toString(), next.id()));
    }

    private void sendAutoSaleSettings(boolean enabled, int reservePerGood, int maximumItemsPerCycle) {
        if (this.client == null || this.client.getNetworkHandler() == null) return;
        if (reservePerGood < 0 || maximumItemsPerCycle <= 0) return;
        var enterpriseId = EnterpriseClientState.firstEnterpriseId();
        if (enterpriseId.isEmpty()) {
            if (this.client.player != null) this.client.player.sendMessage(
                    Text.literal("Сначала приобрети предприятие."), false);
            return;
        }
        ClientPlayNetworking.send(new EnterprisePayloads.AutoSaleSettingsRequest(
                enterpriseId.get().toString(), enabled, reservePerGood, maximumItemsPerCycle));
    }

    private void sellSelectedWarehouseGoods() {
        if (this.client == null || this.client.getNetworkHandler() == null
                || this.client.player == null) return;
        var enterpriseId = EnterpriseClientState.firstEnterpriseId();
        String itemId = EnterpriseClientState.selectedWarehouseItemId();
        if (enterpriseId.isEmpty() || itemId.isBlank()) {
            this.client.player.sendMessage(Text.literal(
                    "Сначала выбери товар в сетке склада."), false);
            return;
        }
        int quantity;
        try {
            quantity = Integer.parseInt(enterpriseQuantityField == null
                    ? "0" : enterpriseQuantityField.getText().trim());
        } catch (NumberFormatException exception) {
            this.client.player.sendMessage(Text.literal(
                    "Количество должно быть целым числом."), false);
            return;
        }
        if (quantity <= 0 || quantity > 1_000_000) {
            this.client.player.sendMessage(Text.literal(
                    "Количество должно быть от 1 до 1000000."), false);
            return;
        }
        ClientPlayNetworking.send(new EnterprisePayloads.WarehouseSaleRequest(
                enterpriseId.get().toString(), itemId, quantity));
    }

    private void open(Section target) {
        if (this.client != null) {
            this.client.setScreen(new EconGrowthScreen(target));
        }
    }

    private int panelWidth() {
        // The panel now grows on normal and wide GUI viewports; only genuinely
        // narrow windows use the compact width. This changes the actual frame size,
        // not merely its clipping behavior.
        int preferredWidth = this.width >= 1100 ? 680 : this.width >= 900 ? 600 : 520;
        return Math.max(1, Math.min(preferredWidth, this.width - 32));
    }

    private int marketVisibleRows() {
        // On very short windows the screen switches to a two-row trading layout:
        // goods remain selectable while the action controls occupy the bottom band.
        if (panelHeight() < 300) return 2;
        return Math.max(0, Math.min(11, (panelHeight() - 138 - 140 - 8) / 12));
    }

    /** Keeps every catalog entry reachable even when the viewport reduces visible rows. */
    private int marketPageSize() {
        int metadataRows = 0;
        boolean compactMarket = marketVisibleRows() < 7;
        for (String line : MarketClientState.snapshot().split("\\n")) {
            if (panelHeight() >= 300 && (line.startsWith("DAILY_CONTRACT") || line.startsWith("MARKET_REPUTATION")
                    || (!compactMarket && (line.startsWith("ТОВАРЫ И ЦЕНЫ")
                    || line.startsWith("Бюджет рынка:") || line.startsWith("ПРОГНОЗ РЫНКА")
                    || line.startsWith("Период "))))) {
                metadataRows++;
            }
        }
        return Math.max(1, marketVisibleRows() - metadataRows);
    }

    private boolean compactEnterpriseActions() {
        return panelWidth() < 480;
    }

    private int enterpriseActionOffset() {
        return panelHeight() < 300 ? 80 : compactEnterpriseActions() ? 154 : 112;
    }

    private int enterpriseOptionStartOffset() {
        return panelHeight() < 300 ? 60 : panelHeight() < 500 ? 140 : 356;
    }

    private int enterpriseVisibleOptions() {
        int actionY = panelHeight() - enterpriseActionOffset();
        int optionY = enterpriseOptionStartOffset();
        int rows = Math.max(0, (actionY - optionY - 24) / 23 + 1);
        return Math.min(4, rows * 2);
    }

    private int panelHeight() {
        if (section == Section.ENTERPRISES) {
            return Math.max(1, Math.min(520, this.height - 24));
        }
        if (section == Section.MARKET) {
            return Math.max(1, Math.min(420, this.height - 24));
        }
        return Math.max(1, Math.min(340, this.height - 24));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // Keep the 3D world crisp and bright; no blurred world background is rendered.
        context.fill(0, 0, this.width, this.height, 0x18000000);

        int panelWidth = panelWidth();
        int panelHeight = panelHeight();
        int left = (this.width - panelWidth) / 2;
        int top = (this.height - panelHeight) / 2;

        context.fill(left, top, left + panelWidth, top + panelHeight, 0xF20D1720);
        context.drawBorder(left, top, panelWidth, panelHeight, 0xFF526B78);
        context.fill(left + 1, top + 1, left + panelWidth - 1, top + 3, 0xFFE0B96C);
        context.fill(left + 12, top + 64, left + panelWidth - 12, top + 65, 0x665B7480);

        context.drawTextWithShadow(this.textRenderer, Text.literal("EconGrowth"),
                left + 24, top + 22, 0xF0F5F7);
        context.drawTextWithShadow(this.textRenderer, Text.literal("2.0"),
                left + 174, top + 22, 0xE7C879);
        context.drawTextWithShadow(this.textRenderer, Text.literal("Развивай экономику. Строй будущее."),
                left + 24, top + 42, 0xB8C8D1);

        if (section == Section.HOME) {
            drawHome(context, left, top, panelWidth);
        } else {
            drawSection(context, left, top, panelWidth, mouseX, mouseY);
        }

        context.drawTextWithShadow(this.textRenderer,
                Text.literal("ECONGROWTH 2.0  •  build " + BUILD_TAG),
                left + 24, top + panelHeight - 10, 0xFF879AA6);

        super.render(context, mouseX, mouseY, delta);
        drawActionNotice(context);
    }

    /** Displays the latest server-confirmed bank, market, or enterprise result above the screen. */
    private void drawActionNotice(DrawContext context) {
        String message = BankClientState.message();
        if (message == null || message.isBlank()
                || message.equals("Баланс обновлён.")
                || message.equals("Подключение к банковскому счёту…")) {
            return;
        }
        int noticeWidth = Math.min(this.width - 24, 440);
        int noticeX = (this.width - noticeWidth) / 2;
        String visible = this.textRenderer.trimToWidth(message, noticeWidth - 24);
        int noticeY = 8;
        context.fill(noticeX, noticeY, noticeX + noticeWidth, noticeY + 28, 0xF21A2A35);
        context.drawBorder(noticeX, noticeY, noticeWidth, 28, 0xFFE0B96C);
        context.drawTextWithShadow(this.textRenderer, Text.literal(visible),
                noticeX + 12, noticeY + 10, 0xFFF0F5F7);
    }

    private void drawHome(DrawContext context, int left, int top, int width) {
        if (panelHeight() < 300) {
            drawWinterTownBanner(context, left + 18, top + 66, width - 36, 48);
            context.drawTextWithShadow(this.textRenderer,
                    Text.literal("БАЛАНС  " + formatMoney(BankClientState.balance())),
                    left + 24, top + 120, 0xFFE7C879);
            String goal = EnterpriseClientState.ownedEnterpriseCount() == 0
                    ? "ЦЕЛЬ: Продай ресурсы и накопи 120 монет."
                    : "ЦЕЛЬ: Пополни склад и запусти производство.";
            context.drawTextWithShadow(this.textRenderer,
                    Text.literal(this.textRenderer.trimToWidth(goal, width - 48)),
                    left + 24, top + 136, 0xFFB8C8D1);
            return;
        }
        drawWinterTownBanner(context, left + 18, top + 66, width - 36, 68);
        int cardY = top + 146;
        int cardWidth = (width - 64) / 3;
        String[] numbers = {"01", "02", "03"};
        String[] names = {"Банк", "Рынок", "Предприятия"};
        String[] descriptions = {"Счета и переводы", "Товары и цены", "Производство и рост"};

        for (int i = 0; i < 3; i++) {
            int x = left + 16 + i * (cardWidth + 8);
            context.fill(x, cardY, x + cardWidth, cardY + 78, 0xE51A2A35);
            context.drawBorder(x, cardY, cardWidth, 78, 0xFF405966);
            context.fill(x + 1, cardY + 1, x + cardWidth - 1, cardY + 3, 0xFF6D8792);
            context.drawTextWithShadow(this.textRenderer, Text.literal(numbers[i]),
                    x + 14, cardY + 9, 0xE7C879);
            ItemStack sectionIcon = switch (i) {
                case 0 -> new ItemStack(Items.GOLD_INGOT);
                case 1 -> new ItemStack(Items.EMERALD);
                default -> new ItemStack(Items.BLAST_FURNACE);
            };
            context.drawItem(sectionIcon, x + cardWidth - 34, cardY + 7);
            context.drawTextWithShadow(this.textRenderer, Text.literal(names[i]),
                    x + 14, cardY + 34, 0xF0F5F7);
            context.drawTextWithShadow(this.textRenderer,
                    Text.literal(this.textRenderer.trimToWidth(descriptions[i], Math.max(24, cardWidth - 26))),
                    x + 14, cardY + 54, 0xB8C8D1);
        }

        context.drawTextWithShadow(this.textRenderer,
                Text.literal("БАЛАНС  " + formatMoney(BankClientState.balance())),
                left + 24, top + 238, 0xFFE7C879);
        String nextGoal;
        if (EnterpriseClientState.ownedEnterpriseCount() == 0) {
            nextGoal = BankClientState.balance() >= 12_000
                    ? "ЦЕЛЬ  Открой «Предприятия» и купи свой первый бизнес."
                    : "ЦЕЛЬ  Продай ресурсы на рынке и накопи 120 монет на первый бизнес.";
        } else {
            nextGoal = "ЦЕЛЬ  Пополни склад предприятия реальными ресурсами и запусти производство.";
        }
        context.drawTextWithShadow(this.textRenderer,
                Text.literal(this.textRenderer.trimToWidth(nextGoal, width - 48)),
                left + 24, top + 256, 0xA8BAC5);
    }

    /**
     * Small native-pixel winter town illustration for the home hero.
     * It is deliberately drawn with integer-aligned fills so it stays crisp
     * at every GUI scale and does not depend on stretched low-resolution PNGs.
     */
    private void drawWinterTownBanner(DrawContext context, int x, int y, int width, int height) {
        // Native integer-aligned voxel skyline: no external texture or scaling.
        context.fill(x, y, x + width, y + height, 0xFF101B24);
        context.fill(x, y + height - 12, x + width, y + height, 0xFF263640);
        int horizon = y + height - 16;
        int buildingWidth = Math.max(12, width / 18);
        for (int i = 0; i < 9; i++) {
            int bx = x + 12 + i * Math.max(1, (width - 24) / 9);
            int bh = 12 + (i * 7 % 25);
            context.fill(bx, horizon - bh, bx + buildingWidth, horizon, 0xFF1B2A34);
            context.fill(bx + 3, horizon - bh + 5, bx + 6, horizon - bh + 8, 0xFFE0B96C);
            context.fill(bx + 9, horizon - bh + 5, bx + 12, horizon - bh + 8, 0xFF8FA7B2);
        }
        context.fill(x, y + 2, x + width, y + 4, 0xFF526B78);
        context.drawTextWithShadow(this.textRenderer, Text.literal("ЗИМНИЙ ГОРОД • НОВЫЕ ВОЗМОЖНОСТИ"),
                x + 10, y + 7, 0xFFFFFFFF);
    }

    private void drawSection(DrawContext context, int left, int top, int width, int mouseX, int mouseY) {
        context.drawTextWithShadow(this.textRenderer, Text.literal(section.title),
                left + 24, top + 92, 0xF0F5F7);
        context.drawTextWithShadow(this.textRenderer, Text.literal(section.description),
                left + 24, top + 116, 0xB8C8D1);
        if (section == Section.BANK) {
            context.fill(left + 18, top + 122, left + width - 18, top + 150, 0xD91A2A35);
            context.drawBorder(left + 18, top + 122, width - 36, 28, 0xFF526B78);
            context.drawTextWithShadow(this.textRenderer,
                    Text.literal("Баланс: " + formatMoney(BankClientState.balance())),
                    left + 28, top + 132, 0xFFE7C879);
            context.drawTextWithShadow(this.textRenderer, Text.literal(BankClientState.message()),
                    left + 24, top + 154, 0xB8C8D1);
            if (panelHeight() >= 300) {
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal("Переводы доступны игрокам, находящимся на сервере."),
                        left + 24, top + 174, 0xA8BAC5);
            }
        } else if (section == Section.MARKET) {
            String[] lines = MarketClientState.snapshot().split("\\n");
            int lineY = top + (panelHeight() < 300 ? 92 : 152);
            java.util.List<String> metadata = new java.util.ArrayList<>();
            for (String rawLine : lines) {
                if (rawLine.isBlank() || rawLine.startsWith("Лимиты")) continue;
                boolean compactMarket = marketVisibleRows() < 7;
                if (panelHeight() >= 300 && (rawLine.startsWith("DAILY_CONTRACT") || rawLine.startsWith("MARKET_REPUTATION")
                        || (!compactMarket && (rawLine.startsWith("ТОВАРЫ И ЦЕНЫ")
                        || rawLine.startsWith("Бюджет рынка:") || rawLine.startsWith("ПРОГНОЗ РЫНКА")
                        || rawLine.startsWith("Период "))))) {
                    metadata.add(rawLine);
                }
            }
            java.util.List<String> goods = marketGoods();
            if (panelHeight() >= 300) {
                String selectedLabel = "Товар не выбран";
                for (String good : goods) {
                    if (marketItemId(good).equals(MarketClientState.selectedGoodItemId())) {
                        selectedLabel = "Выбран: " + marketDisplayLine(good).split("  ·  ", 2)[0];
                        break;
                    }
                }
                context.fill(left + 20, top + 126, left + width - 20, top + 145, 0xA91A2A35);
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal(this.textRenderer.trimToWidth(
                                "Баланс " + formatMoney(BankClientState.balance()) + "  •  " + selectedLabel,
                                width - 56)),
                        left + 27, top + 132, 0xFFE7C879);
            }
            if (marketBuyButton != null) {
                marketBuyButton.active = !goods.isEmpty()
                        && goods.stream().anyMatch(line ->
                                marketItemId(line).equals(MarketClientState.selectedGoodItemId()));
            }
            int row = 0;
            for (String rawLine : metadata) {
                if (row >= marketVisibleRows()) break;
                int y = lineY + row * 12;
                boolean contract = rawLine.startsWith("DAILY_CONTRACT");
                boolean reputation = rawLine.startsWith("MARKET_REPUTATION");
                boolean heading = rawLine.startsWith("ТОВАРЫ И ЦЕНЫ");
                context.fill(left + 20, y - 2, left + width - 20, y + 11,
                        heading ? 0xE83A4B52 : (row % 2 == 0 ? 0xA91A2A35 : 0x8F13212B));
                if (contract) {
                    String[] fields = rawLine.split("\\t");
                    String text = fields.length >= 6
                            ? "Ежедневный заказ: " + Text.translatable(fields[5]).getString()
                                + " × " + fields[2] + " · награда " + formatMoney(Long.parseLong(fields[3]))
                                + (fields[4].equals("COMPLETED") ? " · ВЫПОЛНЕНО" : " · ДОСТУПЕН")
                            : "Ежедневный заказ";
                    context.drawTextWithShadow(this.textRenderer,
                            Text.literal(this.textRenderer.trimToWidth(text, width - 56)),
                            left + 28, y, 0xFFE7C879);
                } else if (reputation) {
                    String[] fields = rawLine.split("\\t");
                    String rank = fields.length >= 6 ? switch (fields[4]) {
                        case "supplier" -> "Поставщик";
                        case "trader" -> "Торговец";
                        case "partner" -> "Партнёр рынка";
                        case "magnate" -> "Магнат";
                        case "legend" -> "Легенда рынка";
                        default -> "Новичок";
                    } : "Новичок";
                    String text = fields.length >= 6
                            ? "Репутация: " + rank + " · " + fields[1] + " очков · серия "
                                + fields[3] + " дн. · бонус +" + (Integer.parseInt(fields[5]) / 100) + "%"
                            : "Репутация рынка";
                    context.drawTextWithShadow(this.textRenderer,
                            Text.literal(this.textRenderer.trimToWidth(text, width - 56)),
                            left + 28, y, 0xFF9CC8A5);
                } else {
                    context.drawTextWithShadow(this.textRenderer,
                            Text.literal(this.textRenderer.trimToWidth(rawLine, width - 56)),
                            left + 28, y, heading ? 0xFFE7C879 : 0xFF8FD3A7);
                }
                row++;
            }
            int pageSize = Math.max(1, marketVisibleRows() - metadata.size());
            int page = MarketClientState.selectedPage(pageSize, goods.size());
            int firstGood = page * pageSize;
            for (int i = firstGood; i < Math.min(goods.size(), firstGood + pageSize)
                    && row < marketVisibleRows(); i++) {
                String rawLine = goods.get(i);
                String displayLine = marketDisplayLine(rawLine);
                String itemId = marketItemId(rawLine);
                int y = lineY + row * 12;
                boolean selected = itemId.equals(MarketClientState.selectedGoodItemId());
                context.fill(left + 20, y - 2, left + width - 20, y + 11,
                        selected ? 0xD94A5960 : (row % 2 == 0 ? 0xA91A2A35 : 0x8F13212B));
                if (selected) context.drawBorder(left + 20, y - 2, width - 40, 13, 0xFFE0B96C);
                ItemStack icon = marketIcon(rawLine);
                if (!icon.isEmpty()) context.drawItem(icon, left + 27, y - 3);
                String[] columns = displayLine.split("  ·  ", 4);
                String name = columns[0];
                String price = columns.length > 1 ? columns[1] : "";
                String demand = columns.length > 2 ? columns[2] : "";
                String stock = columns.length > 3 ? columns[3] : "";
                int priceX = left + width - 195;
                int demandX = left + width - 130;
                int stockX = left + width - 65;
                int nameWidth = Math.max(42, priceX - (left + 49) - 6);
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal(this.textRenderer.trimToWidth(name, nameWidth)),
                        left + 49, y, 0xFFE0E8EC);
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal(this.textRenderer.trimToWidth(price, 60)),
                        priceX, y, 0xFFE7C879);
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal(this.textRenderer.trimToWidth(demand, 60)),
                        demandX, y, 0xFF8FD3A7);
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal(this.textRenderer.trimToWidth(stock, 60)),
                        stockX, y, 0xFFB8C8D1);
                row++;
            }
            if (panelHeight() >= 300) {
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal((page + 1) + " / " + MarketClientState.pageCount(pageSize, goods.size())),
                        this.width / 2 - 12, top + panelHeight() - 132, 0xFFE0B96C);
            }
            if (goods.isEmpty()) {
                context.drawTextWithShadow(this.textRenderer, Text.literal("Рынок загружается…"),
                        left + 24, top + 140, 0xFFB8C8D1);
            }
        } else if (section == Section.ENTERPRISES) {
            context.fill(left + 18, top + 134, left + width - 18, top + 242, 0xC914222B);
            context.drawBorder(left + 18, top + 134, width - 36, 108, 0xFF526B78);
            String selectionLabel = EnterpriseClientState.ownedEnterpriseCount() == 0
                    ? "НЕТ ПРЕДПРИЯТИЙ"
                    : "ПРЕДПРИЯТИЕ " + EnterpriseClientState.selectedEnterpriseNumber()
                            + " / " + EnterpriseClientState.ownedEnterpriseCount();
            context.drawTextWithShadow(this.textRenderer, Text.literal(selectionLabel),
                    left + width - 180, top + 119, 0xFFE0B96C);
            String[] lines = EnterpriseClientState.selectedSnapshot().split("\n");
            int lineY = top + 145;
            int displayedLines = 0;
            for (String rawLine : lines) {
                if (rawLine.isBlank() || rawLine.startsWith("ID: ")
                        || rawLine.startsWith("WAREHOUSE_") || rawLine.startsWith("PROCUREMENT")
                        || rawLine.startsWith("INTERNAL_SUPPLY") || rawLine.startsWith("INTERNAL_SOURCE")
                        || rawLine.startsWith("INTERNAL_FALLBACK") || rawLine.startsWith("DONOR_RESERVE")
                        || rawLine.startsWith("DIRECT_SALE_TARIFF") || rawLine.startsWith("SPECIALIZATION")
                        || rawLine.startsWith("AUTO_SALE") || rawLine.startsWith("BUSINESS_SUMMARY") || rawLine.startsWith("RECIPE\t")
                        || rawLine.startsWith("Финансы за всё время:") || rawLine.startsWith("Затраты:")
                        || rawLine.startsWith("Продажи:") || rawLine.startsWith("Закупки:")
                        || rawLine.startsWith("ПОСЛЕДНИЕ ЗАКУПКИ") || rawLine.startsWith("• ")
                        || rawLine.startsWith("Прогресс цикла:") || displayedLines >= 3) continue;
                String line = this.textRenderer.trimToWidth(rawLine, width - 64);
                int color = displayedLines == 0 ? 0xFFE7C879
                        : rawLine.startsWith("Статус: работает") ? 0xFF8FD3A7
                        : rawLine.startsWith("Статус:") ? 0xFFE0B078 : 0xFFB8C8D1;
                context.drawTextWithShadow(this.textRenderer, Text.literal(line),
                        left + 25, lineY + displayedLines * 14, color);
                displayedLines++;
            }
            // Recipe inputs and outputs are shown as first-class operating information,
            // not buried in the scroll-like diagnostic snapshot.
            for (String rawLine : lines) {
                if (!rawLine.startsWith("RECIPE\t")) continue;
                String[] recipe = rawLine.split("\\t", 3);
                if (recipe.length == 3) {
                    int recipeY = lineY + displayedLines * 14;
                    context.fill(left + 22, recipeY - 2, left + width - 22, recipeY + 25, 0xD91A2A35);
                    context.drawTextWithShadow(this.textRenderer,
                            Text.literal(this.textRenderer.trimToWidth("ВХОД: " + recipe[1], width - 58)),
                            left + 27, recipeY, 0xFFB8C8D1);
                    context.drawTextWithShadow(this.textRenderer,
                            Text.literal(this.textRenderer.trimToWidth("ВЫХОД: " + recipe[2], width - 58)),
                            left + 27, recipeY + 13, 0xFF8FD3A7);
                }
                break;
            }
            int progressPercent = -1;
            for (String rawLine : lines) {
                if (!rawLine.startsWith("Прогресс цикла:")) continue;
                try {
                    progressPercent = Integer.parseInt(rawLine
                            .substring("Прогресс цикла:".length()).replace("%", "").trim());
                } catch (NumberFormatException ignored) {
                    progressPercent = -1;
                }
                break;
            }
            if (progressPercent >= 0) {
                int barX = left + 25;
                int barY = top + 215;
                int barWidth = width - 50;
                context.fill(barX, barY, barX + barWidth, barY + 5, 0xFF263640);
                context.fill(barX, barY, barX + barWidth * Math.min(100, progressPercent) / 100,
                        barY + 5, 0xFFE0B96C);
            }
            String businessSummary = null;
            for (String rawLine : lines) {
                if (rawLine.startsWith("BUSINESS_SUMMARY\t")) {
                    businessSummary = rawLine;
                    break;
                }
            }
            if (businessSummary != null) {
                String[] fields = businessSummary.split("\\t");
                if (fields.length == 5) {
                    try {
                        long cycles = Long.parseLong(fields[1]);
                        long sold = Long.parseLong(fields[3]);
                        long netUnits = Long.parseLong(fields[4]);
                        String net = String.format(java.util.Locale.ROOT, "%+.2f", netUnits / 100.0);
                        String summary = "БИЗНЕС • циклов " + cycles + " • продано " + sold
                                + " • итог " + net;
                        context.fill(left + 22, top + 222, left + width - 22, top + 239, 0xE51A2A35);
                        context.drawTextWithShadow(this.textRenderer,
                                Text.literal(this.textRenderer.trimToWidth(summary, width - 58)),
                                left + 27, top + 226, 0xFFE7C879);
                    } catch (NumberFormatException ignored) {
                        // Ignore a malformed optional statistics row from an older or invalid snapshot.
                    }
                }
            }

            // Make the business ledger visible without forcing players to inspect
            // the raw snapshot or the chat log.
            String salesLine = null;
            String efficiencyLine = null;
            String costLine = null;
            for (String rawLine : lines) {
                if (rawLine.startsWith("Продажи:")) salesLine = rawLine;
                else if (rawLine.startsWith("Эффективность:")) efficiencyLine = rawLine;
                else if (rawLine.startsWith("Затраты:")) costLine = rawLine;
            }
            int ledgerY = top + 241;
            if (salesLine != null) {
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal(this.textRenderer.trimToWidth(salesLine, width - 58)),
                        left + 27, ledgerY, 0xFF8FD3A7);
            }
            if (costLine != null) {
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal(this.textRenderer.trimToWidth(costLine, width - 58)),
                        left + 27, ledgerY + 12, 0xFFB8C8D1);
            }
            if (efficiencyLine != null) {
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal(this.textRenderer.trimToWidth(efficiencyLine, width - 58)),
                        left + 27, ledgerY + 24, 0xFFE7C879);
            }
            if (panelHeight() >= 500) {
                for (String rawLine : lines) {
                    if (!rawLine.startsWith("Рекомендация:")) continue;
                    context.drawTextWithShadow(this.textRenderer,
                            Text.literal(this.textRenderer.trimToWidth(rawLine, width - 58)),
                            left + 27, top + 278, 0xFFB8C8D1);
                    break;
                }
            }

            drawWarehouseGrid(context, lines, left + 24, top + 286, width - 48,
                    panelHeight() < 500 ? 0 : 12);
            int optionStart = enterpriseOptionStartOffset();
            context.drawTextWithShadow(this.textRenderer, Text.literal("ДОСТУПНЫ ДЛЯ ПОКУПКИ"),
                    left + 24, optionStart - 16, 0xE7C879);
            var options = EnterpriseClientState.catalog();
            int visibleOptions = enterpriseVisibleOptions();
            int catalogPage = EnterpriseClientState.selectedCatalogPage(Math.max(1, visibleOptions));
            int catalogStart = catalogPage * Math.max(1, visibleOptions);
            int optionWidth = (width - 56) / 2;
            for (int i = 0; i < visibleOptions && catalogStart + i < options.size(); i++) {
                var option = options.get(catalogStart + i);
                int column = i % 2;
                int row = i / 2;
                int x = left + 24 + column * (optionWidth + 8);
                int y = top + optionStart + row * 23;
                boolean hovered = mouseX >= x && mouseX <= x + optionWidth
                        && mouseY >= y && mouseY <= y + 20;
                context.fill(x, y, x + optionWidth, y + 20,
                        hovered ? 0xF04A5960 : 0xE51A2A35);
                context.drawBorder(x, y, optionWidth, 20,
                        hovered ? 0xFFE0B96C : 0xFF718A96);
                String label = EnterpriseClientState.displayName(option.id());
                ItemStack enterpriseIcon = option.id().endsWith(":farm")
                        ? new ItemStack(Items.WHEAT)
                        : option.id().endsWith(":sawmill") ? new ItemStack(Items.OAK_LOG)
                        : option.id().endsWith(":bakery") ? new ItemStack(Items.BREAD)
                        : ItemStack.EMPTY;
                if (!enterpriseIcon.isEmpty()) context.drawItem(enterpriseIcon, x + 5, y + 2);
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal(label + " • " + EnterpriseClientState.displayCost(option.cost())),
                        x + (enterpriseIcon.isEmpty() ? 6 : 25), y + 6, 0xF0F5F7);
            }
            if (!options.isEmpty() && visibleOptions > 0) {
                String pageLabel = (catalogPage + 1) + " / "
                        + EnterpriseClientState.catalogPageCount(visibleOptions);
                context.drawTextWithShadow(this.textRenderer, Text.literal(pageLabel),
                        left + width - 58, top + optionStart - 14, 0xFFE0B96C);
            }
            if (options.isEmpty()) {
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal("Нет доступных определений предприятий в datapack."),
                        left + 24, top + optionStart + 2, 0xA8BAC5);
            } else if (visibleOptions == 0 && panelHeight() >= 410) {
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal("Увеличьте высоту окна для покупки предприятия."),
                        left + 24, top + optionStart + 2, 0xA8BAC5);
            } else if (options.size() > visibleOptions) {
                context.drawTextWithShadow(this.textRenderer,
                        Text.literal("Переключайте страницы стрелками для остальных вариантов."),
                        left + 24, top + optionStart + 2 + Math.min(2, visibleOptions / 2) * 23 + 20,
                        0xFF879AA6);
            }
        }
    }

    private void drawWarehouseGrid(DrawContext context, String[] lines,
                                   int x, int y, int availableWidth, int maxVisibleSlots) {
        java.util.Map<Integer, ItemStack> contents = new java.util.HashMap<>();
        int slotCount = 0;
        int occupiedCount = 0;
        for (String line : lines) {
            String[] fields = line.split("\\t");
            if (fields.length == 2 && fields[0].equals("WAREHOUSE_SIZE")) {
                try {
                    slotCount = Math.max(0, Math.min(256, Integer.parseInt(fields[1])));
                } catch (NumberFormatException ignored) {
                    slotCount = 0;
                }
            } else if (fields.length == 2 && fields[0].equals("WAREHOUSE_OCCUPIED")) {
                try {
                    occupiedCount = Math.max(0, Math.min(slotCount, Integer.parseInt(fields[1])));
                } catch (NumberFormatException ignored) {
                    occupiedCount = 0;
                }
            } else if (fields.length == 4 && fields[0].equals("WAREHOUSE_SLOT")) {
                try {
                    Identifier itemId = Identifier.tryParse(fields[1]);
                    int count = Integer.parseInt(fields[2]);
                    int slot = Integer.parseInt(fields[3]);
                    if (itemId != null && count > 0 && slot >= 0 && slot < 256) {
                        var item = Registries.ITEM.get(itemId);
                        if (item != Items.AIR) {
                            contents.put(slot, new ItemStack(item, Math.min(count, 99)));
                        }
                    }
                } catch (RuntimeException ignored) {
                    // Ignore malformed presentation data; the server remains authoritative.
                }
            }
        }

        String warehouseHeading = "СКЛАД • " + occupiedCount
                + " ЗАНЯТО / " + slotCount + " СЛОТОВ • ЛКМ: РАСЧЁТ";
        context.drawTextWithShadow(this.textRenderer,
                Text.literal(this.textRenderer.trimToWidth(warehouseHeading, availableWidth)),
                x, y, 0xFFB8C8D1);
        int columns = 6;
        int cellWidth = Math.min(28, Math.max(22, (availableWidth - (columns - 1) * 4) / columns));
        int gridY = y + 13;
        int visibleSlots = Math.min(slotCount, maxVisibleSlots);
        for (int slot = 0; slot < visibleSlots; slot++) {
            int column = slot % columns;
            int row = slot / columns;
            int cellX = x + column * (cellWidth + 4);
            int cellY = gridY + row * 19;
            context.fill(cellX, cellY, cellX + cellWidth, cellY + 17, 0xA51A2A35);
            ItemStack stack = contents.get(slot);
            boolean selected = stack != null
                    && EnterpriseClientState.selectedWarehouseItemId().equals(
                            Registries.ITEM.getId(stack.getItem()).toString());
            context.drawBorder(cellX, cellY, cellWidth, 17,
                    selected ? 0xFFE0B96C
                            : contents.containsKey(slot) ? 0xFF718A96 : 0x664A606B);
            if (stack != null) {
                context.drawItem(stack, cellX + 1, cellY);
                context.drawItemInSlot(this.textRenderer, stack, cellX + 1, cellY);
            }
        }
        if (slotCount > visibleSlots) {
            context.drawTextWithShadow(this.textRenderer,
                    Text.literal("+" + (slotCount - visibleSlots) + " слотов"),
                    x + columns * (cellWidth + 4), gridY + 19, 0xFF879AA6);
        }
    }


    private java.util.List<String> marketGoods() {
        java.util.List<String> goods = new java.util.ArrayList<>();
        for (String line : MarketClientState.snapshot().split("\\n")) {
            if (!marketItemId(line).isEmpty()) goods.add(line);
        }
        String query = marketSearchField == null ? "" : marketSearchField.getText().trim()
                .toLowerCase(java.util.Locale.ROOT);
        if (!query.isEmpty()) {
            goods.removeIf(line -> !marketDisplayLine(line).toLowerCase(java.util.Locale.ROOT).contains(query)
                    && !marketItemId(line).toLowerCase(java.util.Locale.ROOT).contains(query));
        }
        java.util.Comparator<String> byName = java.util.Comparator.comparing(
                line -> marketDisplayLine(line).split("  ·  ", 2)[0],
                java.text.Collator.getInstance(new java.util.Locale("ru", "RU")));
        java.util.Comparator<String> byPrice = java.util.Comparator.comparingLong(
                line -> marketNumber(marketDisplayLine(line), 1));
        java.util.Comparator<String> byDemand = java.util.Comparator.comparingLong(
                (String line) -> marketNumber(marketDisplayLine(line), 2)).reversed();
        java.util.Comparator<String> order = switch (MarketClientState.sortMode()) {
            case 1 -> byPrice.thenComparing(byName);
            case 2 -> byDemand.thenComparing(byName);
            default -> byName;
        };
        goods.sort(order);
        boolean selectionVisible = goods.stream()
                .anyMatch(line -> marketItemId(line).equals(MarketClientState.selectedGoodItemId()));
        if (!selectionVisible && !goods.isEmpty()) {
            MarketClientState.selectGoodItemId(marketItemId(goods.get(0)));
        }
        return goods;
    }

    private static long marketNumber(String displayLine, int column) {
        String[] fields = displayLine.split("  ·  ", 4);
        if (fields.length <= column) return 0L;
        java.util.regex.Matcher matcher = java.util.regex.Pattern.compile("[0-9]+(?:[.,][0-9]+)?")
                .matcher(fields[column]);
        if (!matcher.find()) return 0L;
        try {
            java.math.BigDecimal value = new java.math.BigDecimal(matcher.group().replace(',', '.'));
            return column == 1 ? value.movePointRight(2).longValue() : value.longValue();
        } catch (NumberFormatException ignored) {
            return 0L;
        }
    }

    private static String marketItemId(String line) {
        String[] fields = line.split("\\t", -1);
        return fields.length >= 3 && fields[2].startsWith("minecraft:") ? fields[2] : "";
    }

    private static String marketDisplayLine(String line) {
        int metadata = line.indexOf('\t');
        return metadata < 0 ? line : line.substring(0, metadata);
    }

    private static ItemStack marketIcon(String line) {
        String itemId = marketItemId(line);
        Identifier identifier = Identifier.tryParse(itemId);
        if (identifier == null) return ItemStack.EMPTY;
        var item = Registries.ITEM.getOrEmpty(identifier).orElse(null);
        return item == null || item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        // Give real widgets first refusal. Custom market/warehouse/catalog hit tests
        // must never steal a click from an overlapping button or text field.
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0 && section == Section.MARKET) {
            int left = (this.width - panelWidth()) / 2;
            int top = (this.height - panelHeight()) / 2;
            int lineY = top + (panelHeight() < 300 ? 92 : 140);
            java.util.List<String> metadata = new java.util.ArrayList<>();
            for (String rawLine : MarketClientState.snapshot().split("\\n")) {
                if (rawLine.isBlank() || rawLine.startsWith("Лимиты")) continue;
                boolean compactMarket = marketVisibleRows() < 7;
                if (panelHeight() >= 300 && (rawLine.startsWith("DAILY_CONTRACT") || rawLine.startsWith("MARKET_REPUTATION")
                        || (!compactMarket && (rawLine.startsWith("ТОВАРЫ И ЦЕНЫ")
                        || rawLine.startsWith("Бюджет рынка:") || rawLine.startsWith("ПРОГНОЗ РЫНКА")
                        || rawLine.startsWith("Период "))))) {
                    metadata.add(rawLine);
                }
            }
            java.util.List<String> goods = marketGoods();
            int row = metadata.size();
            int pageSize = Math.max(1, marketVisibleRows() - metadata.size());
            int firstGood = MarketClientState.selectedPage(pageSize, goods.size()) * pageSize;
            for (int i = firstGood; i < Math.min(goods.size(), firstGood + pageSize)
                    && row < marketVisibleRows(); i++) {
                String itemId = marketItemId(goods.get(i));
                int y = lineY + row * 12;
                if (mouseX >= left + 20 && mouseX <= left + panelWidth() - 20
                        && mouseY >= y - 2 && mouseY <= y + 11) {
                    MarketClientState.selectGoodItemId(itemId);
                    return true;
                }
                row++;
            }
        }
        if (button == 0 && section == Section.ENTERPRISES
                && this.client != null && this.client.getNetworkHandler() != null) {
            int panelWidth = panelWidth();
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight()) / 2;
            int optionWidth = (panelWidth - 56) / 2;
            var options = EnterpriseClientState.catalog();
            int visibleOptions = enterpriseVisibleOptions();
            int catalogPage = EnterpriseClientState.selectedCatalogPage(Math.max(1, visibleOptions));
            int catalogStart = catalogPage * Math.max(1, visibleOptions);
            for (int i = 0; i < visibleOptions && catalogStart + i < options.size(); i++) {
                int column = i % 2;
                int row = i / 2;
                int x = left + 24 + column * (optionWidth + 8);
                int y = top + enterpriseOptionStartOffset() + row * 23;
                if (mouseX >= x && mouseX <= x + optionWidth
                        && mouseY >= y && mouseY <= y + 20) {
                    ClientPlayNetworking.send(new EnterprisePayloads.PurchaseRequest(
                            options.get(catalogStart + i).id()));
                    return true;
                }
            }
        }
        if (button == 0 && section == Section.ENTERPRISES
                && this.client != null && this.client.getNetworkHandler() != null) {
            int panelWidth = panelWidth();
            int left = (this.width - panelWidth) / 2;
            int top = (this.height - panelHeight()) / 2;
            int maxVisibleSlots = panelHeight() < 500 ? 0 : 12;
            int columns = 6;
            int availableWidth = panelWidth - 48;
            int cellWidth = Math.min(28, Math.max(22, (availableWidth - (columns - 1) * 4) / columns));
            int gridX = left + 24;
            int gridY = top + 286 + 13;
            for (String line : EnterpriseClientState.selectedSnapshot().split("\\n")) {
                String[] fields = line.split("\\t");
                if (fields.length != 4 || !fields[0].equals("WAREHOUSE_SLOT")) continue;
                try {
                    int slot = Integer.parseInt(fields[3]);
                    if (slot < 0 || slot >= maxVisibleSlots || slot >= 12) continue;
                    int cellX = gridX + (slot % columns) * (cellWidth + 4);
                    int cellY = gridY + (slot / columns) * 19;
                    if (mouseX < cellX || mouseX > cellX + cellWidth
                            || mouseY < cellY || mouseY > cellY + 17) continue;
                    var enterpriseId = EnterpriseClientState.firstEnterpriseId();
                    if (enterpriseId.isEmpty()) return true;
                    String itemId = fields[1];
                    EnterpriseClientState.selectWarehouseItemId(itemId);
                    int quantity = 1;
                    try {
                        quantity = Integer.parseInt(enterpriseQuantityField == null
                                ? "1" : enterpriseQuantityField.getText().trim());
                    } catch (NumberFormatException ignored) {
                        quantity = 0;
                    }
                    if (quantity > 0 && quantity <= 1_000_000) {
                        ClientPlayNetworking.send(new EnterprisePayloads.WarehouseSalePreviewRequest(
                                enterpriseId.get().toString(), itemId, quantity));
                    }
                    return true;
                } catch (NumberFormatException ignored) {
                    // Ignore malformed server presentation rows.
                }
            }
        }
        return false;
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
