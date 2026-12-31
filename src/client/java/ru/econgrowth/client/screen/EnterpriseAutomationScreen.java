package ru.econgrowth.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import ru.econgrowth.client.EnterpriseClientState;
import ru.econgrowth.network.EnterprisePayloads;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Dedicated automation workspace. Separating advanced settings from the
 * enterprise overview keeps every control reachable at small GUI scales.
 */
final class EnterpriseAutomationScreen extends Screen {
    private TextFieldWidget budgetField;
    private TextFieldWidget reserveField;
    private TextFieldWidget saleLimitField;

    EnterpriseAutomationScreen() {
        super(Text.literal("EconGrowth • Автоматизация"));
    }

    @Override
    protected void init() {
        if (client == null || client.getNetworkHandler() == null) return;
        ClientPlayNetworking.send(new EnterprisePayloads.RequestSnapshot());

        int panelWidth = Math.min(520, width - 24);
        int left = (width - panelWidth) / 2 + 12;
        int panelHeight = Math.min(250, height - 16);
        int panelTop = (height - panelHeight) / 2;
        int top = panelTop + 48;
        int available = panelWidth - 24;
        int half = Math.max(72, (available - 6) / 2);

        var procurement = EnterpriseClientState.selectedProcurement();
        addDrawableChild(button(procurement.enabled() ? "Автоснабжение: ВКЛ" : "Автоснабжение: ВЫКЛ",
                left, top, half, 20, b -> sendProcurement(!procurement.enabled(), procurement.targetCycles())));
        addDrawableChild(button("Циклы: " + procurement.targetCycles() + "  +",
                left + half + 6, top, half, 20,
                b -> sendProcurement(procurement.enabled(), procurement.targetCycles() % 4 + 1)));

        budgetField = new TextFieldWidget(textRenderer, left, top + 25, half, 20, Text.literal("Лимит закупки"));
        budgetField.setMaxLength(12);
        budgetField.setText(String.format(Locale.ROOT, "%.2f", procurement.maximumSpendUnits() / 100.0));
        budgetField.setPlaceholder(Text.literal("Монеты за цикл"));
        addDrawableChild(budgetField);
        addDrawableChild(button("Сохранить лимит", left + half + 6, top + 25, half, 20,
                b -> sendProcurement(procurement.enabled(), procurement.targetCycles())));

        addDrawableChild(button(EnterpriseClientState.selectedInternalSupplyEnabled()
                        ? "Внутренние поставки: ВКЛ" : "Внутренние поставки: ВЫКЛ",
                left, top + 50, available, 20,
                b -> sendRoute(!EnterpriseClientState.selectedInternalSupplyEnabled(),
                        EnterpriseClientState.selectedFallbackSourcesEnabled(),
                        EnterpriseClientState.nextPreferredSourceChoice())));

        addDrawableChild(button(EnterpriseClientState.selectedPreferredSourceLabel(),
                left, top + 75, available, 20,
                b -> sendRoute(EnterpriseClientState.selectedInternalSupplyEnabled(),
                        EnterpriseClientState.selectedFallbackSourcesEnabled(),
                        EnterpriseClientState.nextPreferredSourceChoice())));

        addDrawableChild(button(EnterpriseClientState.selectedFallbackSourcesEnabled()
                        ? "Резервные склады: ВКЛ" : "Только приоритетный склад",
                left, top + 100, available, 20,
                b -> sendRoute(EnterpriseClientState.selectedInternalSupplyEnabled(),
                        !EnterpriseClientState.selectedFallbackSourcesEnabled(),
                        EnterpriseClientState.selectedPreferredSourceId().map(UUID::toString).orElse(""))));

        var autoSale = EnterpriseClientState.selectedAutoSale();
        addDrawableChild(button(autoSale.enabled() ? "Автопродажа: ВКЛ" : "Автопродажа: ВЫКЛ",
                left, top + 125, available, 20,
                b -> sendAutoSale(!autoSale.enabled())));

        int third = Math.max(64, (available - 12) / 3);
        reserveField = new TextFieldWidget(textRenderer, left, top + 150, third, 20, Text.literal("Резерв"));
        reserveField.setMaxLength(7);
        reserveField.setText(Integer.toString(autoSale.reservePerGood()));
        reserveField.setPlaceholder(Text.literal("Резерв"));
        addDrawableChild(reserveField);
        saleLimitField = new TextFieldWidget(textRenderer, left + third + 6, top + 150,
                third, 20, Text.literal("Лимит"));
        saleLimitField.setMaxLength(7);
        saleLimitField.setText(Integer.toString(autoSale.maximumItemsPerCycle()));
        saleLimitField.setPlaceholder(Text.literal("Лимит"));
        addDrawableChild(saleLimitField);
        addDrawableChild(button("Сохранить", left + (third + 6) * 2, top + 150, third, 20,
                b -> sendAutoSale(autoSale.enabled())));

        var tariff = EnterpriseClientState.selectedSaleTariff();
        int halfControl = Math.max(72, (available - 6) / 2);
        addDrawableChild(button("Тариф: " + tariff.displayName() + " • " + tariff.feeBasisPoints() / 100.0 + "%",
                left, top + 175, halfControl, 20,
                b -> sendTariff(nextTariffId(tariff.id()))));

        addDrawableChild(button("Специализация: " +
                        EnterpriseClientState.specializationLabel(EnterpriseClientState.selectedSpecializationId()),
                left + halfControl + 6, top + 175, halfControl, 20,
                b -> sendSpecialization(EnterpriseClientState.nextSpecializationId())));

        addDrawableChild(button("← Назад",
                width / 2 - 52, panelTop + 8, 104, 20,
                b -> client.setScreen(EconGrowthScreen.enterprisesScreen())));
    }

    private ButtonWidget button(String label, int x, int y, int w, int h, ButtonWidget.PressAction action) {
        return ButtonWidget.builder(Text.literal(label), action).dimensions(x, y, w, h).build();
    }

    private Optional<UUID> selectedId() {
        return EnterpriseClientState.firstEnterpriseId();
    }

    private void sendProcurement(boolean enabled, int cycles) {
        long budget;
        try {
            budget = new BigDecimal(budgetField.getText().trim().replace(',', '.'))
                    .movePointRight(2).longValueExact();
        } catch (RuntimeException exception) {
            notice("Укажи лимит закупки с точностью до двух знаков.");
            return;
        }
        if (budget < 0 || budget > 1_000_000_000L) {
            notice("Лимит должен быть от 0 до 10000000.00 монет.");
            return;
        }
        var settings = EnterpriseClientState.selectedProcurement();
        send(new EnterprisePayloads.ProcurementSettingsRequest(id(), enabled,
                EnterpriseClientState.selectedInternalSupplyEnabled(),
                EnterpriseClientState.selectedPreferredSourceId().map(UUID::toString).orElse(""),
                EnterpriseClientState.selectedFallbackSourcesEnabled(),
                EnterpriseClientState.selectedDonorReserveCycles(), budget, cycles));
    }

    private void sendRoute(boolean internal, boolean fallback, String preferred) {
        var settings = EnterpriseClientState.selectedProcurement();
        send(new EnterprisePayloads.ProcurementSettingsRequest(id(), settings.enabled(), internal,
                preferred, fallback, EnterpriseClientState.selectedDonorReserveCycles(),
                settings.maximumSpendUnits(), settings.targetCycles()));
    }

    private void sendAutoSale(boolean enabled) {
        try {
            int reserve = Integer.parseInt(reserveField.getText().trim());
            int limit = Integer.parseInt(saleLimitField.getText().trim());
            if (reserve < 0 || reserve > 1_000_000 || limit < 1 || limit > 1_000_000) {
                notice("Резерв и лимит должны быть в допустимом диапазоне.");
                return;
            }
            send(new EnterprisePayloads.AutoSaleSettingsRequest(id(), enabled, reserve, limit));
        } catch (NumberFormatException exception) {
            notice("Резерв и лимит должны быть целыми числами.");
        }
    }

    private void sendTariff(String tariffId) {
        send(new EnterprisePayloads.SaleTariffRequest(id(), tariffId));
    }

    private void sendSpecialization(String specializationId) {
        send(new EnterprisePayloads.SpecializationRequest(id(), specializationId));
    }

    private String id() {
        return selectedId().map(UUID::toString).orElse("");
    }

    private void send(net.minecraft.network.packet.CustomPayload payload) {
        if (id().isBlank()) {
            notice("Сначала приобрети предприятие.");
            return;
        }
        if (client != null && client.getNetworkHandler() != null) {
            ClientPlayNetworking.send(payload);
        }
    }

    private void notice(String message) {
        if (client != null && client.player != null) {
            client.player.sendMessage(Text.literal(message), false);
        }
    }

    private static String nextTariffId(String current) {
        String[] ids = {"economy", "standard", "premium"};
        for (int i = 0; i < ids.length; i++) {
            if (ids[i].equals(current)) return ids[(i + 1) % ids.length];
        }
        return ids[0];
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
        int panelHeight = Math.min(286, height - 12);
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        context.fill(left, top, left + panelWidth, top + panelHeight, 0xF20D1720);
        context.drawBorder(left, top, panelWidth, panelHeight, 0xFFE0B96C);
        context.drawTextWithShadow(textRenderer, Text.literal("АВТОМАТИЗАЦИЯ ПРЕДПРИЯТИЯ"),
                left + 14, top + 14, 0xFFE7C879);
        context.drawTextWithShadow(textRenderer, Text.literal("Настройки сохраняются сервером и действуют в следующих циклах."),
                left + 14, top + 31, 0xFFB8C8D1);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
