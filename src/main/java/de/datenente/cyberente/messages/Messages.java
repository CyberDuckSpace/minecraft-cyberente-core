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
package de.datenente.cyberente.messages;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import de.datenente.cyberente.utils.Message;
import de.datenente.cyberente.utils.configuration.JsonFiles;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import lombok.Getter;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jspecify.annotations.Nullable;

/**
 * All texts players see, from {@code messages.json}: the bundled file in the jar, overridden by
 * {@code plugins/CyberEnte-Core/messages.json}. Keys missing there are added on load, so new texts of an update
 * show up for editing. Values are MiniMessage strings (or lists of them); {@code {0}}, {@code {1}} … are
 * filled like {@link Message#text(String, Object...)}, as placeholders, never parsed. Commands in them can be clicked
 * ({@link CommandLinks}).
 *
 * <p>What several plugins say is only in the texts of the core, see {@link #Messages(Class, Logger, Path, Messages)}.
 */
public final class Messages {

    static final String FILE_NAME = "messages.json";

    private static final int MAX_LISTED_KEYS = 5;

    /** What a click on a command does. */
    private static final String SUGGEST_HINT = "chat.suggest-hint";

    private static final String OLD_BENCH = "Anzugbank";
    private static final String NEW_BENCH = "Upgrade-Bank";

    /** A class of the plugin whose jar holds the bundled texts. */
    private static final Pattern OLD_TOPIC =
            Pattern.compile("^<gradient:[^>]+><bold>[^<]+</bold></gradient> <dark_gray>\u00BB</dark_gray> ");

    private final Class<?> owner;

    final Logger logger;
    final @Nullable Path file;

    /** Where keys are looked up that this plugin does not have. */
    private final @Nullable Messages shared;

    /** Of the core, for the texts of all plugins. */
    private final PlayerTexts playerTexts;

    /** Of the core, for the texts of all plugins. */
    @Getter
    private final KnownCommands knownCommands;

    private final CommandLinks links;

    volatile Map<String, List<String>> texts = Map.of();

    /** The bundled texts of this plugin. */
    public Messages(Logger logger, @Nullable Path dataDirectory) {
        this(Messages.class, logger, dataDirectory);
    }

    /**
     * The texts of a plugin that builds on this one.
     *
     * @param owner a class of that plugin, its jar holds {@code storage/messages.json}
     * @param dataDirectory the folder of that plugin
     */
    public Messages(Class<?> owner, Logger logger, @Nullable Path dataDirectory) {
        this(owner, logger, dataDirectory, FILE_NAME);
    }

    /**
     * The texts of a plugin that builds on the core.
     *
     * @param shared the texts of the core, for all keys this plugin does not have itself
     */
    public Messages(Class<?> owner, Logger logger, @Nullable Path dataDirectory, Messages shared) {
        this(owner, logger, dataDirectory, FILE_NAME, shared, shared::shownTo);
    }

    /**
     * The texts of the core itself.
     *
     * @param playerTexts also for the plugins that build on it
     */
    public Messages(Class<?> owner, Logger logger, @Nullable Path dataDirectory, PlayerTexts playerTexts) {
        this(owner, logger, dataDirectory, FILE_NAME, null, playerTexts);
    }

    /** @param fileName the file in the folder, for plugins that share one */
    public Messages(Class<?> owner, Logger logger, @Nullable Path dataDirectory, String fileName) {
        this(owner, logger, dataDirectory, fileName, null, (player, text) -> text);
    }

    private Messages(
            Class<?> owner,
            Logger logger,
            @Nullable Path dataDirectory,
            String fileName,
            @Nullable Messages shared,
            PlayerTexts playerTexts) {
        this.owner = owner;
        this.logger = logger;
        this.file = dataDirectory == null ? null : dataDirectory.resolve(fileName);
        this.shared = shared;
        this.playerTexts = playerTexts;
        this.knownCommands = shared == null ? new KnownCommands() : shared.knownCommands;
        this.links = new CommandLinks(this.knownCommands, this::suggestHint);
    }

    /** Empty for texts without those of the core (tests). */
    private Optional<Component> suggestHint() {
        boolean isThere = this.shared != null || this.texts.containsKey(SUGGEST_HINT);
        return isThere ? Optional.of(Message.text(raw(SUGGEST_HINT))) : Optional.empty();
    }

    /** Only the bundled texts, without a file in the plugin folder (tests). */
    public static Messages bundled(Logger logger) {
        Messages messages = new Messages(logger, null);
        messages.load();
        return messages;
    }

    // region Loading
    /**
     * Takes texts that were changed in another file, once: only while the own file does not exist. Call before
     * {@link #load()}.
     */
    public void takeOver(Path oldFile) {
        if (this.file == null || Files.exists(this.file)) return;
        Map<String, List<String>> bundled = new LinkedHashMap<>();
        JsonFiles.resource(this.owner, FILE_NAME, this.logger).ifPresent(json -> read(json, bundled));
        Map<String, List<String>> changed = new LinkedHashMap<>();
        JsonFiles.file(oldFile, this.logger).ifPresent(json -> read(json, changed));
        changed.keySet().retainAll(bundled.keySet());
        if (changed.isEmpty()) return;
        write(changed);
        this.logger.info("Took " + changed.size() + " texts from " + oldFile);
    }

    public void load() {
        Map<String, List<String>> bundled = new LinkedHashMap<>();
        JsonFiles.resource(this.owner, FILE_NAME, this.logger).ifPresent(json -> read(json, bundled));
        Map<String, List<String>> merged = new LinkedHashMap<>(bundled);
        if (this.file != null) {
            boolean exists = Files.exists(this.file);
            Optional<JsonObject> json = JsonFiles.file(this.file, this.logger);
            Map<String, List<String>> custom = new LinkedHashMap<>();
            json.ifPresent(root -> read(root, custom));
            List<String> unknown = new ArrayList<>();
            boolean outdated =
                    custom.entrySet().removeIf(entry -> isOldDefault(entry.getValue(), bundled.get(entry.getKey())));
            custom.forEach((key, value) -> {
                if (bundled.containsKey(key)) merged.put(key, value);
                else unknown.add(key);
            });
            reportUnknown(unknown);
            // A broken file is left alone (the admin fixes it), a missing or incomplete one is completed
            boolean readable = !exists || json.isPresent();
            if (readable && (outdated || !custom.keySet().containsAll(bundled.keySet()))) write(merged);
        }
        this.texts = Map.copyOf(merged);
    }

    /**
     * Up to Core 3.1.5 many texts began with their topic, for example "Lobby \u00BB". The file has all texts, so without
     * this it would keep them forever. The same goes for the suit bench, which got a new name in Core 5.3.0, and for
     * texts that only got a mark around a command.
     */
    private static boolean isOldDefault(List<String> custom, @Nullable List<String> bundled) {
        if (bundled == null || custom.equals(bundled)) return false;
        return custom.stream()
                .map(line -> OLD_TOPIC.matcher(line).replaceFirst("").replace(OLD_BENCH, NEW_BENCH))
                .toList()
                .equals(bundled.stream().map(CommandLinks::withoutMarks).toList());
    }

    /** One short line: texts that moved to another plugin leave many keys behind. */
    private void reportUnknown(List<String> unknown) {
        if (unknown.isEmpty()) return;
        String keys = String.join(", ", unknown.subList(0, Math.min(unknown.size(), MAX_LISTED_KEYS)));
        int more = unknown.size() - MAX_LISTED_KEYS;
        this.logger.info("Unused texts in " + this.file + ": " + keys + (more > 0 ? " and " + more + " more" : ""));
    }

    static void read(JsonObject root, Map<String, List<String>> target) {
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            List<String> lines = new ArrayList<>();
            if (entry.getValue().isJsonArray()) {
                entry.getValue().getAsJsonArray().forEach(line -> lines.add(line.getAsString()));
            } else {
                lines.add(entry.getValue().getAsString());
            }
            target.put(entry.getKey(), List.copyOf(lines));
        }
    }

    void write(Map<String, List<String>> merged) {
        JsonObject root = new JsonObject();
        merged.forEach((key, lines) -> {
            if (lines.size() == 1) {
                root.add(key, new JsonPrimitive(lines.getFirst()));
            } else {
                JsonArray array = new JsonArray();
                lines.forEach(array::add);
                root.add(key, array);
            }
        });
        JsonFiles.write(this.file, root, this.logger);
    }
    // endregion

    // region Texts
    /** All keys of this plugin, in file order; without the shared ones. */
    public List<String> keys() {
        return List.copyOf(this.texts.keySet());
    }

    /** The lines of a key; a missing key gives the key itself, so the gap is visible in the game. */
    public List<String> rawLines(String key) {
        List<String> lines = this.texts.get(key);
        if (lines == null && this.shared != null) return this.shared.rawLines(key);
        if (lines == null) {
            this.logger.warning("Missing message key '" + key + "'");
            return List.of(key);
        }
        return lines;
    }

    /** The MiniMessage text of a key; lists are joined with line breaks. */
    public String raw(String key) {
        return String.join("\n", rawLines(key));
    }

    public Component text(String key, Object... replacements) {
        return format(raw(key), replacements);
    }

    public List<Component> lines(String key, Object... replacements) {
        return rawLines(key).stream().map(line -> format(line, replacements)).toList();
    }

    /**
     * A text of ours that is in another file, for example in the help. Its commands can be clicked, so it must never be
     * something a player wrote: that belongs into {@code replacements}.
     */
    public Component format(String template, Object... replacements) {
        return this.links.text(template, replacements);
    }

    public void send(CommandSender receiver, String key, Object... replacements) {
        Component text = text(key, replacements);
        receiver.sendMessage(receiver instanceof Player player ? shownTo(player, text) : text);
    }

    /**
     * A text as this player can see it, with symbols his game has pictures for. {@link #send} and all menus do it by
     * themselves; for a text that goes to a player in another way. On any thread.
     */
    public Component shownTo(Player player, Component text) {
        return this.playerTexts.shownTo(player, text);
    }

    public void broadcast(String key, Object... replacements) {
        Component message = text(key, replacements);
        Bukkit.getOnlinePlayers().forEach(player -> player.sendMessage(shownTo(player, message)));
    }
    // endregion
}
