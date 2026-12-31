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
package de.datenente.cyberente.menu;

import io.papermc.paper.datacomponent.DataComponentType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.TooltipDisplay;
import java.util.stream.Stream;
import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * What a button of a menu shows: an item of the game or one of ours with its own look.
 *
 * @param type the picture for players without our resource pack
 * @param like null for an item without a look of its own
 */
public record MenuIcon(Material type, @Nullable ItemStack like) {

    /** Namespace of the looks in our resource pack. */
    private static final String OWN = "cyberente";

    public static MenuIcon of(Material type) {
        return new MenuIcon(type, null);
    }

    /** Looks like this item; its name and texts are left out. */
    public static MenuIcon of(ItemStack item) {
        return new MenuIcon(item.getType(), item.clone());
    }

    /** The name of our look, without the namespace; null for the look of the game. */
    public @Nullable String look() {
        if (this.like == null) return null;
        CustomModelData data = this.like.getData(DataComponentTypes.CUSTOM_MODEL_DATA);
        Key model = this.like.getData(DataComponentTypes.ITEM_MODEL);
        return Stream.concat(
                        data == null ? Stream.empty() : data.strings().stream(),
                        model == null ? Stream.empty() : Stream.of(model.asString()))
                .filter(name -> name.startsWith(OWN + ":"))
                .map(name -> name.substring(OWN.length() + 1))
                .findFirst()
                .orElse(null);
    }

    /** A new item for a chest. */
    ItemStack item() {
        if (this.like == null) return ItemStack.of(this.type);
        ItemStack item = ItemStack.of(this.like.getType());
        copy(DataComponentTypes.ITEM_MODEL, item);
        copy(DataComponentTypes.CUSTOM_MODEL_DATA, item);
        copy(DataComponentTypes.DYED_COLOR, item);
        // Where the needle of a compass points to
        copy(DataComponentTypes.LODESTONE_TRACKER, item);
        copy(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE, item);
        // Flags and shields: the patterns are the look, not a list for the tooltip
        copy(DataComponentTypes.BASE_COLOR, item);
        if (this.like.hasData(DataComponentTypes.BANNER_PATTERNS)) {
            copy(DataComponentTypes.BANNER_PATTERNS, item);
            item.setData(
                    DataComponentTypes.TOOLTIP_DISPLAY,
                    TooltipDisplay.tooltipDisplay()
                            .addHiddenComponents(DataComponentTypes.BANNER_PATTERNS)
                            .build());
        }
        return item;
    }

    private <T> void copy(DataComponentType.Valued<T> type, ItemStack to) {
        T value = this.like.getData(type);
        if (value != null) to.setData(type, value);
    }
}
