package dev.zenx;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import dev.zenx.gui.ZenXScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.GameMenuScreen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Consumer;
import java.util.function.Supplier;

public final class ZenXClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("ZenX");

    /** Client tick counter used for all timing. */
    public static long tick;

    private static boolean keyWasDown;
    private static boolean openRequested;

    @Override
    public void onInitializeClient() {
        ZenXConfig.load();
        ClientTickEvents.END_CLIENT_TICK.register(ZenXClient::onTick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) -> registerCommands(dispatcher));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!ZenXConfig.get().showMenuButton) {
                return;
            }
            if (screen instanceof GameMenuScreen || screen instanceof InventoryScreen) {
                Screens.getButtons(screen).add(
                        ButtonWidget.builder(
                                        Text.literal("ZenX").formatted(Formatting.LIGHT_PURPLE),
                                        b -> client.setScreen(new ZenXScreen(screen)))
                                .dimensions(6, 6, 54, 20)
                                .build());
            }
        });
        LOGGER.info("ZenX loaded (all features are disabled until you enable them)");
    }

    // ------------------------------------------------------------------ tick

    private static void onTick(MinecraftClient mc) {
        tick++;
        try {
            handleHotkey(mc);
            SpearLunge.endTick(mc);
            if (mc.player == null || mc.world == null) {
                PearlCatch.reset();
                SpearLunge.reset();
                return;
            }
            PearlCatch.tick(mc);
            AutoMace.tick(mc);
        } catch (Throwable t) {
            Util.logOnce("tick", t);
        }
    }

    /** V toggles the menu. Polled directly so it also works on launchers that remap keys oddly. */
    private static void handleHotkey(MinecraftClient mc) {
        boolean down = false;
        try {
            down = GLFW.glfwGetKey(mc.getWindow().getHandle(), GLFW.GLFW_KEY_V) == GLFW.GLFW_PRESS;
        } catch (Throwable ignored) {
            // keep false
        }
        boolean pressed = down && !keyWasDown;
        keyWasDown = down;

        if (openRequested && mc.currentScreen == null && mc.player != null) {
            openRequested = false;
            mc.setScreen(new ZenXScreen(null));
            return;
        }
        if (!pressed) {
            return;
        }
        if (mc.currentScreen instanceof ZenXScreen screen) {
            screen.close();
        } else if (mc.currentScreen == null && mc.player != null) {
            mc.setScreen(new ZenXScreen(null));
        }
    }

    // ------------------------------------------------------------------ commands

    private static void registerCommands(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        ZenXConfig c = ZenXConfig.get();
        dispatcher.register(ClientCommandManager.literal("zenx")
                .executes(ctx -> {
                    sendStatus(ctx.getSource());
                    return 1;
                })
                .then(ClientCommandManager.literal("open").executes(ctx -> {
                    // The chat screen closes after the command runs, so open the menu on the next tick.
                    openRequested = true;
                    return 1;
                }))
                .then(ClientCommandManager.literal("status").executes(ctx -> {
                    sendStatus(ctx.getSource());
                    return 1;
                }))
                .then(toggleNode("pearlcatch", "Pearl Catch", () -> c.pearlCatch, v -> c.pearlCatch = v))
                .then(toggleNode("spearlunge", "Spear Lunge", () -> c.spearLunge, v -> c.spearLunge = v))
                .then(toggleNode("automace", "Auto Mace Smash", () -> c.autoMace, v -> c.autoMace = v)));
    }

    private static LiteralArgumentBuilder<FabricClientCommandSource> toggleNode(
            String name, String label, Supplier<Boolean> get, Consumer<Boolean> set) {
        return ClientCommandManager.literal(name)
                .executes(ctx -> {
                    ctx.getSource().sendFeedback(stateLine(label, get.get()));
                    return 1;
                })
                .then(ClientCommandManager.literal("on").executes(ctx -> {
                    set.accept(true);
                    ZenXConfig.get().save();
                    ctx.getSource().sendFeedback(stateLine(label, true));
                    return 1;
                }))
                .then(ClientCommandManager.literal("off").executes(ctx -> {
                    set.accept(false);
                    ZenXConfig.get().save();
                    ctx.getSource().sendFeedback(stateLine(label, false));
                    return 1;
                }));
    }

    private static Text stateLine(String label, boolean on) {
        Text state = on
                ? Text.literal("ON").formatted(Formatting.BOLD, Formatting.LIGHT_PURPLE)
                : Text.literal("OFF").formatted(Formatting.GRAY);
        return Text.literal("[ZenX] " + label + ": ").formatted(Formatting.DARK_PURPLE).append(state);
    }

    private static void sendStatus(FabricClientCommandSource source) {
        ZenXConfig c = ZenXConfig.get();
        source.sendFeedback(Text.literal("[ZenX] Status").formatted(Formatting.BOLD, Formatting.LIGHT_PURPLE));
        source.sendFeedback(stateLine("Pearl Catch", c.pearlCatch));
        source.sendFeedback(stateLine("Spear Lunge", c.spearLunge));
        source.sendFeedback(stateLine("Auto Mace Smash", c.autoMace));
        source.sendFeedback(Text.literal(String.format(
                "[ZenX] Activation speed: %d/10  |  Min smash height: %.1f blocks",
                c.activationSpeed, c.minSmashHeight)).formatted(Formatting.DARK_PURPLE));
    }
}
