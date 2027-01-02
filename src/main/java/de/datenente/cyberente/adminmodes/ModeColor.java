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
package de.datenente.cyberente.adminmodes;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.format.TextColor;

/** What kind of mode it is. With several at once the first of them decides about the colour. */
public enum ModeColor {
    /** The player can do or see more than others. */
    ADMIN(BossBar.Color.RED, TextColor.color(0xFF4B4B)),
    /** The player can change what is protected. */
    BUILDING(BossBar.Color.YELLOW, TextColor.color(0xFFD740));

    private final BossBar.Color bar;
    private final TextColor color;

    ModeColor(BossBar.Color bar, TextColor color) {
        this.bar = bar;
        this.color = color;
    }

    BossBar.Color bar() {
        return this.bar;
    }

    /** Of the name, and of the frame in our mod. */
    TextColor color() {
        return this.color;
    }
}
