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
package de.datenente.cyberente.npc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class NpcKindsTest {

    private final NpcKinds kinds = new NpcKinds();

    @BeforeEach
    void setUp() {
        for (NpcKind kind : List.of(
                new FakeKind("command"),
                new FakeKind("command admin"),
                new FakeKind("bank"),
                new FakeKind("server", "space", "survival"))) {
            this.kinds.add(kind);
        }
    }

    private String parse(String typed) {
        return this.kinds
                .parse(List.of(typed.split(" ")))
                .map(choice -> choice.kind().id() + "|" + choice.typed())
                .orElse("none");
    }

    private List<String> suggest(String typed) {
        return this.kinds.suggest(List.of(typed.split(" ", -1)), kind -> true);
    }

    @Test
    void theLongerIdWins() {
        assertEquals("command|say hi", parse("command say hi"));
        assertEquals("command admin|say hi", parse("command admin say hi"));
        assertEquals("command admin|say hi", parse("Command ADMIN say hi"), "never the command of a player");
        assertEquals("command admin|", parse("command admin"));
        assertEquals("command|/admin", parse("command /admin"));
        assertEquals("none", parse("shop"));
    }

    @Test
    void suggestsKindsAndTargets() {
        assertEquals(List.of("bank", "command", "server"), suggest(""));
        assertEquals(List.of("admin"), suggest("command "));
        assertEquals(List.of("space", "survival"), suggest("server s"));
        assertEquals(List.of(), suggest("server space s"));
        assertTrue(this.kinds
                .suggest(List.of("command", ""), kind -> !kind.id().equals("command admin"))
                .isEmpty());
    }

    @Test
    void idsAreWordsAndUnique() {
        assertThrows(IllegalArgumentException.class, () -> this.kinds.add(new FakeKind("bank")));
        assertThrows(IllegalArgumentException.class, () -> this.kinds.add(new FakeKind("Warp")));
        assertThrows(IllegalArgumentException.class, () -> this.kinds.add(new FakeKind("a b c")));
    }
}
