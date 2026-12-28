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
package de.datenente.cyberente.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

class ExtraItemsTest {

    @Test
    void onlyWhatIsOnCanBeGiven() {
        ItemStack ufo = mock();
        ExtraItems items = new ExtraItems();
        items.add("ufo", () -> true, () -> ufo);
        items.add("laser", () -> false, () -> mock());
        assertEquals(List.of("laser", "ufo"), items.ids());
        assertEquals(List.of("ufo"), items.available());
        assertSame(ufo, items.create("ufo").orElseThrow());
        assertTrue(items.create("laser").isEmpty());
        assertTrue(items.create("nothing").isEmpty());
    }

    @Test
    void onlyPlainItemsAreInGive() {
        ExtraItems items = new ExtraItems();
        items.addPlain("ore", () -> true, () -> mock());
        items.addPlain("off", () -> false, () -> mock());
        items.add("ufo", () -> true, () -> mock());
        assertEquals(List.of("off", "ore"), items.plainIds());
        assertTrue(items.isPlain("ore"));
        assertFalse(items.isPlain("off"));
        assertFalse(items.isPlain("ufo"));
    }

    @Test
    void variantsAreMadeByTheirWords() {
        List<Map<String, String>> made = new ArrayList<>();
        ExtraItems items = new ExtraItems();
        items.addVariants(
                "car",
                () -> true,
                List.of(
                        ExtraItems.Choice.listed("model", List.of("van", "bus")),
                        ExtraItems.Choice.listed("color", List.of("red", "blue")),
                        ExtraItems.Choice.number("kmh", 5, 100)),
                words -> {
                    made.add(words);
                    return "bus".equals(words.get("model")) ? null : mock();
                });
        assertTrue(items.choices("nothing").isEmpty());
        assertTrue(items.create("car").isPresent());
        assertTrue(items.create("car", Map.of("model", "bus")).isEmpty(), "that kind is off");
        made.clear();
        assertEquals(2, items.all().size());
        assertEquals(
                List.of(
                        Map.of("model", "van", "color", "red"),
                        Map.of("model", "van", "color", "blue"),
                        Map.of("model", "bus", "color", "red"),
                        Map.of("model", "bus", "color", "blue")),
                made);
    }

    @Test
    void numbersHaveARange() {
        ExtraItems.Choice speed = ExtraItems.Choice.number("kmh", 5, 100);
        assertTrue(speed.accepts("5"));
        assertFalse(speed.accepts("4"));
        assertFalse(speed.accepts("101"));
        assertFalse(speed.accepts("red"));
        assertFalse(ExtraItems.Choice.of("size", List.of("big")).accepts("5"));
    }

    @Test
    void bigAmountsAreSplit() {
        List<Integer> sizes = new ArrayList<>();
        ItemStack item = mock();
        when(item.getMaxStackSize()).thenReturn(16);
        when(item.asQuantity(anyInt())).thenAnswer(call -> {
            sizes.add(call.getArgument(0));
            return item;
        });
        assertEquals(3, ExtraItems.stacks(item, 40).size());
        assertEquals(List.of(16, 16, 8), sizes);
    }
}
