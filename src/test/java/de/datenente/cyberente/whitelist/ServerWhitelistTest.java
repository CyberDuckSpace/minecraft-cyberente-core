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
package de.datenente.cyberente.whitelist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.whitelist.ServerWhitelist.Changes;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ServerWhitelistTest {

    private static final UUID ANNA = UUID.randomUUID();
    private static final UUID BERT = UUID.randomUUID();
    private static final UUID GUEST = UUID.randomUUID();

    private static Snapshot list(boolean enabled, boolean switched) {
        return new Snapshot(
                enabled, switched, List.of(new Person(ANNA, "Anna"), new Person(BERT, "Bert")), Set.of(GUEST));
    }

    @Test
    void theServerGetsTheListOfTheDatabase() {
        Changes changes = Changes.between(list(true, true), Set.of(BERT, GUEST), false);
        assertEquals(Set.of(ANNA), changes.added());
        assertEquals(Set.of(GUEST), changes.removed());
        assertEquals(Optional.of(true), changes.on());
    }

    @Test
    void thereIsNothingToDoWhenBothAreTheSame() {
        assertTrue(Changes.between(list(true, true), Set.of(ANNA, BERT), true).isEmpty());
        assertTrue(Changes.between(list(false, true), Set.of(ANNA, BERT), false).isEmpty());
    }

    @Test
    void offInTheDatabaseIsOffOnTheServer() {
        assertEquals(
                Optional.of(false),
                Changes.between(list(false, true), Set.of(), true).on());
    }

    /** Otherwise a new database would open a server that is closed. */
    @Test
    void untilSomebodySwitchesTheListTheServerStaysAsItIs() {
        assertEquals(
                Optional.empty(),
                Changes.between(list(false, false), Set.of(), true).on());
        assertTrue(Changes.between(Snapshot.EMPTY, Set.of(), true).isEmpty());
    }
}
