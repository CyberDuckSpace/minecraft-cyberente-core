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
package de.datenente.cyberente.npc;

import de.datenente.cyberente.scheduler.TaskHandle;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import io.papermc.paper.entity.LookAnchor;
import java.time.Duration;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Mannequin;
import org.bukkit.entity.Player;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ColorableArmorMeta;
import org.bukkit.inventory.meta.trim.ArmorTrim;
import org.bukkit.inventory.meta.trim.TrimMaterial;
import org.bukkit.inventory.meta.trim.TrimPattern;
import org.jspecify.annotations.Nullable;

/**
 * The life of one NPC while its chunk is loaded: it stays at its place, looks at who comes close and greets them. Runs on
 * the thread of the NPC.
 */
final class NpcLife implements Consumer<TaskHandle> {

    static final long PERIOD_TICKS = 5;

    private static final double PLACE_TOLERANCE_SQUARED = 0.0001;

    /** From here it looks at players, and from here it greets them. */
    private static final double LOOK_DISTANCE = 8;

    private static final double GREET_DISTANCE = 5;

    /** Who walks around next to it is not greeted again and again. */
    private static final Duration GREET_AGAIN = Duration.ofMinutes(5);

    private static final NpcSkin SKIN_WITH_CLOTHES = NpcSkin.KAI;

    private final Mannequin npc;
    private final String job;
    private final NpcRole role;
    private final Location home;
    private final Map<UUID, Long> greeted = new HashMap<>();
    private @Nullable NpcLook shown;

    /** @param home where it stands and looks when nobody is there */
    NpcLife(Mannequin npc, String job, NpcRole role, Location home) {
        this.npc = npc;
        this.job = job;
        this.role = role;
        this.home = home;
    }

    @Override
    public void accept(TaskHandle task) {
        Location now = this.npc.getLocation();
        if (now.distanceSquared(this.home) > PLACE_TOLERANCE_SQUARED) this.npc.teleportAsync(this.home);
        NpcLook look = this.role.look(this.job);
        if (!look.equals(this.shown)) dress(look);
        List<Player> near = near(now);
        if (near.isEmpty()) this.npc.setRotation(this.home.getYaw(), 0);
        else this.npc.lookAt(near.getFirst().getEyeLocation(), LookAnchor.EYES);
        greet(near, now);
    }

    /** The nearest one first. */
    private List<Player> near(Location now) {
        return this.npc.getNearbyEntities(LOOK_DISTANCE, LOOK_DISTANCE, LOOK_DISTANCE).stream()
                .filter(Player.class::isInstance)
                .map(Player.class::cast)
                .filter(player -> player.getGameMode() != GameMode.SPECTATOR && this.role.sees(player))
                .sorted(Comparator.comparingDouble(
                        player -> player.getLocation().distanceSquared(now)))
                .toList();
    }

    private void greet(List<Player> near, Location now) {
        long time = System.nanoTime();
        this.greeted.values().removeIf(since -> time - since > GREET_AGAIN.toNanos());
        for (Player player : near) {
            if (this.greeted.containsKey(player.getUniqueId())) continue;
            if (player.getLocation().distanceSquared(now) > GREET_DISTANCE * GREET_DISTANCE) continue;
            Optional<Component> greeting = this.role.greeting(player, this.job);
            if (greeting.isEmpty()) continue;
            this.greeted.put(player.getUniqueId(), time);
            player.sendMessage(greeting.get());
            this.npc.swingMainHand();
        }
    }

    // region Look
    private void dress(NpcLook look) {
        boolean change = this.shown == null ? look.hasOutfit() : !look.hasOutfitOf(this.shown);
        this.shown = look;
        this.npc.customName(look.name());
        this.npc.setCustomNameVisible(true);
        this.npc.setDescription(look.description());
        if (!change) return;
        this.npc.setProfile(look.hasOutfit() ? profile(look) : Mannequin.defaultProfile());
        EntityEquipment equipment = this.npc.getEquipment();
        equipment.clear();
        if (look.color() == null) return;
        equipment.setChestplate(clothing(Material.LEATHER_CHESTPLATE, look.color()));
        equipment.setLeggings(clothing(Material.LEATHER_LEGGINGS, look.color()));
        equipment.setBoots(clothing(Material.LEATHER_BOOTS, look.color()));
        equipment.setItemInMainHand(ItemStack.of(Material.COMPASS));
    }

    private static ResolvableProfile profile(NpcLook look) {
        NpcSkin skin = look.skin() == null ? SKIN_WITH_CLOTHES : look.skin();
        return ResolvableProfile.resolvableProfile()
                .skinPatch(patch -> patch.body(skin.texture()).model(skin.model()))
                .build();
    }

    private static ItemStack clothing(Material material, Color color) {
        ItemStack item = ItemStack.of(material);
        item.editMeta(ColorableArmorMeta.class, meta -> {
            meta.setColor(color);
            meta.setTrim(new ArmorTrim(TrimMaterial.QUARTZ, TrimPattern.FLOW));
        });
        return item;
    }
    // endregion
}
