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
package de.datenente.cyberente.names;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TranslatableComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.junit.jupiter.api.Test;

class VanillaNamesTest {

    private static final UUID LEA = UUID.randomUUID();
    private static final Component STYLED = Component.text("Lea", NamedTextColor.RED);
    private static final Function<UUID, Optional<Component>> NAMES =
            id -> id.equals(LEA) ? Optional.of(STYLED) : Optional.empty();

    private static Component vanilla(UUID id, String name) {
        return Component.text(name)
                .hoverEvent(HoverEvent.showEntity(Key.key("player"), id, Component.text(name)))
                .clickEvent(ClickEvent.suggestCommand("/tell " + name + " "))
                .insertion(name);
    }

    @Test
    void putsInStyledNamesOnly() {
        Component tom = vanilla(UUID.randomUUID(), "Tom");
        Component sword = Component.text("Lea");
        Component message = Component.translatable("death.attack.player.item", vanilla(LEA, "Lea"), tom, sword);
        TranslatableComponent replaced = (TranslatableComponent) VanillaNames.replace(message, NAMES);
        Component lea = replaced.arguments().getFirst().asComponent();
        assertEquals(STYLED, lea.children().getFirst());
        assertEquals(vanilla(LEA, "Lea").hoverEvent(), lea.hoverEvent());
        assertEquals(vanilla(LEA, "Lea").clickEvent(), lea.clickEvent());
        assertEquals("Lea", lea.insertion());
        assertEquals(tom, replaced.arguments().get(1).asComponent());
        assertEquals(sword, replaced.arguments().get(2).asComponent());
    }

    @Test
    void leavesOtherMessagesAlone() {
        assertNull(VanillaNames.replace(null, NAMES));
        Component own = Component.text("Lea ist da");
        assertSame(own, VanillaNames.replace(own, NAMES));
    }
}
