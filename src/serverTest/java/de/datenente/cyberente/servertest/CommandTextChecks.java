/*
 * MIT License
 *
 * Copyright (c) 2025 - 2026 KeksGauner, CyberEnte
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package de.datenente.cyberente.servertest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.datenente.cyberente.core.CyberEnteCore;
import de.datenente.cyberente.menu.Menu;
import de.datenente.cyberente.menu.MenuEntry;
import de.datenente.cyberente.messages.Messages;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentIteratorType;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.bukkit.Material;

/**
 * Commands in our texts are those of the server and can be clicked. {@link #broken} is for all plugins with texts of their
 * own.
 */
final class CommandTextChecks {

    private static final String MOD = "cyberente:menu/1";
    private static final String COMMAND = "<yellow>/core features</yellow>";

    private final CoreServerTest test;
    private final Messages messages;
    private final CyberEnteCore core;

    CommandTextChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.core = core;
        this.messages = core.getMessages();
    }

    void run() {
        this.test.check("commands in our texts exist", this::findsAllCommands);
        this.test.check("commands in the help exist", this::findsThoseOfTheHelp);
        this.test.check("what is no command cannot be clicked", this::leavesOtherWords);
        this.test.check("a command in a dialog comes into the chat", this::writesIntoTheChat);
        this.test.check("a new mod types commands itself", this::leavesItToTheMod);
    }

    private void findsAllCommands() {
        List<String> broken = new ArrayList<>();
        for (String key : this.messages.keys()) {
            for (String line : this.messages.rawLines(key)) broken(this.messages.format(line), broken);
        }
        isFine(broken);
    }

    private void findsThoseOfTheHelp() throws Exception {
        List<String> broken = new ArrayList<>();
        try (InputStreamReader file = new InputStreamReader(
                Messages.class.getResourceAsStream("/storage/help.json"), StandardCharsets.UTF_8)) {
            JsonObject help = JsonParser.parseReader(file).getAsJsonObject();
            for (JsonElement topic : help.getAsJsonArray("topics")) {
                for (JsonElement line : topic.getAsJsonObject().getAsJsonArray("lines")) {
                    String text = line instanceof JsonObject object
                            ? object.get("text").getAsString()
                            : line.getAsString();
                    broken(this.messages.format(text), broken);
                }
            }
        }
        isFine(broken);
    }

    /** Without those of CyberEnte, of Space and of the bank, which this server does not have. */
    private static void isFine(List<String> broken) {
        List<String> ours = broken.stream()
                .filter(command -> !command.matches("/(cyberente|space|bank|menu)\\b.*"))
                .toList();
        CoreServerTest.isTrue(ours.isEmpty(), "no commands: " + ours);
    }

    /** What is written like a command, but the server does not know it, or not all of it. */
    static void broken(Component text, List<String> found) {
        // Some have a click of their own around them
        if (text.clickEvent() != null) return;
        String plain = FakePlayer.plain(text);
        boolean isCommand = NamedTextColor.YELLOW.equals(text.color()) && plain.matches("/[a-z].*");
        if (!isCommand) {
            text.children().forEach(child -> broken(child, found));
        } else if (text.children().stream()
                .noneMatch(child -> child.clickEvent() != null && plain.equals(FakePlayer.plain(child)))) {
            found.add(plain);
        }
    }

    private void leavesOtherWords() {
        for (String words : List.of("/plugins/update", "/gibtesnicht", "an/aus")) {
            Component text = this.messages.format("<yellow>" + words + "</yellow>");
            CoreServerTest.isTrue(text.clickEvent() == null && text.children().isEmpty(), words);
        }
        Component usage = this.messages.text("common.usage", "/core features");
        CoreServerTest.isTrue(usage.toString().contains("suggest_command"), "" + usage);
        Component written = this.messages.text("chat.command", "/core features");
        CoreServerTest.isTrue(!written.toString().contains("suggest_command"), "" + written);
    }

    /** @param channels of his mod; without any he gets a dialog */
    private FakePlayer shows(String... channels) throws Exception {
        FakePlayer player = new FakePlayer(this.test);
        player.listenTo(channels);
        Menu menu = Menu.text(
                Component.text("Hilfe"),
                this.messages.format(COMMAND),
                MenuEntry.of(Component.text("Ok"), Material.STONE, clicker -> {}));
        this.test.onServer(() -> {
            this.core.getMenus().show(player.player(), menu);
            return true;
        });
        return player;
    }

    private static List<ClickEvent<?>> clicks(FakePlayer player) {
        JsonObject open = JsonParser.parseString(player.modMessage()).getAsJsonObject();
        Component text = GsonComponentSerializer.gson()
                .deserializeFromTree(open.getAsJsonArray("texts").get(0));
        List<ClickEvent<?>> clicks = new ArrayList<>();
        text.iterator(ComponentIteratorType.DEPTH_FIRST).forEachRemaining(part -> {
            if (part.clickEvent() != null) clicks.add(part.clickEvent());
        });
        return clicks;
    }

    private void writesIntoTheChat() throws Exception {
        FakePlayer player = shows(MOD);
        List<ClickEvent<?>> clicks = clicks(player);
        CoreServerTest.isTrue(
                clicks.size() == 1 && clicks.getFirst().action() == ClickEvent.Action.CUSTOM, "" + clicks);
        player.click(clicks.getFirst());
        CoreServerTest.eventually(() -> player.heard("/core features"), player.lastMessage());
        CoreServerTest.isTrue(
                player.line("/core features").equals(ClickEvent.suggestCommand("/core features")),
                "" + player.line("/core features"));
        CoreServerTest.isTrue(player.modMessage().contains("close"), "the window is still open");

        CoreServerTest.isTrue(shows().dialogs() == 1, "no dialog");
    }

    private void leavesItToTheMod() throws Exception {
        List<ClickEvent<?>> clicks = clicks(shows(MOD, "cyberente:window_commands/1"));
        CoreServerTest.isTrue(clicks.equals(List.of(ClickEvent.suggestCommand("/core features"))), "" + clicks);
    }
}
