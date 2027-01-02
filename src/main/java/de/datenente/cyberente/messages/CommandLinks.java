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

import de.datenente.cyberente.utils.Message;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.minimessage.tag.Tag;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.jspecify.annotations.Nullable;

/**
 * Makes every command in our texts clickable: a click puts it into the chat line, it does not run it. What the player has
 * to choose himself is left out, {@code /home <name>} becomes {@code /home }.
 *
 * <p>It only looks into the templates of our files, before anything is filled in: what a player wrote is never searched
 * for commands. A value is part of a click only behind a command of the template, and only if it is a name or a number.
 * A template can say that a value is a command of ours: {@code <command>{0}</command>}.
 */
final class CommandLinks {

    private static final String TAG = "cyberente_command_";

    private static final String MARK_START = "<command>";
    private static final String MARK_END = "</command>";
    private static final Pattern MARKED_VALUE =
            Pattern.compile(Pattern.quote(MARK_START) + "\\{(\\d+)}" + Pattern.quote(MARK_END));

    /** A tag of MiniMessage with its arguments; an escaped one is text. */
    private static final Pattern TAGS = Pattern.compile("(?<!\\\\)<(/?)([a-z0-9_#!?-]+)"
            + "(?::(?:'(?:\\\\.|[^'\\\\])*'|\"(?:\\\\.|[^\"\\\\])*\"|[^:'\"<>]*))*(/?)>");

    /** Most texts have none, and there is nothing to do. */
    private static final Pattern SOME = Pattern.compile("(?<![<\\w])/[a-z]");

    /** Not in a word, a path or an address. */
    private static final Pattern START = Pattern.compile(
            "(?<![^\\s(\\[\u201E\u201C\"'\u00B7,|])/([a-z][a-z0-9_-]*(?::[a-z0-9_-]+)?)(?![a-z0-9_.-]*/)");

    private static final String A_CHOICE = " (?:\\\\<[^>]*>|\\[[^]]*]|[\\w.-]+(?: ?\\| ?[\\w.-]+)+|\u2026|\\.\\.\\.)";

    private static final String A_VALUE = " \\{(\\d+)}";
    private static final String A_WORD = " ([a-zA-Z0-9_:.,-]*[a-zA-Z0-9_])(?![\\w\\p{L}|]| \\| ?[\\w.-])";

    /** What the player has to choose: {@code \<name>}, {@code [name]}, {@code on|off} or dots. */
    private static final Pattern CHOICE = Pattern.compile(A_CHOICE);

    private static final Pattern VALUE = Pattern.compile(A_VALUE);
    private static final Pattern WORD = Pattern.compile(A_WORD);

    /** The rest of a text that is nothing but one command. */
    private static final Pattern ONLY = Pattern.compile("(?:" + A_CHOICE + "|" + A_VALUE + "|" + A_WORD + ")+");

    /** Values that may be part of a click: names and numbers, also those of Bedrock players. */
    private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9_.*:-]{1,48}");

    private static final String CLICK = "click";

    private final KnownCommands commands;
    private final Supplier<Optional<Component>> hint;

    /** @param hint what a click does, for the mouse over it */
    CommandLinks(KnownCommands commands, Supplier<Optional<Component>> hint) {
        this.commands = commands;
        this.hint = hint;
    }

    /** Like {@link Message#text(String, Object...)}, with clickable commands. */
    Component text(String template, Object... values) {
        String marked = fillMarked(template, values);
        if (!SOME.matcher(marked).find()) return Message.text(marked, values);
        List<TagResolver> tags = new ArrayList<>();
        return Message.text(linked(marked, values, tags), tags, values);
    }

    /** The values that are commands become part of the template. */
    private static String fillMarked(String template, Object... values) {
        if (!template.contains(MARK_START)) return template;
        return MARKED_VALUE
                .matcher(template)
                .replaceAll(match -> {
                    int index = Integer.parseInt(match.group(1));
                    boolean isText = index < values.length && !(values[index] instanceof ComponentLike);
                    String filled = isText ? escaped(String.valueOf(values[index])) : "{" + index + "}";
                    return Matcher.quoteReplacement(filled);
                })
                .transform(CommandLinks::withoutMarks);
    }

    /** Every tag, also unknown ones: those are what the player has to choose. */
    private static String escaped(String text) {
        return text.replace("\\", "\\\\").replace("<", "\\<");
    }

    /** A text from before the marks. */
    static String withoutMarks(String template) {
        return template.replace(MARK_START, "").replace(MARK_END, "");
    }

    /** Goes through the texts between the tags. One that has a click already keeps it. */
    private String linked(String template, Object[] values, List<TagResolver> tags) {
        StringBuilder result = new StringBuilder();
        Deque<String> open = new ArrayDeque<>();
        Matcher tag = TAGS.matcher(template);
        int from = 0;
        while (tag.find()) {
            link(template.substring(from, tag.start()), open, values, tags, result);
            result.append(tag.group());
            if (!tag.group(1).isEmpty()) open.removeFirstOccurrence(tag.group(2));
            else if (tag.group(3).isEmpty()) open.push(tag.group(2));
            from = tag.end();
        }
        link(template.substring(from), open, values, tags, result);
        return result.toString();
    }

    private void link(String text, Deque<String> open, Object[] values, List<TagResolver> tags, StringBuilder result) {
        int from = 0;
        Matcher start = START.matcher(text);
        while (!open.contains(CLICK) && start.find(from)) {
            Optional<Found> command = read(text, start, values);
            int end = command.map(Found::end).orElse(start.end());
            result.append(text, from, start.start());
            String part = text.substring(start.start(), end);
            if (command.isEmpty()) {
                result.append(part);
            } else {
                String name = TAG + tags.size();
                tags.add(TagResolver.resolver(name, tag(command.get().typed(), open.contains("hover"))));
                result.append('<').append(name).append('>').append(part);
                result.append("</").append(name).append('>');
            }
            from = end;
        }
        result.append(text, from, text.length());
    }

    private Tag tag(String command, boolean hasHover) {
        return Tag.styling(style -> {
            style.clickEvent(ClickEvent.suggestCommand(command));
            if (!hasHover) this.hint.get().map(HoverEvent::showText).ifPresent(style::hoverEvent);
        });
    }

    // region Words
    /**
     * @param typed what a click types
     * @param end of the command in the text
     */
    private record Found(String typed, int end) {}

    /** Empty if the server has no such command. */
    private Optional<Found> read(String text, Matcher start, Object[] values) {
        KnownCommands.Place place = this.commands.find(start.group(1)).orElse(null);
        if (place == null && this.commands.isReady()) return Optional.empty();
        // Then every word is part of it, for example the name of a warp
        boolean isAlone = start.start() == 0 && at(ONLY, text, start.end()).matches();
        StringBuilder typed = new StringBuilder(start.group());
        boolean isComplete = true;
        int end = start.end();
        while (end < text.length()) {
            Matcher value = at(VALUE, text, end);
            Matcher word = at(WORD, text, end);
            Matcher choice = at(CHOICE, text, end);
            if (word.lookingAt()) {
                Optional<KnownCommands.Place> next = next(place, word.group(1), isAlone);
                if (next.isEmpty() && (!isAlone || this.commands.isReady())) break;
                if (isComplete) typed.append(word.group());
                place = next.orElse(null);
                end = word.end();
            } else if (value.lookingAt()) {
                String filled = safe(values, Integer.parseInt(value.group(1)));
                if (filled == null) isComplete = stop(typed, isComplete);
                else if (isComplete) typed.append(' ').append(filled);
                place = choice(place);
                end = value.end();
            } else if (choice.lookingAt()) {
                isComplete = stop(typed, isComplete);
                place = choice(place);
                end = choice.end();
            } else {
                break;
            }
        }
        return Optional.of(new Found(typed.toString(), end));
    }

    /** The player goes on from here. */
    private static boolean stop(StringBuilder typed, boolean isComplete) {
        if (isComplete) typed.append(' ');
        return false;
    }

    /** @param isAlone whether it may also be an example for an argument */
    private static Optional<KnownCommands.Place> next(
            KnownCommands.@Nullable Place place, String word, boolean isAlone) {
        if (place == null) return Optional.empty();
        return place.word(word).or(() -> isAlone ? place.argument() : Optional.empty());
    }

    private static KnownCommands.@Nullable Place choice(KnownCommands.@Nullable Place place) {
        return place == null ? null : place.choice().orElse(null);
    }

    private static Matcher at(Pattern pattern, String text, int from) {
        return pattern.matcher(text).region(from, text.length()).useTransparentBounds(true);
    }

    /** @return null for everything a player could have written himself */
    private static @Nullable String safe(Object[] values, int index) {
        if (index >= values.length) return null;
        String text = values[index] instanceof ComponentLike component
                ? PlainTextComponentSerializer.plainText().serialize(component.asComponent())
                : String.valueOf(values[index]);
        return SAFE.matcher(text).matches() ? text : null;
    }
    // endregion
}
