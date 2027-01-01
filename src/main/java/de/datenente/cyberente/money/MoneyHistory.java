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
package de.datenente.cyberente.money;

import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.modes.PlayMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.hibernate.Session;
import org.jspecify.annotations.Nullable;

/**
 * Reads {@code money_log} for one player. Which rows belong to a page is decided in the indexes of payer and receiver
 * alone, both are in the order of the ids; only the few rows of the page itself are read.
 */
final class MoneyHistory {

    /** Bank moves have the player on both sides, UNION counts them once. */
    private static final String COUNT = "SELECT COUNT(*) FROM (SELECT id FROM money_log WHERE payer = :player"
            + " UNION SELECT id FROM money_log WHERE receiver = :player) own";

    private static final String IDS = "(SELECT id FROM money_log WHERE payer = :player ORDER BY id DESC LIMIT :last)"
            + " UNION (SELECT id FROM money_log WHERE receiver = :player ORDER BY id DESC LIMIT :last)"
            + " ORDER BY id DESC LIMIT :size OFFSET :first";

    private final MoneyTransactions transactions;

    MoneyHistory(PluginDatabase database) {
        this.transactions = new MoneyTransactions(database);
    }

    /**
     * @param wanted from 1; one that does not exist becomes the nearest
     * @param size bookings on a page
     */
    CompletableFuture<HistoryPage> page(UUID player, int wanted, int size) {
        return this.transactions.run("read the bookings of " + player, session -> read(session, player, wanted, size));
    }

    private static HistoryPage read(Session session, UUID player, int wanted, int size) {
        String id = player.toString();
        long count = session.createNativeQuery(COUNT, Long.class)
                .setParameter("player", id)
                .getSingleResult();
        int pages = HistoryPage.pages(count, size);
        int number = HistoryPage.nearest(wanted, pages);
        if (count == 0) return new HistoryPage(List.of(), number, pages);
        List<SQLMoneyBooking> rows = rows(session, id, (number - 1L) * size, size);
        Map<String, String> names = names(session, id, rows);
        return new HistoryPage(rows.stream().map(row -> entry(id, row, names)).toList(), number, pages);
    }

    private static List<SQLMoneyBooking> rows(Session session, String player, long first, int size) {
        List<Long> ids = session.createNativeQuery(IDS, Long.class)
                .setParameter("player", player)
                .setParameter("last", first + size)
                .setParameter("size", size)
                .setParameter("first", first)
                .getResultList();
        return session.createSelectionQuery(
                        "from SQLMoneyBooking b where b.id in (:ids) order by b.id desc", SQLMoneyBooking.class)
                .setParameterList("ids", ids)
                .getResultList();
    }

    /** Last known names of the others by their id; those without one are missing. */
    private static Map<String, String> names(Session session, String player, List<SQLMoneyBooking> rows) {
        List<String> others = rows.stream()
                .map(row -> other(player, row))
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<String, String> names = new HashMap<>();
        if (others.isEmpty()) return names;
        session.createSelectionQuery(
                        "from SQLMoneyAccount a where a.playerUuid in (:others) and a.name is not null",
                        SQLMoneyAccount.class)
                .setParameterList("others", others)
                .getResultList()
                .forEach(account -> names.put(account.getPlayerUuid(), account.getName()));
        return names;
    }

    private static @Nullable String other(String player, SQLMoneyBooking row) {
        String other = player.equals(row.getPayer()) ? row.getReceiver() : row.getPayer();
        return player.equals(other) ? null : other;
    }

    private static HistoryEntry entry(String player, SQLMoneyBooking row, Map<String, String> names) {
        boolean isPayer = player.equals(row.getPayer());
        boolean ownMove = isPayer && player.equals(row.getReceiver());
        // The payer of a move from the bank is the bank, see MoneyDatabase#moveFromBank
        boolean incoming = ownMove ? row.getReason().equals(MoneyDatabase.FROM_BANK) : !isPayer;
        Long balance = incoming ? row.getReceiverBalance() : row.getPayerBalance();
        Long bank = incoming ? row.getPayerBalance() : row.getReceiverBalance();
        String other = other(player, row);
        return new HistoryEntry(
                incoming,
                row.getAmount(),
                balance,
                ownMove ? bank : null,
                row.getReason(),
                row.getServer(),
                row.getPlayMode() == null ? null : new PlayMode(row.getPlayMode()),
                row.getCreated(),
                other == null ? null : UUID.fromString(other),
                other == null ? null : names.get(other));
    }
}
