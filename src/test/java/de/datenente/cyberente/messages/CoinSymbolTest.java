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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import de.datenente.cyberente.money.MoneySettings;
import de.datenente.cyberente.platform.BedrockPacks;
import de.datenente.cyberente.updater.Version;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

class CoinSymbolTest {

    private static final Logger LOGGER = Logger.getLogger(CoinSymbolTest.class.getName());

    private final MoneySettings money = new MoneySettings("Space Coins", 0, 0, 0, 1, false, 10);
    private final BedrockPacks packs = mock(BedrockPacks.class);
    private final Player player = mock(Player.class);
    private final UUID id = UUID.randomUUID();

    private Messages shop() {
        when(this.player.getUniqueId()).thenReturn(this.id);
        Messages core = new Messages(Messages.class, LOGGER, null, new BedrockCoins(this.packs));
        core.load();
        return new Messages(Messages.class, LOGGER, null, core);
    }

    private void hasPack(int major, int minor) {
        when(this.packs.version(this.id, BedrockPacks.CYBERENTE)).thenReturn(Optional.of(Version.of(major, minor, 0)));
    }

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    @Test
    void everybodyGetsTheNameWithTheCoin() {
        TranslatableComponent coin = assertInstanceOf(TranslatableComponent.class, CoinSymbol.of("Space Coins"));
        assertEquals("cyberente.coin", coin.key());
        assertEquals("Space Coins", coin.fallback());
        assertEquals(CoinSymbol.GLYPH, plain(coin.arguments().getFirst().asComponent()));
        assertEquals("Space Coins", plain(coin));
    }

    @Test
    void theTextAroundDoesNotChangeThePicture() {
        Component line = MiniMessage.miniMessage().deserialize("<red><bold><italic>x");
        String json = GsonComponentSerializer.gson().serialize(line.append(CoinSymbol.of("Space Coins")));
        String coin = json.substring(json.indexOf("with"));
        assertTrue(coin.contains("\"color\":\"white\""), json);
        assertTrue(coin.contains("\"bold\":false"), json);
        assertTrue(coin.contains("\"italic\":false"), json);
        assertTrue(coin.contains("\"font\":\"minecraft:default\""), json);
    }

    @Test
    void bedrockGetsTheCoinItselfInEveryPart() {
        Component line = Component.text("Kauf: ", NamedTextColor.GOLD, TextDecoration.BOLD)
                .append(Component.translatable("chat.type.text", this.money.text(5)))
                .append(this.money.text(100))
                .append(Component.text("!"));
        Component drawn = CoinSymbol.drawn(line);
        assertFalse(GsonComponentSerializer.gson().serialize(drawn).contains(CoinSymbol.KEY));
        assertTrue(GsonComponentSerializer.gson().serialize(drawn).contains("5 "));
        assertEquals("Kauf: chat.type.text100 " + CoinSymbol.GLYPH + "!", plain(drawn));
        String legacy = LegacyComponentSerializer.legacySection().serialize(drawn);
        assertTrue(legacy.contains("\u00A7f" + CoinSymbol.GLYPH), "white: " + legacy);
        assertTrue(legacy.endsWith("\u00A76\u00A7l!"), "the text goes on as before: " + legacy);
    }

    @Test
    void onlyBedrockPlayersWithThePackOfTheCoinGetIt() {
        Messages messages = shop();
        Component text = this.money.text(100);
        when(this.packs.version(this.id, BedrockPacks.CYBERENTE)).thenReturn(Optional.empty());
        assertSame(text, messages.shownTo(this.player, text), "Java, or Bedrock without our pack");
        hasPack(7, 0);
        assertSame(text, messages.shownTo(this.player, text), "a pack from before the coin");
        hasPack(7, 1);
        assertEquals("100 " + CoinSymbol.GLYPH, plain(messages.shownTo(this.player, text)));
    }

    @Test
    void sendingDoesItAlsoForOtherPlugins() {
        Messages messages = shop();
        hasPack(8, 0);
        messages.send(this.player, "money.own", this.money.textBoth(1_234));
        verify(this.player).sendMessage(CoinSymbol.drawn(messages.text("money.own", this.money.textBoth(1_234))));

        CommandSender console = mock(CommandSender.class);
        messages.send(console, "money.own", this.money.textBoth(1_234));
        verify(console).sendMessage(messages.text("money.own", this.money.textBoth(1_234)));
    }

    @Test
    void linesKeepTheCoin() {
        Component text = Component.text("Du hast ").append(this.money.text(5)).append(Component.text(" dabei"));
        String plain = CoinSymbol.plain(text);
        assertEquals("Du hast 5 " + CoinSymbol.GLYPH + " dabei", plain);
        Component line = CoinSymbol.line(plain, text);
        assertEquals("Du hast 5 Space Coins dabei", plain(line));

        Component drawn = CoinSymbol.drawn(text);
        assertEquals(plain, plain(CoinSymbol.line(CoinSymbol.plain(drawn), drawn)));
        assertEquals(Component.text("dabei"), CoinSymbol.line("dabei", text));
    }
}
