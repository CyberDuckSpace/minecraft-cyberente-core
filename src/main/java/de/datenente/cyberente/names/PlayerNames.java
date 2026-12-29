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
package de.datenente.cyberente.names;

import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.party.Party;
import de.datenente.cyberente.party.PartyMember;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.JoinConfiguration;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;

/**
 * The one place that says how the name of a player looks, for all plugins and from any thread. Use it instead of
 * {@code player.getName()} wherever players read a name:
 *
 * <pre>{@code
 * messages.text(JOINED, names.of(player));                // lists, joins, deaths
 * messages.text(CHAT, names.withParty(player), message);  // chat and tab list
 * }</pre>
 *
 * A name without a style has no color, it takes that of the text around it. The style is saved on this server, so names of
 * players who are not here are plain.
 */
public final class PlayerNames {

    /** The choice of a player who is here, with his name already in that style. */
    private record Known(NameChoice choice, Component name, Optional<NamedTextColor> teamColor) {}

    private final Messages messages;
    private final Predicate<UUID> hidden;
    private final Function<UUID, Optional<Party>> parties;
    private final Map<UUID, Known> known = new ConcurrentHashMap<>();

    /**
     * @param hidden whether a player is here, but nobody should know (vanish)
     * @param parties the party of a player
     */
    public PlayerNames(Messages messages, Predicate<UUID> hidden, Function<UUID, Optional<Party>> parties) {
        this.messages = messages;
        this.hidden = hidden;
        this.parties = parties;
    }

    // region For everybody
    /** The name in the style of the player. */
    public Component of(Player player) {
        return styled(player.getUniqueId()).orElseGet(() -> Component.text(player.getName()));
    }

    /**
     * The same for a player who may be offline or on another server; then the name is plain. That of a hidden player too: his
     * style would tell that he is here.
     */
    public Component of(UUID player, String name) {
        return this.hidden.test(player) ? Component.text(name) : styled(player).orElseGet(() -> Component.text(name));
    }

    /** The name with a small mark if the player is in a party: hover shows who, a click opens the own {@code /party}. */
    public Component withParty(Player player) {
        Component name = of(player);
        return partyMark(player.getUniqueId())
                .map(mark -> (Component) Component.textOfChildren(name, Component.space(), mark))
                .orElse(name);
    }
    // endregion

    // region For this package
    /** Empty if the player is not here or has the usual look. */
    Optional<Component> styled(UUID player) {
        return Optional.ofNullable(this.known.get(player))
                .filter(entry -> entry.choice().style() != null)
                .map(Known::name);
    }

    /** For the name above the head. */
    Optional<NamedTextColor> teamColor(UUID player) {
        return Optional.ofNullable(this.known.get(player)).flatMap(Known::teamColor);
    }

    /** Whether the name looks different from the plain one. */
    boolean isSpecial(UUID player) {
        return styled(player).isPresent() || partyMark(player).isPresent();
    }

    NameChoice choice(UUID player) {
        Known entry = this.known.get(player);
        return entry == null ? NameChoice.DEFAULT : entry.choice();
    }

    /** From now on the player is known with this choice. */
    void remember(Player player, NameChoice choice) {
        String name = player.getName();
        NameStyle style = choice.style();
        Optional<NamedTextColor> styleColor = style == null ? Optional.empty() : style.teamColor(name);
        Known entry = new Known(
                choice,
                style == null ? Component.text(name) : style.on(name),
                Optional.ofNullable(choice.headColor()).or(() -> styleColor));
        this.known.put(player.getUniqueId(), entry);
    }

    void forget(UUID player) {
        this.known.remove(player);
    }
    // endregion

    /** Only for players who are here, unless they hide it. */
    private Optional<Component> partyMark(UUID player) {
        Known entry = this.known.get(player);
        if (entry == null || !entry.choice().showsParty()) return Optional.empty();
        return this.parties.apply(player).map(this::mark);
    }

    private Component mark(Party party) {
        PartyMember leader = party.leader();
        List<Component> others = party.members().stream()
                .filter(member -> !member.id().equals(leader.id()))
                .map(member -> of(member.id(), member.name()))
                .toList();
        Component leaderName = of(leader.id(), leader.name());
        // Whoever has invited somebody is alone at first
        Component hover = others.isEmpty()
                ? this.messages.text("names.party.hover-alone", leaderName)
                : this.messages.text(
                        "names.party.hover", leaderName, Component.join(JoinConfiguration.commas(true), others));
        return this.messages
                .text("names.party.mark")
                .hoverEvent(HoverEvent.showText(hover))
                .clickEvent(ClickEvent.runCommand("/party"));
    }
}
