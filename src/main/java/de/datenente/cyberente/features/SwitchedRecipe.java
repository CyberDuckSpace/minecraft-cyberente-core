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

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Predicate;
import org.bukkit.Keyed;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.CrafterCraftEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Recipe;
import org.jspecify.annotations.Nullable;

/**
 * An item that can only be crafted while its feature is on. The recipe itself stays registered: adding or removing one
 * while the server runs reloads the recipes and advancements of all players.
 */
public final class SwitchedRecipe implements Listener {

    private final Predicate<Recipe> recipe;
    private final BooleanSupplier enabled;
    private volatile @Nullable List<NamespacedKey> keys;

    /** @param recipe whether it is the recipe of this item */
    public SwitchedRecipe(Predicate<Recipe> recipe, BooleanSupplier enabled) {
        this.recipe = recipe;
        this.enabled = enabled;
    }

    /** The recipe book shows how it is made; vanilla would only do that after the first time. */
    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        List<NamespacedKey> known = keys(player.getServer());
        if (this.enabled.getAsBoolean()) player.discoverRecipes(known);
        else player.undiscoverRecipes(known);
    }

    /** Looked up at the first join: all recipes are registered by then. */
    private List<NamespacedKey> keys(Server server) {
        List<NamespacedKey> found = this.keys;
        if (found == null) {
            found = new ArrayList<>();
            for (Iterator<Recipe> all = server.recipeIterator(); all.hasNext(); ) {
                Recipe each = all.next();
                if (each instanceof Keyed keyed && this.recipe.test(each)) found.add(keyed.getKey());
            }
            this.keys = found;
        }
        return found;
    }

    boolean isBlocked(@Nullable Recipe used) {
        return used != null && !this.enabled.getAsBoolean() && this.recipe.test(used);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPrepare(PrepareItemCraftEvent event) {
        if (isBlocked(event.getRecipe())) event.getInventory().setResult(null);
    }

    /** The item was already in the grid when the feature was switched off. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCraft(CraftItemEvent event) {
        if (isBlocked(event.getRecipe())) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onCrafter(CrafterCraftEvent event) {
        if (isBlocked(event.getRecipe())) event.setCancelled(true);
    }
}
