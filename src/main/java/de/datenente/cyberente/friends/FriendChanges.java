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
package de.datenente.cyberente.friends;

import de.datenente.cyberente.friends.FriendRules.Side;
import de.datenente.cyberente.friends.FriendTables.PlayerRow;
import de.datenente.cyberente.network.Person;
import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import org.hibernate.Session;

/**
 * All changes of friendships. Each is one transaction: lock both players, look at what is in the database now, change it
 * and write the event for the servers. So two servers can change the same friendship at once.
 */
final class FriendChanges {

    private static final String NOWHERE = "";

    private final FriendTables tables;
    /** Name of this server. */
    private final String server;

    FriendChanges(FriendTables tables, String server) {
        this.tables = tables;
        this.server = server;
    }

    // region Players
    /** Locks the player and adds him if he is new. */
    private PlayerRow know(Session session, Person player) {
        Optional<PlayerRow> known = this.tables.lock(session, player.id());
        if (known.isPresent()) return known.get();
        this.tables.addPlayer(session, player);
        this.tables.addEvent(session, FriendEventKind.PLAYER, player.id(), null);
        return this.tables.lock(session, player.id()).orElseThrow();
    }

    /** The same for a player who is here, so his name is the current one. */
    private PlayerRow knowName(Session session, Person player) {
        PlayerRow row = know(session, player);
        if (!row.player().name().equals(player.name())) {
            this.tables.rename(session, player);
            this.tables.addEvent(session, FriendEventKind.PLAYER, player.id(), null);
        }
        return row;
    }

    void set(Session session, Person player, FriendSetting setting, boolean on) {
        Set<FriendSetting> off = EnumSet.noneOf(FriendSetting.class);
        off.addAll(knowName(session, player).player().off());
        if (on) off.remove(setting);
        else off.add(setting);
        this.tables.setSwitchedOff(session, player.id(), off);
        this.tables.addEvent(session, FriendEventKind.PLAYER, player.id(), null);
    }
    // endregion

    // region Come and go
    /**
     * This server starts, or the database is back: forgets who was here before. Tells nobody.
     *
     * @param players everybody who is here, and whether others may see him
     */
    void connected(Session session, Map<Person, Boolean> players) {
        this.tables.clearServer(session, this.server);
        players.forEach((player, visible) -> {
            knowName(session, player);
            if (visible) this.tables.setServer(session, player.id(), this.server);
        });
    }

    /**
     * Tells the friends, unless the player only switched the server.
     *
     * @param visible false for somebody hidden: nobody is told, he is only known then
     * @return when he left the last time, see {@link PlayerRow#leftAt}
     */
    long arrived(Session session, Person player, boolean visible) {
        PlayerRow row = knowName(session, player);
        if (visible) {
            this.tables.setServer(session, player.id(), this.server);
            if (row.server().equals(NOWHERE)) {
                this.tables.addEvent(session, FriendEventKind.ONLINE, player.id(), null);
            }
        }
        return row.leftAt();
    }

    /**
     * The player leaves this server, maybe for another one.
     *
     * @param visible false for somebody hidden: his friends think he is offline already
     */
    boolean leaves(Session session, UUID player, boolean visible) {
        Optional<PlayerRow> row = this.tables.lock(session, player);
        if (row.isEmpty()) return false;
        this.tables.setLeft(session, player);
        if (!visible && row.get().server().equals(this.server)) this.tables.setServer(session, player, NOWHERE);
        return true;
    }

    /** Some time later he did not come back here: tells the friends, unless he is on another server. */
    boolean stayedAway(Session session, UUID player) {
        Optional<PlayerRow> row = this.tables.lock(session, player);
        // Empty: he was hidden for a while and then left like everybody else
        boolean gone = row.map(PlayerRow::server)
                .filter(last -> last.equals(NOWHERE) || last.equals(this.server))
                .isPresent();
        if (!gone) return false;
        this.tables.setServer(session, player, NOWHERE);
        this.tables.addEvent(session, FriendEventKind.OFFLINE, player, null);
        return true;
    }
    // endregion

    // region Requests
    /** Asks, or says yes if the other one has asked already. */
    FriendAnswer add(Session session, Person actor, Person target) {
        if (actor.id().equals(target.id())) return FriendAnswer.SELF;
        lockBoth(session, actor, target);
        Pair pair = Pair.of(actor.id(), target.id());
        Relation relation = this.tables.relation(session, pair).orElse(null);
        Duration age = relation == null ? Duration.ZERO : this.tables.age(session, relation);
        FriendAnswer answer = FriendRules.add(
                actor.id(), target.id(), side(session, actor.id()), side(session, target.id()), relation, age);
        switch (answer) {
            case REQUESTED -> {
                this.tables.setRelation(session, pair, RelationState.REQUESTED, actor.id());
                this.tables.addEvent(session, FriendEventKind.REQUESTED, actor.id(), target.id());
            }
            case FRIENDS -> becomeFriends(session, pair, actor.id(), target.id());
            default -> {}
        }
        return answer;
    }

    /** All rows at once and in their order, then those who are missing. */
    private void lockBoth(Session session, Person actor, Person target) {
        this.tables.lock(session, List.of(actor.id(), target.id()));
        knowName(session, actor);
        know(session, target);
    }

    private Side side(Session session, UUID player) {
        boolean wantsRequests = this.tables
                .lock(session, player)
                .map(PlayerRow::player)
                .filter(found -> found.has(FriendSetting.REQUESTS))
                .isPresent();
        return new Side(
                wantsRequests, this.tables.countFriends(session, player), this.tables.countRequestsOf(session, player));
    }

    private void becomeFriends(Session session, Pair pair, UUID actor, UUID requester) {
        this.tables.setRelation(session, pair, RelationState.FRIENDS, requester);
        this.tables.addEvent(session, FriendEventKind.ACCEPTED, actor, requester);
    }

    FriendAnswer accept(Session session, UUID actor, UUID requester) {
        Optional<Relation> request = lockRelation(session, actor, requester, found -> found.isRequestTo(actor));
        if (request.isEmpty()) return FriendAnswer.NO_REQUEST;
        FriendAnswer answer = FriendRules.accept(side(session, actor), side(session, requester));
        if (answer.worked()) becomeFriends(session, request.get().pair(), actor, requester);
        return answer;
    }

    FriendAnswer deny(Session session, UUID actor, UUID requester) {
        return end(session, actor, requester, RelationState.DENIED, found -> found.isRequestTo(actor));
    }

    /** Takes a request back. */
    FriendAnswer cancel(Session session, UUID actor, UUID target) {
        return end(session, actor, target, RelationState.WITHDRAWN, found -> found.isRequestOf(actor));
    }

    private FriendAnswer end(
            Session session, UUID actor, UUID other, RelationState state, Predicate<Relation> condition) {
        Optional<Relation> request = lockRelation(session, actor, other, condition);
        if (request.isEmpty()) return FriendAnswer.NO_REQUEST;
        this.tables.setRelation(
                session, request.get().pair(), state, request.get().requester());
        this.tables.addEvent(session, FriendEventKind.CHANGED, actor, other);
        return state == RelationState.DENIED ? FriendAnswer.DENIED : FriendAnswer.WITHDRAWN;
    }
    // endregion

    /** The other one is not told. */
    FriendAnswer remove(Session session, UUID actor, UUID friend) {
        Optional<Relation> friendship = lockRelation(session, actor, friend, Relation::isFriendship);
        if (friendship.isEmpty()) return FriendAnswer.NOT_FRIENDS;
        this.tables.removeRelation(session, friendship.get().pair());
        this.tables.addEvent(session, FriendEventKind.CHANGED, actor, friend);
        return FriendAnswer.REMOVED;
    }

    private Optional<Relation> lockRelation(Session session, UUID one, UUID other, Predicate<Relation> condition) {
        this.tables.lock(session, List.of(one, other));
        return this.tables.relation(session, Pair.of(one, other)).filter(condition);
    }

    /** Any number of servers can do that at once, only the first finds something. */
    void tidy(Session session) {
        for (Relation old : this.tables.lockOld(session)) {
            this.tables.removeRelation(session, old.pair());
            this.tables.addEvent(
                    session,
                    FriendEventKind.CHANGED,
                    old.pair().first(),
                    old.pair().second());
        }
    }
}
