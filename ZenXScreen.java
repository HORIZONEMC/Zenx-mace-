package dev.zenx.gui;

import dev.zenx.ZenXConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** Black / purple settings menu. Opens with V, /zenx open, or the ZenX button on the pause/inventory screen. */
public class ZenXScreen extends Screen {
    private static final int PURPLE = 0xFFB44CFF;
    private static final int DEEP_PURPLE = 0xFF7A2BD6;
    private static final int DIM = 0xFF3B2B57;
    private static final int PANEL = 0xF2090410;

    private record Frame(ClickableWidget widget, BooleanSupplier highlight) {
    }

    private final Screen parent;
    private final List<Frame> frames = new ArrayList<>();
    private int panelX;
    private int panelY;
    private int panelW;
    private int panelH;

    public ZenXScreen(Screen parent) {
        super(Text.literal("ZenX"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        frames.clear();
        ZenXConfig c = ZenXConfig.get();

        int rows = 7;
        int header = 26;
        int footer = 14;
        int rowH = this.height < 250 ? 23 : 27;
        rowH = Math.max(21, Math.min(rowH, (this.height - header - footer - 6) / rows));
        int btnH = Math.min(20, rowH - 3);

        panelW = Math.min(230, this.width - 16);
        panelH = header + rows * rowH + footer;
        panelX = (this.width - panelW) / 2;
        panelY = Math.max(2, (this.height - panelH) / 2);
        int x = panelX + 12;
        int w = panelW - 24;
        int y = panelY + header;

        toggle(x, y, w, btnH, "Pearl Catch", () -> c.pearlCatch, v -> c.pearlCatch = v);
        y += rowH;
        toggle(x, y, w, btnH, "Spear Lunge", () -> c.spearLunge, v -> c.spearLunge = v);
        y += rowH;
        toggle(x, y, w, btnH, "Auto Mace Smash", () -> c.autoMace, v -> c.autoMace = v);
        y += rowH;

        SliderWidget speed = new SliderWidget(x, y, w, btnH, speedText(c.activationSpeed), (c.activationSpeed - 1) / 9.0) {
            @Override
            protected void updateMessage() {
                setMessage(speedText(speedFrom(this.value)));
            }

            @Override
            protected void applyValue() {
                c.activationSpeed = speedFrom(this.value);
            }
        };
        addDrawableChild(speed);
        frames.add(new Frame(speed, () -> true));
        y += rowH;

        SliderWidget height = new SliderWidget(x, y, w, btnH, heightText(c.minSmashHeight), (c.minSmashHeight - 2.0) / 28.0) {
            @Override
            protected void updateMessage() {
                setMessage(heightText(heightFrom(this.value)));
            }

            @Override
            protected void applyValue() {
                c.minSmashHeight = heightFrom(this.value);
            }
        };
        addDrawableChild(height);
        frames.add(new Frame(height, () -> true));
        y += rowH;

        toggle(x, y, w, btnH, "Menu Button", () -> c.showMenuButton, v -> c.showMenuButton = v);
        y += rowH;

        ButtonWidget close = ButtonWidget.builder(Text.literal("Close"), b -> close())
                .dimensions(x, y, w, btnH).build();
        addDrawableChild(close);
        frames.add(new Frame(close, () -> true));
    }

    private void toggle(int x, int y, int w, int h, String name, BooleanSupplier get, Consumer<Boolean> set) {
        ButtonWidget button = ButtonWidget.builder(label(name, get.getAsBoolean()), b -> {
            set.accept(!get.getAsBoolean());
            b.setMessage(label(name, get.getAsBoolean()));
            ZenXConfig.get().save();
        }).dimensions(x, y, w, h).build();
        addDrawableChild(button);
        frames.add(new Frame(button, get));
    }

    private static Text label(String name, boolean on) {
        Text state = on
                ? Text.literal("ON").formatted(Formatting.BOLD, Formatting.LIGHT_PURPLE)
                : Text.literal("OFF").formatted(Formatting.GRAY);
        return Text.literal(name + ": ").append(state);
    }

    private static int speedFrom(double v) {
        return 1 + (int) Math.round(v * 9.0);
    }

    private static double heightFrom(double v) {
        return 2.0 + Math.round(v * 56.0) / 2.0;
    }

    private static Text speedText(int speed) {
        return Text.literal("Activation Speed: " + speed + " / 10");
    }

    private static Text heightText(double height) {
        return Text.literal(String.format("Min Smash Height: %.1f blocks", height));
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        // Own background only (no vanilla blur) - cheaper and avoids "blur once per frame" conflicts.
        ctx.fill(0, 0, this.width, this.height, 0xB0000000);
        ctx.fill(panelX, panelY, panelX + panelW, panelY + panelH, PANEL);
        outline(ctx, panelX, panelY, panelW, panelH, DEEP_PURPLE);
        ctx.fill(panelX + 1, panelY + 1, panelX + panelW - 1, panelY + 3, PURPLE);

        Text title = Text.literal("ZENX").formatted(Formatting.BOLD, Formatting.LIGHT_PURPLE);
        ctx.drawTextWithShadow(this.textRenderer, title,
                panelX + (panelW - this.textRenderer.getWidth(title)) / 2, panelY + 9, 0xFFFFFFFF);

        Text hint = Text.literal("V / Esc to close").formatted(Formatting.DARK_GRAY);
        ctx.drawTextWithShadow(this.textRenderer, hint,
                panelX + (panelW - this.textRenderer.getWidth(hint)) / 2, panelY + panelH - 11, 0xFFFFFFFF);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        for (Frame f : frames) {
            ClickableWidget w = f.widget();
            outline(ctx, w.getX() - 1, w.getY() - 1, w.getWidth() + 2, w.getHeight() + 2,
                    f.highlight().getAsBoolean() ? PURPLE : DIM);
        }
    }

    private static void outline(DrawContext ctx, int x, int y, int w, int h, int color) {
        ctx.fill(x, y, x + w, y + 1, color);
        ctx.fill(x, y + h - 1, x + w, y + h, color);
        ctx.fill(x, y, x + 1, y + h, color);
        ctx.fill(x + w - 1, y, x + w, y + h, color);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void removed() {
        ZenXConfig.get().clamp();
        ZenXConfig.get().save();
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }
}
