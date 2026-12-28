package com.preform.bot;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;

/** Plain text menu. Page 0 main, 1 difficulty, 2 kits, 3 armor, 4 bot armor. */
public class RemoteScreen extends Screen {
    private static final String[] TITLES = {"REMOTE", "DIFFICULTY", "PVP KITS", "ARMOR", "BOT ARMOR"};
    private final int page;
    private final List<Entry> entries = new ArrayList<>();

    private static final class Entry {
        Button button;
        String label;
        int x, width, grow;
    }

    public RemoteScreen(int page) {
        super(Component.literal(TITLES[page]));
        this.page = page;
    }

    @Override
    protected void init() {
        entries.clear();
        String[] labels;
        int[] values;
        switch (page) {
            case 1 -> { labels = new String[] {"Easy", "Balanced", "Preform", "Unbeatable"}; values = new int[] {21, 22, 23, 24}; }
            case 2 -> { labels = new String[] {"Sword PvP", "Mace PvP", "Crystal PvP", "Pot PvP", "Sumo PvP", "Bow PvP"}; values = new int[] {31, 32, 33, 34, 35, 36}; }
            case 3 -> { labels = new String[] {"None", "Leather", "Iron", "Diamond", "Netherite"}; values = new int[] {40, 41, 42, 43, 44}; }
            case 4 -> { labels = new String[] {"None", "Leather", "Iron", "Diamond", "Netherite"}; values = new int[] {50, 51, 52, 53, 54}; }
            default -> {
                labels = new String[] {"Spawn Bot", "Remove Bot", "PvP Start / Stop", "Combo Mode On / Off",
                        "Difficulty", "PvP Kits", "Armor", "Bot Armor", "Heal Me + Bot", "Clear Items"};
                values = new int[] {10, 11, 13, 14, -1, -2, -3, -4, 12, 15};
            }
        }
        int top = Math.max(30, this.height / 2 - 80);
        text(this.title, top - 20);
        for (int i = 0; i < labels.length; i++) {
            int value = values[i];
            int x = this.width / 2 - 155 + (i % 2) * 160;
            int y = top + (i / 2) * 24;
            add(labels[i], x, y, 150, () -> press(value));
        }
        int bottom = top + ((labels.length + 1) / 2) * 24 + 6;
        add(page == 0 ? "Close" : "Back", this.width / 2 - 75, bottom, 150, () -> {
            if (page == 0) onClose();
            else this.minecraft.gui.setScreen(new RemoteScreen(0));
        });
        text(Component.literal("Preform's pvp Mod Pack"), bottom + 30);
    }

    private void text(Component message, int y) {
        StringWidget widget = new StringWidget(message, this.font);
        widget.setX((this.width - widget.getWidth()) / 2);
        widget.setY(y);
        addRenderableWidget(widget);
    }

    private void add(String label, int x, int y, int width, Runnable action) {
        Button button = Button.builder(Component.literal(label), b -> action.run()).width(width).build();
        button.setX(x);
        button.setY(y);
        addRenderableWidget(button);
        Entry entry = new Entry();
        entry.button = button;
        entry.label = label;
        entry.x = x;
        entry.width = width;
        entries.add(entry);
    }

    private void press(int value) {
        if (value < 0) {
            this.minecraft.gui.setScreen(new RemoteScreen(-value));
            return;
        }
        String name = this.minecraft.player.getScoreboardName();
        IntegratedServer server = this.minecraft.getSingleplayerServer();
        if (server != null) {
            // run silently, so no text shows up in the chat corner
            server.execute(() -> server.getCommands().performPrefixedCommand(
                    server.createCommandSourceStack().withSuppressedOutput(),
                    "scoreboard players set " + name + " pbot " + value));
        } else {
            this.minecraft.player.connection.sendCommand("trigger pbot set " + value);
        }
        onClose();
    }

    /** Hovered buttons grow smoothly and their text turns cyan. */
    public void tick() {
        for (Entry e : entries) {
            boolean hovered = e.button.isHovered();
            e.grow = hovered ? Math.min(10, e.grow + 4) : Math.max(0, e.grow - 4);
            e.button.setWidth(e.width + e.grow);
            e.button.setX(e.x - e.grow / 2);
            e.button.setMessage(hovered
                    ? Component.literal(e.label).withColor(0x33FFFF)
                    : Component.literal(e.label));
        }
    }

    public boolean isPauseScreen() {
        return false;
    }
}
