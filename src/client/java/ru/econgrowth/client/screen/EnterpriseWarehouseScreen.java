package ru.econgrowth.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import ru.econgrowth.client.EnterpriseClientState;
import ru.econgrowth.network.EnterprisePayloads;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Searchable, paginated warehouse browser. The server snapshot remains the
 * source of truth; this screen only filters and presents the received slots.
 */
final class EnterpriseWarehouseScreen extends Screen {
    private static final int COLUMNS = 6;
    private static final int SLOT_LIMIT = 256;

    private TextFieldWidget searchField;
    private TextFieldWidget quantityField;
    private int page;

    EnterpriseWarehouseScreen() {
        super(Text.literal("EconGrowth • Склад предприятия"));
    }

    @Override
    protected void init() {
        if (client == null || client.getNetworkHandler() == null) return;
        ClientPlayNetworking.send(new EnterprisePayloads.RequestSnapshot());

        int panelWidth = Math.min(620, width - 20);
        int panelLeft = (width - panelWidth) / 2;
        int panelTop = (height - Math.min(height - 12, 520)) / 2;
        int panelHeight = Math.min(height - 12, 520);
        int innerLeft = panelLeft + 12;
        int innerWidth = panelWidth - 24;

        addDrawableChild(button("← Предприятия", panelLeft + 10, panelTop + 8, 112, 20,
                b -> client.setScreen(EconGrowthScreen.enterprisesScreen())));
        addDrawableChild(button("Следующее предприятие  ›",
                panelLeft + panelWidth - 174, panelTop + 8, 164, 20,
                b -> selectNextEnterprise()));

        int quantityWidth = Math.min(72, Math.max(54, innerWidth / 6));
        searchField = new TextFieldWidget(textRenderer, innerLeft, panelTop + 38,
                innerWidth - quantityWidth - 8, 20, Text.literal("Поиск склада"));
        searchField.setMaxLength(48);
        searchField.setPlaceholder(Text.literal("Поиск предмета или ID…"));
        searchField.setChangedListener(value -> page = 0);
        addDrawableChild(searchField);

        quantityField = new TextFieldWidget(textRenderer,
                innerLeft + innerWidth - quantityWidth, panelTop + 38,
                quantityWidth, 20, Text.literal("Количество"));
        quantityField.setMaxLength(7);
        quantityField.setText("1");
        addDrawableChild(quantityField);

        int bottomY = panelTop + panelHeight - 24;
        int buttonGap = 5;
        int actionWidth = (innerWidth - buttonGap * 3) / 4;
        int pagerWidth = Math.min(56, (innerWidth - buttonGap * 2) / 4);
        int destinationWidth = innerWidth - pagerWidth * 2 - buttonGap * 2;
        addDrawableChild(button("‹", innerLeft, bottomY - 48, pagerWidth, 20,
                b -> page = Math.max(0, page - 1)));
        addDrawableChild(button("›", innerLeft + pagerWidth + buttonGap, bottomY - 48,
                pagerWidth, 20, b -> page = Math.min(pageCount() - 1, page + 1)));
        addDrawableChild(button(destinationLabel(), innerLeft + (pagerWidth + buttonGap) * 2,
                bottomY - 48, destinationWidth, 20,
                b -> {
                    EnterpriseClientState.cycleLogisticsDestination();
                    b.setMessage(Text.literal(destinationLabel()));
                }));
        addDrawableChild(button("Забрать", innerLeft, bottomY - 24, actionWidth, 20,
                b -> withdrawSelected()));
        addDrawableChild(button("Продать", innerLeft + actionWidth + buttonGap,
                bottomY - 24, actionWidth, 20, b -> sellSelected()));
        addDrawableChild(button("Положить", innerLeft + (actionWidth + buttonGap) * 2,
                bottomY - 24, actionWidth, 20, b -> depositHeld()));
        addDrawableChild(button("Перенести", innerLeft + (actionWidth + buttonGap) * 3,
                bottomY - 24, actionWidth, 20, b -> transferSelected()));
    }

    private ButtonWidget button(String label, int x, int y, int w, int h,
                                ButtonWidget.PressAction action) {
        return ButtonWidget.builder(Text.literal(label), action).dimensions(x, y, w, h).build();
    }

    private Optional<UUID> selectedEnterprise() {
        return EnterpriseClientState.firstEnterpriseId();
    }

    private int panelHeight() {
        return Math.min(height - 12, 520);
    }

    private int panelWidth() {
        return Math.min(620, width - 20);
    }

    private int rowsPerPage() {
        return Math.max(1, Math.min(6, (panelHeight() - 164) / 30));
    }

    private int pageSize() {
        return rowsPerPage() * COLUMNS;
    }

    private int pageCount() {
        return Math.max(1, (visibleSlots().size() + pageSize() - 1) / pageSize());
    }

    private List<WarehouseSlot> allSlots() {
        int size = 0;
        List<WarehouseSlot> slots = new ArrayList<>();
        for (String line : EnterpriseClientState.selectedSnapshot().split("\\n")) {
            String[] fields = line.split("\\t", -1);
            if (fields.length == 2 && fields[0].equals("WAREHOUSE_SIZE")) {
                try {
                    size = Math.max(0, Math.min(SLOT_LIMIT, Integer.parseInt(fields[1])));
                } catch (NumberFormatException ignored) {
                    size = 0;
                }
            } else if (fields.length == 4 && fields[0].equals("WAREHOUSE_SLOT")) {
                try {
                    Identifier id = Identifier.tryParse(fields[1]);
                    int count = Integer.parseInt(fields[2]);
                    int index = Integer.parseInt(fields[3]);
                    if (id != null && count > 0 && index >= 0 && index < SLOT_LIMIT) {
                        var item = Registries.ITEM.get(id);
                        if (item != Items.AIR) slots.add(new WarehouseSlot(index, id.toString(),
                                count, new ItemStack(item, Math.min(99, count))));
                    }
                } catch (RuntimeException ignored) {
                    // Ignore malformed presentation data; the server validates every action.
                }
            }
        }
        slots.sort(Comparator.comparingInt(WarehouseSlot::index));
        if (size == 0) return List.of();
        return slots;
    }

    private List<WarehouseSlot> visibleSlots() {
        List<WarehouseSlot> slots = allSlots();
        String query = searchField == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        if (!query.isEmpty()) {
            slots.removeIf(slot -> {
                String name = slot.stack().getName().getString().toLowerCase(Locale.ROOT);
                return !name.contains(query) && !slot.itemId().toLowerCase(Locale.ROOT).contains(query);
            });
        }
        return slots;
    }

    private WarehouseSlot selectedSlot() {
        String selected = EnterpriseClientState.selectedWarehouseItemId();
        if (selected.isBlank()) return null;
        return visibleSlots().stream().filter(slot -> slot.itemId().equals(selected))
                .findFirst().orElse(null);
    }

    private int requestedQuantity(int fallback) {
        try {
            int value = Integer.parseInt(quantityField == null ? "" : quantityField.getText().trim());
            return value > 0 && value <= 1_000_000 ? value : -1;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }

    private void notice(String message) {
        if (client != null && client.player != null) client.player.sendMessage(Text.literal(message), false);
    }

    private void selectNextEnterprise() {
        EnterpriseClientState.nextEnterprise();
        EnterpriseClientState.selectWarehouseItemId("");
        selectedEnterprise().ifPresent(id -> ClientPlayNetworking.send(
                new EnterprisePayloads.SelectedSnapshotRequest(id.toString())));
        page = 0;
    }

    private void withdrawSelected() {
        WarehouseSlot slot = selectedSlot();
        if (slot == null) { notice("Выбери предмет на складе."); return; }
        int quantity = requestedQuantity(1);
        if (quantity < 1) { notice("Укажи количество от 1 до 1000000."); return; }
        send(new EnterprisePayloads.WarehouseTransferRequest(id(), slot.itemId(), quantity, false));
    }

    private void sellSelected() {
        WarehouseSlot slot = selectedSlot();
        if (slot == null) { notice("Выбери предмет на складе."); return; }
        int quantity = requestedQuantity(1);
        if (quantity < 1) { notice("Укажи количество от 1 до 1000000."); return; }
        send(new EnterprisePayloads.WarehouseSaleRequest(id(), slot.itemId(), quantity));
    }

    private void depositHeld() {
        if (client == null || client.player == null) return;
        ItemStack held = client.player.getMainHandStack();
        if (held.isEmpty()) { notice("Возьми предмет в основную руку."); return; }
        int quantity = requestedQuantity(1);
        if (quantity < 1) { notice("Укажи количество от 1 до 1000000."); return; }
        String itemId = Registries.ITEM.getId(held.getItem()).toString();
        send(new EnterprisePayloads.WarehouseTransferRequest(id(), itemId, quantity, true));
    }

    private String destinationLabel() {
        int number = EnterpriseClientState.logisticsDestinationNumber();
        return number == 0 ? "Кому: нет" : "Получатель: " + number;
    }

    private void transferSelected() {
        WarehouseSlot slot = selectedSlot();
        if (slot == null) { notice("Выбери предмет на складе."); return; }
        Optional<UUID> destination = EnterpriseClientState.logisticsDestinationId();
        if (destination.isEmpty()) { notice("Для логистики нужны минимум два предприятия."); return; }
        int quantity = requestedQuantity(1);
        if (quantity < 1) { notice("Укажи количество от 1 до 1000000."); return; }
        send(new EnterprisePayloads.InterEnterpriseTransferRequest(
                id(), destination.get().toString(), slot.itemId(), quantity));
    }

    private String id() {
        return selectedEnterprise().map(UUID::toString).orElse("");
    }

    private void send(net.minecraft.network.packet.CustomPayload payload) {
        if (id().isBlank()) { notice("Сначала приобрети предприятие."); return; }
        if (client != null && client.getNetworkHandler() != null) ClientPlayNetworking.send(payload);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) return true;
        if (button != 0) return false;

        int panelLeft = (width - panelWidth()) / 2;
        int panelTop = (height - panelHeight()) / 2;
        int innerLeft = panelLeft + 12;
        int gridTop = panelTop + 68;
        int innerWidth = panelWidth() - 24;
        int cellWidth = (innerWidth - (COLUMNS - 1) * 4) / COLUMNS;
        List<WarehouseSlot> slots = visibleSlots();
        int start = page * pageSize();
        int count = Math.min(pageSize(), Math.max(0, slots.size() - start));
        for (int i = 0; i < count; i++) {
            int column = i % COLUMNS;
            int row = i / COLUMNS;
            int x = innerLeft + column * (cellWidth + 4);
            int y = gridTop + row * 30;
            if (mouseX >= x && mouseX <= x + cellWidth && mouseY >= y && mouseY <= y + 26) {
                EnterpriseClientState.selectWarehouseItemId(slots.get(start + i).itemId());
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
        int panelWidth = panelWidth();
        int panelHeight = panelHeight();
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        context.fill(left, top, left + panelWidth, top + panelHeight, 0xF20D1720);
        context.drawBorder(left, top, panelWidth, panelHeight, 0xFFE0B96C);
        context.drawTextWithShadow(textRenderer, Text.literal("СКЛАД ПРЕДПРИЯТИЯ"),
                left + 14, top + 14, 0xFFE7C879);

        List<WarehouseSlot> slots = visibleSlots();
        int occupied = allSlots().size();
        page = Math.max(0, Math.min(pageCount() - 1, page));
        int start = page * pageSize();
        int end = Math.min(slots.size(), start + pageSize());
        int innerLeft = left + 12;
        int innerWidth = panelWidth - 24;
        int cellWidth = (innerWidth - (COLUMNS - 1) * 4) / COLUMNS;
        int gridTop = top + 68;
        String selected = EnterpriseClientState.selectedWarehouseItemId();

        for (int i = start; i < end; i++) {
            WarehouseSlot slot = slots.get(i);
            int local = i - start;
            int x = innerLeft + (local % COLUMNS) * (cellWidth + 4);
            int y = gridTop + (local / COLUMNS) * 30;
            boolean hovered = mouseX >= x && mouseX <= x + cellWidth
                    && mouseY >= y && mouseY <= y + 30;
            boolean active = slot.itemId().equals(selected);
            context.fill(x, y, x + cellWidth, y + 26,
                    active ? 0xE54A5960 : hovered ? 0xD9334650 : 0xA51A2A35);
            context.drawBorder(x, y, cellWidth, 26, active ? 0xFFE0B96C : 0xFF526B78);
            context.drawItem(slot.stack(), x + 4, y + 3);
            context.drawItemInSlot(textRenderer, slot.stack(), x + 4, y + 3);
            String name = textRenderer.trimToWidth(slot.stack().getName().getString(),
                    Math.max(20, cellWidth - 30));
            context.drawTextWithShadow(textRenderer, Text.literal(name), x + 27, y + 5, 0xFFF0F5F7);
            context.drawTextWithShadow(textRenderer, Text.literal("x" + slot.count()),
                    x + 27, y + 20, 0xFFE7C879);
        }

        String selectedLabel = selected.isBlank() ? "ничего не выбрано" : selected;
        context.drawTextWithShadow(textRenderer,
                Text.literal(textRenderer.trimToWidth("Занято: " + occupied
                        + " • Найдено: " + slots.size() + " • Выбрано: " + selectedLabel,
                        panelWidth - 30)),
                left + 14, top + 29, 0xFFB8C8D1);
        context.drawTextWithShadow(textRenderer,
                Text.literal("Страница " + (page + 1) + " / " + pageCount()
                        + " • Выбери предмет, укажи количество и действие"),
                left + 14, top + panelHeight - 43, 0xFFB8C8D1);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private record WarehouseSlot(int index, String itemId, int count, ItemStack stack) {}
}
