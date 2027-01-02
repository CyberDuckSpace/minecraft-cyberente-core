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
package de.datenente.cyberente.messages;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.tree.RootCommandNode;
import de.datenente.cyberente.menu.Menu;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.jupiter.api.Test;

class CommandLinksTest {

    private final KnownCommands commands = new KnownCommands();
    private final CommandLinks links = new CommandLinks(this.commands, () -> Optional.of(Component.text("Klick")));

    /** What can be clicked, with what it types. */
    private Map<String, String> clicks(String template, Object... values) {
        Map<String, String> found = new LinkedHashMap<>();
        collect(this.links.text(template, values), found);
        return found;
    }

    private static void collect(Component text, Map<String, String> found) {
        ClickEvent<?> click = text.clickEvent();
        if (click == null) {
            text.children().forEach(child -> collect(child, found));
            return;
        }
        assertEquals(ClickEvent.Action.SUGGEST_COMMAND, click.action());
        assertNotNull(text.hoverEvent());
        found.put(
                PlainTextComponentSerializer.plainText().serialize(text),
                ((ClickEvent.Payload.Text) click.payload()).value());
    }

    private static LiteralArgumentBuilder<Object> word(String word) {
        return LiteralArgumentBuilder.literal(word);
    }

    private static RequiredArgumentBuilder<Object, String> choice(String name) {
        return RequiredArgumentBuilder.argument(name, StringArgumentType.word());
    }

    private void knowsCommands() {
        RootCommandNode<Object> root = new RootCommandNode<>();
        root.addChild(word("update")
                .then(word("check"))
                .then(word("server").then(word("install")))
                .build());
        root.addChild(word("worlds").then(word("generate").then(choice("welt"))).build());
        root.addChild(word("bases")
                .then(word("admin").then(word("delete").then(choice("base").then(word("confirm")))))
                .then(choice("base"))
                .build());
        this.commands.read(root);
    }

    @Test
    void aCommandTypesItself() {
        assertEquals(
                Map.of("/cyberente help suit", "/cyberente help suit"),
                clicks("<red>Nichts dabei.</red> <gray>Hilfe:</gray> <yellow>/cyberente help suit</yellow>"));
        assertEquals(
                Map.of("/spawn", "/spawn", "/setspawn", "/setspawn"), clicks("Spawn (/spawn, /setspawn) und mehr"));
    }

    @Test
    void theTextStaysTheSame() {
        String text = "<gray>/sign \\<1-4> \\<text> \u00B7 /sign gradient \\<farbe1></gray>";
        assertEquals(
                "/sign <1-4> <text> \u00B7 /sign gradient <farbe1>",
                PlainTextComponentSerializer.plainText().serialize(this.links.text(text)));
    }

    /** He goes on typing where he has to choose. */
    @Test
    void choicesAreLeftOut() {
        assertEquals(Map.of("/tpa <spieler>", "/tpa "), clicks("<yellow>/tpa \\<spieler></yellow> fragt"));
        assertEquals(Map.of("/info [spieler]", "/info "), clicks("<red>Benutze /info [spieler]</red>"));
        knowsCommands();
        assertEquals(
                Map.of("/update check <eintrag|all> on|off", "/update check "),
                clicks("<yellow>/update check \\<eintrag|all> on|off</yellow>"));
        assertEquals(Map.of("/update check | install", "/update "), clicks("<yellow>/update check | install</yellow>"));
    }

    /** No words of the sentence behind it. */
    @Test
    void onlyWordsOfTheCommandBelongToIt() {
        knowsCommands();
        assertEquals(Map.of("/update check", "/update check"), clicks("(alt; /update check pr\u00FCft jetzt)"));
        assertEquals(Map.of("/update server", "/update server"), clicks("/update server zeigt alles."));
        assertEquals(Map.of("/worlds generate", "/worlds generate"), clicks("Lege sie mit /worlds generate an."));
        assertEquals(Map.of("/bases", "/bases"), clicks("Mit /bases siehst du, wohin"));
        assertEquals(Map.of("/bases quakenburg", "/bases quakenburg"), clicks("<yellow>/bases quakenburg</yellow>"));
        assertEquals(
                Map.of("/bases admin delete mars confirm", "/bases admin delete mars confirm"),
                clicks("<yellow>/bases admin delete {0} confirm</yellow>", "mars"));
    }

    @Test
    void whatIsNoCommandStaysText() {
        knowsCommands();
        for (String text : List.of(
                "an/aus",
                "40 km/h",
                "https://example.com/update",
                "/plugins/update",
                "/gibtsnicht",
                "</red>",
                "{0} / {1}")) {
            assertEquals(Map.of(), clicks(text, 1, 2), text);
        }
    }

    /** The own click of a text stays, and so does its hover. */
    @Test
    void buttonsStayAsTheyAre() {
        Component text = this.links.text("<click:run_command:'/tutorial'><yellow>/tutorial</yellow></click>");
        assertEquals(ClickEvent.runCommand("/tutorial"), text.clickEvent());
        assertEquals(List.of(), text.children());
        assertEquals(Map.of(), clicks("<hover:show_text:'Mehr: /update'>Hier</hover>"));
    }

    // region Players
    @Test
    void whatPlayersWriteIsNeverACommand() {
        for (Object evil : List.of("/op Dieb", "<yellow>/op Dieb</yellow>", Component.text("/op Dieb"))) {
            assertEquals(Map.of(), clicks("<white>{0}</white>", evil));
            assertEquals(Map.of("/warp " + plain(evil), "/warp "), clicks("<yellow>/warp {0}</yellow>", evil));
        }
        assertEquals(Map.of("/msg a b", "/msg "), clicks("<yellow>/msg {0}</yellow>", "a b"), "more than a name");
    }

    private static String plain(Object value) {
        return value instanceof Component text
                ? PlainTextComponentSerializer.plainText().serialize(text)
                : value.toString();
    }

    @Test
    void namesAndNumbersArePartOfIt() {
        assertEquals(
                Map.of("/player .Bea_1 2", "/player .Bea_1 2"),
                clicks("<yellow>/player {0} {1}</yellow>", ".Bea_1", 2));
        assertEquals(Map.of("/warp mond", "/warp mond"), clicks("<yellow>/warp {0}</yellow>", Component.text("mond")));
    }
    // endregion

    /** Usages come from the code; the text says that they are commands. */
    @Test
    void aMarkedValueIsACommand() {
        assertEquals(
                Map.of("/coins pay <spieler> <betrag>", "/coins pay "),
                clicksKnowing("<red>Benutze <command>{0}</command></red>", "/coins pay <spieler> <betrag>"));
        assertEquals(
                "Benutze /a {1}",
                PlainTextComponentSerializer.plainText()
                        .serialize(this.links.text("Benutze <command>{0}</command>", "/a {1}")));
    }

    private Map<String, String> clicksKnowing(String template, Object... values) {
        RootCommandNode<Object> root = new RootCommandNode<>();
        root.addChild(word("coins").then(word("pay")).build());
        this.commands.read(root);
        return clicks(template, values);
    }

    /** In a list of the chat the whole line is the button. */
    @Test
    void aLineCanDoOneThingEverywhere() {
        Component line = TextClicks.whole(
                this.links.text("Offen: <yellow>/friend requests</yellow>"), ClickEvent.runCommand("/friend"));
        Map<String, String> inside = new LinkedHashMap<>();
        line.children().forEach(child -> collect(child, inside));
        assertEquals(Map.of(), inside);
        assertEquals(ClickEvent.runCommand("/friend"), line.clickEvent());
    }

    @Test
    void theSharedTextsKnowTheSameCommands() {
        Logger logger = Logger.getLogger(CommandLinksTest.class.getName());
        Messages core = Messages.bundled(logger);
        assertEquals(core.getKnownCommands(), new Messages(Menu.class, logger, null, core).getKnownCommands());
    }
}
