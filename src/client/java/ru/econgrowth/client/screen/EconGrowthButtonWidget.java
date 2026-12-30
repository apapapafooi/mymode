package ru.econgrowth.client.screen;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** A compact, dark brass-accented button matching the EconGrowth panel. */
final class EconGrowthButtonWidget extends ButtonWidget {
    EconGrowthButtonWidget(int x, int y, int width, int height, Text message, PressAction onPress) {
        super(x, y, width, height, message, onPress, DEFAULT_NARRATION_SUPPLIER);
    }

    @Override
    protected void renderWidget(DrawContext context, int mouseX, int mouseY, float delta) {
        boolean hover = this.hovered;
        int fill = !this.active ? 0xFF202B32 : hover ? 0xFF344650 : 0xFF263640;
        int border = !this.active ? 0xFF46545B : hover ? 0xFFE7C879 : 0xFF718A96;
        int textColor = !this.active ? 0xFF89969C : hover ? 0xFFFFE6A3 : 0xFFE7EDF0;

        context.fill(getX(), getY(), getX() + width, getY() + height, 0xFF0A1117);
        context.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, fill);
        context.fill(getX() + 2, getY() + 2, getX() + width - 2, getY() + 4,
                hover ? 0xFFE7C879 : 0xFF607985);
        context.drawBorder(getX(), getY(), width, height, border);
        context.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, getMessage(),
                getX() + width / 2, getY() + (height - 8) / 2, textColor);
    }
}
