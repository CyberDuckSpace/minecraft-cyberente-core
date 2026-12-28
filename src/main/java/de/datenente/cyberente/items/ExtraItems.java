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

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * The items the plugins add to the game, for {@code /item} and {@code /give}.
 */
public final class ExtraItems {

    /** Who may give them to themselves and others. */
    public static final String PERMISSION = "cyberente.give";

    /**
     * One thing to choose about an item, for example its colour: a word or a number.
     *
     * @param name for the {@link #addVariants maker} of the item, and shown while typing a number
     * @param words for the commands, in lower case; empty for a number
     * @param max 0 if it is not a number
     * @param listed whether each word is an own item in lists of all items
     */
    public record Choice(String name, List<String> words, int min, int max, boolean listed) {

        public Choice {
            words = List.copyOf(words);
        }

        /** Each word is an own item in lists of all items. */
        public static Choice listed(String name, Collection<String> words) {
            return new Choice(name, List.copyOf(words), 0, 0, true);
        }

        public static Choice of(String name, Collection<String> words) {
            return new Choice(name, List.copyOf(words), 0, 0, false);
        }

        public static Choice number(String name, int min, int max) {
            return new Choice(name, List.of(), min, max, false);
        }

        public boolean isNumber() {
            return this.max > 0;
        }

        public boolean accepts(String word) {
            if (!isNumber()) return this.words.contains(word);
            try {
                int number = Integer.parseInt(word);
                return number >= this.min && number <= this.max;
            } catch (NumberFormatException noNumber) {
                return false;
            }
        }
    }

    /** Gives items out that cannot be copied, for example because each one has a number of its own. */
    @FunctionalInterface
    public interface HandOut {

        /**
         * Also tells the sender what came of it. The target may be on another region.
         *
         * @param words by the name of their choice
         */
        void give(CommandSender sender, Player target, Map<String, String> words, int amount);
    }

    /**
     * @param item makes one of the chosen words, null if that kind is off
     * @param handOut null if copies of the item are as good
     */
    private record Extra(
            List<Choice> choices,
            Function<Map<String, String>, @Nullable ItemStack> item,
            @Nullable HandOut handOut) {}

    private final ExtraRegistry<Extra> items = new ExtraRegistry<>();
    private final List<Consumer<ItemStack>> packLooks = new CopyOnWriteArrayList<>();

    /** An item with only one kind. See {@link ExtraRegistry#add}. */
    public void add(String id, BooleanSupplier enabled, Supplier<ItemStack> item) {
        this.items.add(id, enabled, new Extra(List.of(), words -> item.get(), null));
    }

    /** The same, for the versions of the other plugins up to CyberEnte 3.11.5 and Space 0.2.9. */
    public void addPlain(String id, BooleanSupplier enabled, Supplier<ItemStack> item) {
        add(id, enabled, item);
    }

    /**
     * An item in several variants, for example models and colours.
     *
     * @param choices in this order in the commands; each can be left out
     * @param item makes one; gets the chosen words by the name of their choice, for the others it takes the usual. Null
     *     if there is no such item at the moment
     */
    public void addVariants(
            String id,
            BooleanSupplier enabled,
            List<Choice> choices,
            Function<Map<String, String>, @Nullable ItemStack> item) {
        this.items.add(id, enabled, new Extra(List.copyOf(choices), item, null));
    }

    /** An item only {@link #handOut} gives: {@link #create} makes none, and it is in no list of all items. */
    public void addHandOut(String id, BooleanSupplier enabled, List<Choice> choices, HandOut handOut) {
        this.items.add(id, enabled, new Extra(List.copyOf(choices), words -> null, handOut));
    }

    /** How to give it out; empty if {@link #create} makes it, or if its feature is off. */
    public Optional<HandOut> handOut(String id) {
        return this.items.find(id).map(Extra::handOut);
    }

    /** All of them, also those whose feature is off. */
    public List<String> ids() {
        return this.items.ids();
    }

    /** Those that can be given now. */
    public List<String> available() {
        return this.items.available();
    }

    /** What there is to choose, empty if there is only one kind; also if its feature is off. */
    public List<Choice> choices(String id) {
        return this.items.get(id).map(Extra::choices).orElse(List.of());
    }

    /** One of it; empty if there is no such item or its feature is off. */
    public Optional<ItemStack> create(String id) {
        return create(id, Map.of());
    }

    /** @param words by the name of their {@link #choices choice} */
    public Optional<ItemStack> create(String id, Map<String, String> words) {
        return this.items.find(id).map(extra -> extra.item().apply(words));
    }

    /** One of everything that can be given now, in each variant. */
    public List<ItemStack> all() {
        List<ItemStack> all = new ArrayList<>();
        for (String id : available()) {
            for (Map<String, String> words : combinations(choices(id)))
                create(id, words).ifPresent(all::add);
        }
        return all;
    }

    /**
     * For items that get the look of the resource pack only with a player who has it, because the others would see nothing.
     *
     * @param look changes the item if it is one of them, and leaves all others alone
     */
    public void addPackLook(Consumer<ItemStack> look) {
        this.packLooks.add(look);
    }

    /** {@link #all} as a player with the resource pack sees them. */
    public List<ItemStack> allWithPack() {
        List<ItemStack> all = all();
        all.forEach(item -> this.packLooks.forEach(look -> look.accept(item)));
        return all;
    }

    /** Every word of a choice with every word of the next one. */
    private static List<Map<String, String>> combinations(List<Choice> choices) {
        List<Map<String, String>> all = List.of(Map.of());
        for (Choice choice : choices) {
            if (!choice.listed()) continue;
            List<Map<String, String>> longer = new ArrayList<>();
            for (Map<String, String> before : all) {
                for (String word : choice.words()) {
                    Map<String, String> words = new HashMap<>(before);
                    words.put(choice.name(), word);
                    longer.add(words);
                }
            }
            all = longer;
        }
        return all;
    }

    /** {@code amount} of an item in stacks of its usual size. */
    public static List<ItemStack> stacks(ItemStack item, int amount) {
        List<ItemStack> stacks = new ArrayList<>();
        int size = item.getMaxStackSize();
        for (int left = amount; left > 0; left -= size) stacks.add(item.asQuantity(Math.min(left, size)));
        return stacks;
    }
}
