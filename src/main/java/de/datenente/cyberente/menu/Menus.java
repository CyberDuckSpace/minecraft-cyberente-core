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

import de.datenente.cyberente.menu.Menu.Kind;
import de.datenente.cyberente.menu.MenuIcons.Viewer;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.jspecify.annotations.Nullable;

/**
 * Shows a {@link Menu} the way the player chose in {@code /settings} ({@link MenuStyle}): as dialog (on Bedrock a form),
 * as chest or as list in the chat. The same for all plugins of CyberEnte; none builds windows of its own.
 *
 * <pre>{@code
 * menus.show(player, Menu.list(messages.text(TITLE))
 *         .text(messages.text(PRICES))
 *         .button(MenuEntry.of(messages.text(BUY), Material.EMERALD, this::buy))
 *         .button(MenuEntry.of(messages.text(SELL), Material.GOLD_INGOT, this::sell))
 *         .back(this::openMainMenu)
 *         .build());
 * }</pre>
 *
 * <ul>
 *   <li>Build the menu again on every open, on the player's thread.
 *   <li>A click runs on the player's thread and works once, for 10 minutes. The menu is gone after it; to keep it open,
 *       show it again at the end of the click.
 *   <li>In the chat the other buttons are still there after a click. So check on each click whether it is still allowed.
 *   <li>A menu with inputs or a long text is always a dialog.
 *   <li>The core adds what every menu needs: the way back or a button to close at the bottom, pages for a long list, the
 *       search ({@link Menu.Builder#searchable}) and the mark of what is chosen ({@link MenuEntry#withChosen}).
 * </ul>
 */
public final class Menus {

    /** Clicks do nothing after this time; the menu is built again on every open. */
    private static final Duration CALLBACK_LIFETIME = Duration.ofMinutes(10);

    /** The text field of the search. */
    private static final String SEARCH = "search";

    private static final int MAX_SEARCH = 40;

    private final TaskScheduler scheduler;
    private final Messages messages;

    /** The look for players who have not chosen one. */
    private final MenuStyle usual;

    /** Null for menus that look like the standard. */
    private final @Nullable MenuArea area;

    public Menus(TaskScheduler scheduler, Messages messages) {
        this(scheduler, messages, MenuStyle.DIALOG);
    }

    /** @param usual the look for Java players who have not chosen one in {@code /settings} */
    public Menus(TaskScheduler scheduler, Messages messages, MenuStyle usual) {
        this(scheduler, messages, usual, null);
    }

    private Menus(TaskScheduler scheduler, Messages messages, MenuStyle usual, @Nullable MenuArea area) {
        this.scheduler = scheduler;
        this.messages = messages;
        this.usual = usual;
        this.area = area;
    }

    /** Handles the clicks in menus shown as chest; to be registered once, by Core. */
    public static Listener chestClicks() {
        return new ChestMenu.Clicks();
    }

    /** The same, but in the style the player chose for this area. */
    public Menus in(MenuArea area) {
        return new Menus(this.scheduler, this.messages, this.usual, area);
    }

    private MenuStyle styleOf(Player player) {
        return this.area == null ? MenuStyle.of(player, this.usual) : this.area.menuStyleOf(player, this.usual);
    }

    /** A button works once. */
    static ClickCallback.Options clickOptions() {
        return ClickCallback.Options.builder()
                .uses(1)
                .lifetime(CALLBACK_LIFETIME)
                .build();
    }

    /** An exit that leads to the menu before; {@link Menu.Builder#back} is shorter. */
    public MenuEntry back(Consumer<Player> to) {
        return MenuEntry.of(this.messages.text("menu.back"), Material.ARROW, to);
    }

    /** Lists have it by themselves; for a page. */
    public MenuEntry close() {
        return MenuEntry.closing(this.messages.text("menu.close"));
    }

    public void show(Player player, Menu menu) {
        if (menu.kind() == Kind.LIST && menu.buttons().isEmpty() && menu.tabs().isEmpty()) {
            this.messages.send(player, "menu.empty");
            return;
        }
        if (!showSimple(player, menu)) {
            ChestMenu.close(player);
            new DialogMenu(this.scheduler).show(player, page(menu, DialogMenu.PAGE));
        }
    }

    /** @return false if this menu has to be a dialog */
    boolean showSimple(Player player, Menu menu) {
        if (!menu.inputs().isEmpty() || menu.kind() == Kind.TEXT) return false;
        return switch (styleOf(player)) {
            case DIALOG -> false;
            case CHEST -> {
                MenuPage page = page(menu, ChestLayout.perPage(searched(menu).size()));
                new ChestMenu(this.scheduler, page, page.exit() == null ? close() : page.exit()).open(player);
                yield true;
            }
            case CHAT -> {
                ChestMenu.close(player);
                player.sendMessage(
                        new ChatMenu(this.scheduler, this.messages).text(page(menu, ChatMenu.PAGE), Viewer.of(player)));
                yield true;
            }
        };
    }

    // region Pages
    private MenuPage page(Menu menu, int perPage) {
        MenuPlace place = menu.place();
        List<MenuEntry> found =
                place.search().isEmpty() ? menu.buttons() : MenuPage.matching(searched(menu), place.search());
        int pages = MenuPage.pages(found.size(), perPage);
        // The list may have become shorter
        int page = Math.clamp(place.page(), 0, pages - 1);
        List<Component> texts = new ArrayList<>(menu.texts());
        if (found.isEmpty() && !menu.buttons().isEmpty()) texts.add(this.messages.text("menu.search.none"));
        return new MenuPage(
                menu.kind(),
                menu.title(),
                texts,
                menu.inputs(),
                marked(menu.tabs()),
                marked(MenuPage.part(found, page, perPage)),
                page == 0 ? null : turn(menu, "menu.previous", page - 1, pages),
                search(menu),
                page == pages - 1 ? null : turn(menu, "menu.next", page + 1, pages),
                exit(menu),
                menu.columns(),
                menu.staysOpen());
    }

    private List<MenuEntry> marked(List<MenuEntry> buttons) {
        return buttons.stream()
                .map(button ->
                        button.chosen() ? button.withLabel(this.messages.text("menu.chosen", button.label())) : button)
                .toList();
    }

    private MenuEntry turn(Menu menu, String key, int page, int pages) {
        return MenuEntry.of(this.messages.text(key, page + 1, pages), MenuEntry.DEFAULT_ICON, player -> {
            menu.place().turnTo(page);
            show(player, menu);
        });
    }

    private @Nullable MenuEntry search(Menu menu) {
        String search = menu.place().search();
        if (!search.isEmpty()) {
            return MenuEntry.of(this.messages.text("menu.search.end", search), Material.SPYGLASS, player -> {
                menu.place().searchFor("");
                show(player, menu);
            });
        }
        if (!menu.searchable() || searched(menu).size() < MenuPage.SEARCH_FROM) return null;
        return MenuEntry.of(this.messages.text("menu.search"), Material.SPYGLASS, player -> ask(player, menu));
    }

    private static List<MenuEntry> searched(Menu menu) {
        return menu.searched().isEmpty() ? menu.buttons() : menu.searched();
    }

    private void ask(Player player, Menu menu) {
        MenuInput input = new MenuInput.Text(SEARCH, this.messages.text("menu.search.input"), MAX_SEARCH);
        MenuEntry start =
                MenuEntry.withAnswers(this.messages.text("menu.search"), Material.SPYGLASS, (clicker, answers) -> {
                    menu.place().searchFor(answers.text(SEARCH).orElse(""));
                    show(clicker, menu);
                });
        show(player, Menu.page(menu.title(), List.of(), List.of(input), start));
    }

    private @Nullable MenuEntry exit(Menu menu) {
        if (menu.exit() != null) return menu.exit();
        if (menu.back() != null) return back(menu.back());
        return menu.kind() == Kind.LIST ? close() : null;
    }
    // endregion
}
