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
package de.datenente.cyberente.servertest;

import io.papermc.paper.threadedregions.scheduler.EntityScheduler;
import io.papermc.paper.threadedregions.scheduler.GlobalRegionScheduler;
import io.papermc.paper.threadedregions.scheduler.ScheduledTask;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import net.kyori.adventure.audience.Audience;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.ComponentLike;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

/**
 * A player without a client who remembers what he is shown and clicks on it, for menus. Knows only what menus need. The
 * same class is in all plugins that test menus.
 */
final class FakePlayer implements InvocationHandler {

    /** Paper takes new callbacks over at the end of the tick. */
    private static final long CALLBACK_MILLIS = 250L;

    private final Plugin plugin;
    private final UUID id = UUID.randomUUID();
    private final Player player = proxy(Player.class, this);
    private final PersistentDataContainer data =
            ItemStack.of(Material.STONE).getItemMeta().getPersistentDataContainer();
    private final List<Component> messages = new CopyOnWriteArrayList<>();
    /** What a test needs besides menus, by the name of the method. */
    private final Map<String, Function<Object[], @Nullable Object>> answers = new ConcurrentHashMap<>();

    private volatile String brand = "vanilla";
    private volatile Set<String> channels = Set.of();
    private volatile String modMessage = "";
    private volatile int dialogs;
    private volatile @Nullable Inventory chest;
    private volatile @Nullable Component displayName;
    private volatile @Nullable Component listName;

    FakePlayer(Plugin plugin) {
        this.plugin = plugin;
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(FakePlayer.class.getClassLoader(), new Class<?>[] {type}, handler);
    }

    @Override
    public @Nullable Object invoke(Object proxy, Method method, Object @Nullable [] args) {
        Function<Object[], @Nullable Object> answer = this.answers.get(method.getName());
        if (answer != null) return answer.apply(args == null ? new Object[0] : args);
        switch (method.getName()) {
            case "getUniqueId" -> {
                return this.id;
            }
            case "getName", "toString" -> {
                return "Fake";
            }
            case "hashCode" -> {
                return this.id.hashCode();
            }
            case "equals" -> {
                return args[0] == proxy;
            }
            case "getClientBrandName" -> {
                return this.brand;
            }
            case "getPersistentDataContainer" -> {
                return this.data;
            }
            case "hasPermission" -> {
                return true;
            }
            case "getScheduler" -> {
                return proxy(EntityScheduler.class, this::schedule);
            }
            case "getListeningPluginChannels" -> {
                return this.channels;
            }
            case "sendPluginMessage" -> this.modMessage = new String((byte[]) args[2], StandardCharsets.UTF_8);
            case "getWorld" -> {
                return this.plugin.getServer().getWorlds().getFirst();
            }
            case "isDead" -> {
                return false;
            }
            case "sendMessage" -> this.messages.add(((ComponentLike) args[0]).asComponent());
            case "showDialog" -> this.dialogs++;
            case "openInventory" -> {
                this.chest = (Inventory) args[0];
                return view();
            }
            case "closeInventory" -> this.chest = null;
            // Without the resource pack
            case "closeDialog", "getResourcePackStatus" -> {}
            case "displayName" -> this.displayName = (Component) args[0];
            case "playerListName" -> this.listName = (Component) args[0];
            case "getOpenInventory" -> {
                return view();
            }
            default -> throw new UnsupportedOperationException(method.toString());
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private Object schedule(Object proxy, Method method, Object[] args) {
        GlobalRegionScheduler scheduler = this.plugin.getServer().getGlobalRegionScheduler();
        Consumer<ScheduledTask> task = (Consumer<ScheduledTask>) args[1];
        return switch (method.getName()) {
            case "run" -> scheduler.run((Plugin) args[0], task);
            case "runDelayed" -> scheduler.runDelayed((Plugin) args[0], task, (long) args[3]);
            default -> throw new UnsupportedOperationException(method.toString());
        };
    }

    private InventoryView view() {
        return proxy(InventoryView.class, (proxy, method, args) -> switch (method.getName()) {
            case "getTopInventory", "getInventory" -> this.chest;
            case "getPlayer" -> this.player;
            case "convertSlot" -> args[0];
            case "getItem" -> this.chest == null ? null : this.chest.getItem((int) args[0]);
            default -> throw new UnsupportedOperationException(method.toString());
        });
    }

    Player player() {
        return this.player;
    }

    /** From now on this method does something, or something else. */
    void answer(String method, Function<Object[], @Nullable Object> answer) {
        this.answers.put(method, answer);
    }

    void joinWith(String clientBrand) {
        this.brand = clientBrand;
    }

    /** As a client with a mod that listens to these channels. */
    void listenTo(String... channels) {
        this.channels = Set.of(channels);
    }

    /** The last message to the mod. */
    String modMessage() {
        return this.modMessage;
    }

    /** What a plugin set for the chat, or null. */
    @Nullable Component displayName() {
        return this.displayName;
    }

    /** What a plugin set for the tab list, or null. */
    @Nullable Component listName() {
        return this.listName;
    }

    /** How many dialogs he was shown. */
    int dialogs() {
        return this.dialogs;
    }

    /** How many messages he got. */
    int messages() {
        return this.messages.size();
    }

    /** Whether a message says this. */
    boolean heard(String words) {
        return this.messages.stream().anyMatch(message -> plain(message).contains(words));
    }

    /** The last message, as he reads it. */
    String lastMessage() {
        return this.messages.isEmpty() ? "" : plain(this.messages.getLast());
    }

    /** Names of the items in the open chest, or an empty text. */
    /** The chest the player looks into, or null. */
    @Nullable Inventory openChest() {
        return this.chest;
    }

    String chest() {
        Inventory open = this.chest;
        if (open == null) return "";
        StringBuilder names = new StringBuilder();
        for (ItemStack item : open.getContents()) {
            if (item != null) names.append(plain(item.effectiveName())).append('\n');
        }
        return names.toString();
    }

    static String plain(Component text) {
        return PlainTextComponentSerializer.plainText().serialize(text);
    }

    // region Clicks
    /** Clicks on the item in the open chest. On the server. */
    void clickItem(String name) {
        Inventory open = this.chest;
        if (open == null) throw new AssertionError("no chest");
        for (int slot = 0; slot < open.getSize(); slot++) {
            ItemStack item = open.getItem(slot);
            if (item == null || !plain(item.effectiveName()).contains(name)) continue;
            InventoryClickEvent click = new InventoryClickEvent(
                    view(), InventoryType.SlotType.CONTAINER, slot, ClickType.LEFT, InventoryAction.PICKUP_ALL);
            if (click.callEvent()) throw new AssertionError("the item can be taken");
            return;
        }
        throw new AssertionError("no item " + name + " in " + chest());
    }

    /** What the client sends when he clicks on the line in the last list. */
    ClickEvent<?> line(String label) {
        ClickEvent<?> click = find(this.messages.getLast(), label);
        if (click == null) throw new AssertionError("no line " + label + " in " + lastMessage());
        return click;
    }

    private static @Nullable ClickEvent<?> find(Component text, String label) {
        if (text.clickEvent() != null && plain(text).contains(label)) return text.clickEvent();
        for (Component child : text.children()) {
            ClickEvent<?> found = find(child, label);
            if (found != null) return found;
        }
        return null;
    }

    /** Not on the server: waits until the callback is known. There is no API to run it, so this is what Paper does. */
    void click(ClickEvent<?> event) throws Exception {
        TimeUnit.MILLISECONDS.sleep(CALLBACK_MILLIS);
        String content = ((ClickEvent.Payload.Custom) event.payload()).nbt().string();
        int[] parts = Pattern.compile("-?\\d+")
                .matcher(content)
                .results()
                .map(MatchResult::group)
                .mapToInt(Integer::parseInt)
                .toArray();
        ByteBuffer bytes = ByteBuffer.allocate(Long.BYTES * 2);
        for (int part : parts) bytes.putInt(part);
        UUID callback = new UUID(bytes.flip().getLong(), bytes.getLong());
        Object manager = Class.forName("io.papermc.paper.adventure.providers.ClickCallbackProviderImpl")
                .getField("ADVENTURE_CLICK_MANAGER")
                .get(null);
        Method run = manager.getClass()
                .getSuperclass()
                .getDeclaredMethod("tryConsumeCallback", Object.class, Consumer.class);
        run.setAccessible(true);
        Consumer<ClickCallback<Audience>> consumer = found -> found.accept(this.player);
        run.invoke(manager, callback, consumer);
    }
    // endregion
}
