package com.anton.elementalwands.client;

import java.util.List;
import com.anton.elementalwands.client.screen.WandHubScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.input.MouseInput;

/** Clicks on the open wand hub for the client fixtures: at a point on the paper, or on a button by its label. */
final class HubClicks {
    private HubClicks() {}

    /** Moves the test client's pointer in screen coordinates without moving the desktop cursor. */
    static void movePointer(MinecraftClient client, double x, double y) throws ReflectiveOperationException {
        var window = client.getWindow();
        setMouseCoordinate(client.mouse, "x", x * window.getWidth() / window.getScaledWidth());
        setMouseCoordinate(client.mouse, "y", y * window.getHeight() / window.getScaledHeight());
    }

    private static void setMouseCoordinate(Mouse mouse, String name, double value) throws ReflectiveOperationException {
        var field = Mouse.class.getDeclaredField(name);
        field.setAccessible(true);
        field.setDouble(mouse, value);
    }

    /** A point given in the paper's own pixels, as a click on screen. Left of the paper is negative. */
    static Click at(MinecraftClient client, int x, int y) {
        var hub = (WandHubScreen) client.currentScreen;
        return new Click(hub.paperX() + x * hub.paperScale(), hub.paperY() + y * hub.paperScale(), new MouseInput(0, 0));
    }

    static void click(MinecraftClient client, int x, int y) {
        client.currentScreen.mouseClicked(at(client, x, y), false);
    }

    /** The labels of the hub's buttons, in the order they were added. */
    static List<String> buttons(MinecraftClient client) {
        return client.currentScreen.children().stream().filter(ButtonWidget.class::isInstance)
                .map(child -> ((ButtonWidget) child).getMessage().getString().trim()).toList();
    }

    /** Clicks the middle of the button with this label, through the screen's own mouse handling. */
    static void press(MinecraftClient client, String label) {
        var button = button(client, label);
        if (!button.active) throw new AssertionError("Hub button is disabled: " + label);
        click(client, button.getX() + button.getWidth() / 2, button.getY() + button.getHeight() / 2);
    }

    static ButtonWidget button(MinecraftClient client, String label) {
        return client.currentScreen.children().stream().filter(ButtonWidget.class::isInstance)
                .map(ButtonWidget.class::cast).filter(b -> b.getMessage().getString().trim().equals(label))
                .findFirst().orElseThrow(() -> new AssertionError("Missing hub button: " + label + " in " + buttons(client)));
    }
}
