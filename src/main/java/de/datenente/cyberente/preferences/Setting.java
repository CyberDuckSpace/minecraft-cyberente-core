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
package de.datenente.cyberente.preferences;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

/**
 * Something a player chooses for himself, on all servers. Until he does it is <em>not set</em> and the standard counts.
 * Declare it as a constant, add it to the {@link SettingStore} while the plugin is being enabled:
 *
 * <pre>{@code
 * static final Setting<Boolean> SIDEBAR = Setting.flag("sidebar", true)
 *         .takenFrom(player -> isHidden(player) ? Optional.of(false) : Optional.empty());
 *
 * core.getSettingStore().add(SIDEBAR, this::update);
 * if (SIDEBAR.of(player)) show(player);
 * core.getSettingStore().choose(player, SIDEBAR, false);
 * }</pre>
 *
 * <p>Reading needs no database: the player carries a copy. On his thread.
 */
public final class Setting<T> {

    static final int MAX_ID = 64;

    private static final Pattern ID = Pattern.compile("[a-z0-9_/-]{1," + MAX_ID + "}");
    private static final String NAMESPACE = "cyberente";
    private static final String FOLDER = "setting/";

    private final String id;
    private final NamespacedKey key;
    private final T standard;
    private final Function<T, String> write;
    private final Function<String, Optional<T>> read;
    private final Function<Player, Optional<T>> old;

    private Setting(
            String id,
            T standard,
            Function<T, String> write,
            Function<String, Optional<T>> read,
            Function<Player, Optional<T>> old) {
        if (!ID.matcher(id).matches()) throw new IllegalArgumentException("Not an id: " + id);
        this.id = id;
        this.key = new NamespacedKey(NAMESPACE, FOLDER + id);
        this.standard = standard;
        this.write = write;
        this.read = read;
        this.old = old;
    }

    // region Kinds
    /**
     * @param id saved, so it never changes; the same on all servers
     * @param read empty for a text it does not know, for example of a newer version: then the standard counts
     */
    public static <T> Setting<T> of(
            String id, T standard, Function<T, String> write, Function<String, Optional<T>> read) {
        return new Setting<>(id, standard, write, read, player -> Optional.empty());
    }

    public static Setting<Boolean> flag(String id, boolean standard) {
        return of(id, standard, String::valueOf, text -> switch (text) {
            case "true" -> Optional.of(true);
            case "false" -> Optional.of(false);
            default -> Optional.empty();
        });
    }

    public static Setting<String> text(String id, String standard) {
        return of(id, standard, Function.identity(), Optional::of);
    }

    /** One of an enum; its names are saved in lower case. */
    public static <E extends Enum<E>> Setting<E> oneOf(String id, E standard) {
        return of(
                id,
                standard,
                value -> value.name().toLowerCase(Locale.ROOT),
                text -> Arrays.stream(standard.getDeclaringClass().getEnumConstants())
                        .filter(value -> value.name().equalsIgnoreCase(text))
                        .findFirst());
    }

    /**
     * Takes the value over once from where the plugin saved it before, usually the player.
     *
     * @param old empty if the player never chose; asked until the setting is saved in the new place
     */
    public Setting<T> takenFrom(Function<Player, Optional<T>> old) {
        return new Setting<>(this.id, this.standard, this.write, this.read, old);
    }
    // endregion

    public String id() {
        return this.id;
    }

    public T standard() {
        return this.standard;
    }

    /** What the player chose; empty if it is not set. */
    public Optional<T> chosen(Player player) {
        SavedChoice saved = here(player);
        return saved == null || saved.value() == null ? Optional.empty() : this.read.apply(saved.value());
    }

    /** What counts for the player: his choice, else the standard. */
    public T of(Player player) {
        return chosen(player).orElse(this.standard);
    }

    /**
     * Only for code that has no {@link SettingStore}: the other servers know it after the next join of the player here,
     * and nobody is told.
     */
    public void saveHere(Player player, T value) {
        put(player, SavedChoice.now(text(value), here(player)));
    }

    // region Copy at the player
    /** What this server knows, also a value from before; null if there never was one. */
    @Nullable SavedChoice here(Player player) {
        return SavedChoice.parse(player.getPersistentDataContainer().get(this.key, PersistentDataType.STRING))
                .or(() -> this.old.apply(player).map(value -> new SavedChoice(0, text(value))))
                .orElse(null);
    }

    void put(Player player, SavedChoice choice) {
        player.getPersistentDataContainer().set(this.key, PersistentDataType.STRING, choice.toText());
    }

    String text(T value) {
        return this.write.apply(value);
    }
    // endregion
}
