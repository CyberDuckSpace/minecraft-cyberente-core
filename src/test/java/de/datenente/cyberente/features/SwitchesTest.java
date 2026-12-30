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
package de.datenente.cyberente.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.menu.MenuIcon;
import de.datenente.cyberente.menu.PluginTab;
import de.datenente.cyberente.messages.Messages;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

class SwitchesTest {

    private enum Part implements Switch<Part> {
        LOBBY,
        LOBBY_HOME,
        MONEY,
        /** Needs a part that needs a restart. */
        BANK;

        @Override
        public String id() {
            return name().toLowerCase();
        }

        @Override
        public String messageKey() {
            return "core.feature.party";
        }

        @Override
        public Optional<String> groupKey() {
            return this == LOBBY_HOME ? Optional.empty() : Optional.of(this == LOBBY ? "travel" : "economy");
        }

        @Override
        public Optional<Part> parent() {
            return switch (this) {
                case LOBBY_HOME -> Optional.of(LOBBY);
                case BANK -> Optional.of(MONEY);
                default -> Optional.empty();
            };
        }

        @Override
        public boolean needsRestart() {
            return this == MONEY;
        }
    }

    private static final class Store implements SwitchStore<Part> {

        private final Set<Part> on = EnumSet.noneOf(Part.class);

        @Override
        public boolean isOn(Part feature) {
            return this.on.contains(feature);
        }

        @Override
        public void set(Part feature, boolean on) {
            if (on) this.on.add(feature);
            else this.on.remove(feature);
        }
    }

    private final Store store = new Store();
    private final Switches<Part> switches = new Switches<>(Part.class, this.store);

    private SwitchList<Part> list() {
        return new SwitchList<>(
                new PluginTab("test", Component.text("Test"), MenuIcon.of(Material.STONE)),
                "test",
                "/test",
                this.switches,
                Messages.bundled(Logger.getLogger("test")));
    }

    private static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    @Test
    void aChildWaitsForItsParent() {
        List<Boolean> changes = new ArrayList<>();
        this.switches.onChange(Part.LOBBY_HOME, changes::add);
        assertTrue(this.switches.set(Part.LOBBY_HOME, true));
        assertFalse(this.switches.set(Part.LOBBY_HOME, true), "already on");
        assertEquals(SwitchState.WAITING, this.switches.stateOf(Part.LOBBY_HOME));
        this.switches.set(Part.LOBBY, true);
        assertEquals(SwitchState.ON, this.switches.stateOf(Part.LOBBY_HOME));
        this.switches.set(Part.LOBBY, false);
        assertEquals(List.of(true, false), changes);
    }

    @Test
    void someCountAfterARestart() {
        List<Boolean> changes = new ArrayList<>();
        this.switches.onChange(Part.MONEY, changes::add);
        this.switches.set(Part.MONEY, true);
        assertFalse(this.switches.isOn(Part.MONEY));
        assertTrue(this.switches.isSwitchedOn(Part.MONEY));
        assertTrue(changes.isEmpty());
        assertEquals(SwitchState.ON_AFTER_RESTART, this.switches.stateOf(Part.MONEY));
        this.switches.set(Part.BANK, true);
        assertEquals(SwitchState.ON_AFTER_RESTART, this.switches.stateOf(Part.BANK), "its parent needs one");

        Switches<Part> restarted = new Switches<>(Part.class, this.store);
        assertEquals(SwitchState.ON, restarted.stateOf(Part.MONEY));
        assertTrue(restarted.isOn(Part.BANK));
        restarted.set(Part.MONEY, false);
        assertTrue(restarted.isOn(Part.MONEY));
        assertEquals(SwitchState.OFF_AFTER_RESTART, restarted.stateOf(Part.MONEY));
        restarted.set(Part.MONEY, true);
        assertEquals(SwitchState.ON, restarted.stateOf(Part.MONEY), "changed back in time");
    }

    @Test
    void groupsKeepTheOrderAndTheRestIsLast() {
        assertEquals(
                List.of(
                        new SwitchList.Group<>(Optional.of("travel"), List.of(Part.LOBBY)),
                        new SwitchList.Group<>(Optional.of("economy"), List.of(Part.MONEY, Part.BANK)),
                        new SwitchList.Group<>(Optional.empty(), List.of(Part.LOBBY_HOME))),
                list().groups());
    }

    @Test
    void notesSayWhatIsMissing() {
        assertEquals("Party \u00B7 braucht erst lobby", plain(list().hint(Part.LOBBY_HOME)));
        assertEquals("Party \u00B7 wirkt nach Neustart", plain(list().hint(Part.MONEY)));
        assertEquals("Party", plain(list().hint(Part.LOBBY)));
        this.switches.set(Part.LOBBY_HOME, true);
        assertEquals("lobby_home: wartet \u00B7 braucht erst lobby", plain(list().news(Part.LOBBY_HOME)));
        this.switches.set(Part.MONEY, true);
        assertEquals("money: an nach Neustart /cyberente restart", plain(list().news(Part.MONEY)));
    }

    @Test
    void commandsUseSnakeCaseLikeMinecraft() {
        assertEquals("armored_car", Switch.snakeCase("armoredCar"));
        assertEquals("bedrock_forms", Switch.snakeCase("bedrockForms"));
        assertEquals("party", Switch.snakeCase("party"));
        assertEquals("pickup_orders", Switch.snakeCase("pickup_orders"));
    }
}
