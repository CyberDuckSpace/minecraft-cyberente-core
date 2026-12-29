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

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import org.jspecify.annotations.Nullable;

/**
 * What the mod is told about menus, as JSON. The mod has the same examples in its tests; a message it could not read any
 * more needs a new version in the names of the channels ({@link ModWindows}). New fields do not, it ignores them.
 */
final class ModMessages {

    private static final String TYPE = "type";
    private static final String MENU = "menu";

    /** The item of an icon as compressed NBT. */
    private final Function<MenuIcon, byte[]> items;

    ModMessages(Function<MenuIcon, byte[]> items) {
        this.items = items;
    }

    byte[] close(int number) {
        JsonObject json = new JsonObject();
        json.addProperty(TYPE, "close");
        json.addProperty(MENU, number);
        return bytes(json);
    }

    byte[] open(int number, ModMenu menu) {
        return bytes(json(number, menu));
    }

    private static byte[] bytes(JsonObject json) {
        return json.toString().getBytes(StandardCharsets.UTF_8);
    }

    // region Menu
    private JsonObject json(int number, ModMenu menu) {
        MenuPage page = menu.page();
        List<MenuEntry> numbers = menu.buttons();
        JsonObject json = new JsonObject();
        json.addProperty(TYPE, "open");
        json.addProperty(MENU, number);
        json.addProperty("kind", page.kind().name().toLowerCase(Locale.ROOT));
        json.add("title", text(page.title()));
        json.add("texts", array(page.texts(), ModMessages::text));
        json.add("inputs", array(page.inputs(), ModMessages::input));
        json.add("tabs", array(page.tabs(), tab -> button(tab, numbers)));
        json.add("buttons", array(page.buttons(), button -> button(button, numbers)));
        json.addProperty("columns", page.columns());
        json.addProperty("page", page.number());
        json.addProperty("pages", page.pages());
        add(json, "previous", page.previous(), numbers);
        add(json, "next", page.next(), numbers);
        add(json, "exit", page.exit(), numbers);
        if (menu.search() != null) {
            JsonObject search = button(menu.search().start(), numbers);
            search.add("input", input(menu.search().field()));
            json.add("search", search);
        }
        return json;
    }

    private void add(JsonObject json, String name, @Nullable MenuEntry button, List<MenuEntry> numbers) {
        if (button != null) json.add(name, button(button, numbers));
    }

    private static JsonObject text(Component text) {
        // A plain text is only a string there; the mod reads both, but this way it is always the same
        return GsonComponentSerializer.gson().serializeToTree(text) instanceof JsonObject json ? json : plain(text);
    }

    private static JsonObject plain(Component text) {
        JsonObject json = new JsonObject();
        json.add("text", GsonComponentSerializer.gson().serializeToTree(text));
        return json;
    }

    private static <T> JsonArray array(List<T> list, Function<T, JsonObject> json) {
        JsonArray array = new JsonArray();
        list.stream().map(json).forEach(array::add);
        return array;
    }

    private JsonObject button(MenuEntry button, List<MenuEntry> numbers) {
        JsonObject json = new JsonObject();
        json.addProperty("button", indexOf(button, numbers));
        json.add("label", text(button.label()));
        if (button.hint() != null) json.add("hint", text(button.hint()));
        if (button.hasPicture()) json.add("icon", icon(button.icon()));
        if (button.chosen()) json.addProperty("chosen", true);
        if (button.locked()) json.addProperty("locked", true);
        if (button.onlyCloses()) json.addProperty("closes", true);
        return json;
    }

    /** Two buttons may be equal, but each has its own number. */
    private static int indexOf(MenuEntry button, List<MenuEntry> numbers) {
        for (int i = 0; i < numbers.size(); i++) {
            if (numbers.get(i) == button) return i;
        }
        throw new IllegalArgumentException("Not a button of this menu");
    }

    /** The item of the game is for players without the resource pack. */
    private JsonObject icon(MenuIcon icon) {
        JsonObject json = new JsonObject();
        json.addProperty("item", icon.type().getKey().asString());
        if (icon.like() != null) {
            json.addProperty("data", Base64.getEncoder().encodeToString(this.items.apply(icon)));
        }
        return json;
    }

    private static JsonObject input(MenuInput input) {
        JsonObject json = new JsonObject();
        json.addProperty("key", input.key());
        json.add("label", text(input.label()));
        switch (input) {
            case MenuInput.Text text -> {
                json.addProperty(TYPE, "text");
                json.addProperty("initial", text.initial());
                json.addProperty("max", text.maxLength());
            }
            case MenuInput.Choice choice -> {
                json.addProperty(TYPE, "choice");
                json.addProperty("initial", choice.initial());
                json.add("options", array(choice.options(), option -> {
                    JsonObject one = new JsonObject();
                    one.addProperty("id", option.id());
                    one.add("label", text(option.label()));
                    return one;
                }));
            }
            case MenuInput.Range range -> {
                json.addProperty(TYPE, "range");
                json.addProperty("initial", range.initial());
                json.addProperty("min", range.min());
                json.addProperty("max", range.max());
                json.addProperty("step", range.step());
            }
        }
        return json;
    }
    // endregion
}
