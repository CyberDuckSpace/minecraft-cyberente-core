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
package de.datenente.cyberente.money;

import de.datenente.cyberente.messages.Messages;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.bukkit.persistence.PersistentDataType;
import org.jspecify.annotations.Nullable;

/** How an item with money looks, and its number. What it says about its worth is only for the eye. */
final class CoinStack {

    private static final Material MATERIAL = Material.GOLD_NUGGET;
    private static final NamespacedKey KEY = new NamespacedKey("cyberente", "space_coin");

    private final MoneySettings settings;
    private final Messages messages;

    CoinStack(MoneySettings settings, Messages messages) {
        this.settings = settings;
        this.messages = messages;
    }

    ItemStack create(UUID number, long amount) {
        ItemStack item = ItemStack.of(MATERIAL);
        item.editMeta(meta -> {
            meta.displayName(plain(this.name(amount)));
            meta.lore(this.messages.lines("money.coin.lore").stream()
                    .map(CoinStack::plain)
                    .toList());
            meta.setMaxStackSize(1);
            // The pack replaces the nugget for items with this name; without it the item is a nugget
            CustomModelDataComponent look = meta.getCustomModelDataComponent();
            look.setStrings(List.of(KEY.asString()));
            meta.setCustomModelDataComponent(look);
            meta.getPersistentDataContainer().set(KEY, PersistentDataType.STRING, number.toString());
        });
        return item;
    }

    Component name(long amount) {
        return this.messages.text("money.coin.name", this.settings.format(amount));
    }

    private static Component plain(Component line) {
        return line.decoration(TextDecoration.ITALIC, false);
    }

    static boolean isCoin(@Nullable ItemStack item) {
        return item != null && item.getPersistentDataContainer().has(KEY);
    }

    /** Empty if it is no item with money or its number is broken. */
    static Optional<UUID> number(@Nullable ItemStack item) {
        if (item == null) return Optional.empty();
        String number = item.getPersistentDataContainer().get(KEY, PersistentDataType.STRING);
        if (number == null) return Optional.empty();
        try {
            return Optional.of(UUID.fromString(number));
        } catch (IllegalArgumentException broken) {
            return Optional.empty();
        }
    }
}
