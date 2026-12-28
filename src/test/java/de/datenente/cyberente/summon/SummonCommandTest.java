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
package de.datenente.cyberente.summon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import de.datenente.cyberente.items.ExtraRegistry;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SummonCommandTest {

    @Test
    void theAmountIsLimited() {
        assertEquals(20, SummonCommand.amount("20").orElseThrow());
        for (String wrong : List.of("0", "21", "-1", "x")) {
            assertTrue(SummonCommand.amount(wrong).isEmpty(), wrong);
        }
    }

    @Test
    void theNamespaceMayBeLeftOut() {
        assertEquals("moon_cow", SummonCommand.withoutNamespace("cyberente:moon_cow"));
        assertEquals("moon_cow", SummonCommand.withoutNamespace("moon_cow"));
    }

    @Test
    void whatIsSwitchedOffIsNotFound() {
        ExtraRegistry<String> registry = new ExtraRegistry<>();
        registry.add("on", () -> true, "a");
        registry.add("off", () -> false, "b");
        assertEquals(List.of("off", "on"), registry.ids());
        assertEquals(List.of("on"), registry.available());
        assertEquals(Optional.of("a"), registry.find("on"));
        assertTrue(registry.find("off").isEmpty());
        assertTrue(registry.find("unknown").isEmpty());
    }
}
