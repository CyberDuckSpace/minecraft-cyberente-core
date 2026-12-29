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

import org.bukkit.Material;

/** How a switch looks in a list. */
enum SwitchState {
    ON("features.state.on", Material.LIME_DYE),
    OFF("features.state.off", Material.GRAY_DYE),
    /** Switched on, but another one it needs is off. */
    WAITING("features.state.waiting", Material.ORANGE_DYE),
    ON_AFTER_RESTART("features.state.on-later", Material.CLOCK),
    OFF_AFTER_RESTART("features.state.off-later", Material.CLOCK);

    private final String messageKey;
    private final Material icon;

    SwitchState(String messageKey, Material icon) {
        this.messageKey = messageKey;
        this.icon = icon;
    }

    String messageKey() {
        return this.messageKey;
    }

    Material icon() {
        return this.icon;
    }
}
