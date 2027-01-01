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
package de.datenente.cyberente.hibernate.database;

import de.datenente.cyberente.hibernate.mappings.SQLInventoryCopy;
import de.datenente.cyberente.hibernate.mappings.SQLInventoryEdit;
import de.datenente.cyberente.inventories.EditState;
import de.datenente.cyberente.inventories.EditStore;
import de.datenente.cyberente.inventories.InventoryCopy;
import de.datenente.cyberente.inventories.InventoryEdit;
import de.datenente.cyberente.inventories.StoredEdit;
import de.datenente.cyberente.modes.PlayMode;
import de.datenente.cyberente.utils.hibernate.HibernateConnection;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.Session;

/** Copies of the inventories and the changes from {@code /player}. Blocks like {@link GroupInventoryDatabase}. */
public class InventoryEditDatabase implements EditStore {

    private static final String PLAYER = "playerUuid";
    private static final String STATE = "state";

    private static final String SCOPE = "scope";

    private final HibernateConnection hibernateConnection;
    /** Key of the inventories this one works on (ADR-074). */
    private final String scope;

    public InventoryEditDatabase(HibernateConnection hibernateConnection, String scope) {
        this.hibernateConnection = hibernateConnection;
        this.scope = scope;
        this.hibernateConnection.addAnnotatedClass(SQLInventoryCopy.class);
        this.hibernateConnection.addAnnotatedClass(SQLInventoryEdit.class);
    }

    /** The same for the inventories under another key, those of another server. */
    public InventoryEditDatabase withScope(String otherScope) {
        return new InventoryEditDatabase(this.hibernateConnection, otherScope);
    }

    @Override
    public void saveCopy(InventoryCopy copy) {
        this.hibernateConnection.inTransaction(session -> {
            Optional<SQLInventoryCopy> stored = findCopy(session, copy.player());
            SQLInventoryCopy row = stored.orElseGet(SQLInventoryCopy::new);
            row.setScope(this.scope);
            row.setPlayerUuid(copy.player().toString());
            row.setGroupName(copy.group());
            row.setContents(copy.contents());
            row.setEnderChest(copy.enderChest());
            row.setEnderChestMode(copy.mode().stored());
            row.setCopiedAt(copy.copiedAt());
            // A stored row is managed and flushed on commit
            if (stored.isEmpty()) session.persist(row);
        });
    }

    @Override
    public Optional<InventoryCopy> copy(UUID player) {
        return this.hibernateConnection.fromTransaction(session -> findCopy(session, player)
                .map(row -> new InventoryCopy(
                        player,
                        row.getGroupName(),
                        row.getContents(),
                        row.getEnderChest(),
                        PlayMode.ofStored(row.getEnderChestMode()),
                        row.getCopiedAt())));
    }

    @Override
    public List<StoredEdit> pending(UUID player) {
        return this.hibernateConnection.fromTransaction(session -> findPending(session, player).stream()
                .map(InventoryEditDatabase::toStored)
                .toList());
    }

    @Override
    public void add(InventoryEdit edit, EditState state) {
        this.hibernateConnection.inTransaction(session -> session.persist(toRow(edit, state)));
    }

    @Override
    public boolean addPending(InventoryEdit edit, Seen seen, UUID request) {
        return this.hibernateConnection.fromTransaction(session -> {
            if (isStored(session, request)) return true;
            long copiedAt = findCopy(session, edit.player())
                    .map(SQLInventoryCopy::getCopiedAt)
                    .orElse(0L);
            List<SQLInventoryEdit> pending = findPending(session, edit.player());
            long lastEdit = pending.isEmpty() ? 0 : pending.getLast().getId();
            if (!seen.equals(new Seen(copiedAt, lastEdit))) return false;
            SQLInventoryEdit row = toRow(edit, EditState.PENDING);
            row.setRequest(request.toString());
            session.persist(row);
            return true;
        });
    }

    @Override
    public boolean isStored(UUID request) {
        return this.hibernateConnection.fromTransaction(session -> isStored(session, request));
    }

    @Override
    public boolean isConnected() {
        return this.hibernateConnection.isConnected();
    }

    @Override
    public boolean isClosed() {
        return this.hibernateConnection.isClosed();
    }

    @Override
    public void finish(Collection<Long> edits, EditState state) {
        if (edits.isEmpty()) return;
        this.hibernateConnection.inTransaction(session -> session.createMutationQuery(
                        "update SQLInventoryEdit e set e.state = :state, e.updated = :updated where e.id in (:ids)")
                .setParameter(STATE, state)
                .setParameter("updated", LocalDateTime.now())
                .setParameterList("ids", edits)
                .executeUpdate());
    }

    @Override
    public List<StoredEdit> log(UUID player, int first, int limit) {
        return this.hibernateConnection.fromTransaction(session -> session
                .createNamedQuery(SQLInventoryEdit.HQL_GET_NEWEST_BY_PLAYER, SQLInventoryEdit.class)
                .setParameter(SCOPE, this.scope)
                .setParameter(PLAYER, player.toString())
                .setFirstResult(first)
                .setMaxResults(limit)
                .getResultList()
                .stream()
                .map(InventoryEditDatabase::toStored)
                .toList());
    }

    private Optional<SQLInventoryCopy> findCopy(Session session, UUID player) {
        return session.createNamedQuery(SQLInventoryCopy.HQL_GET_BY_PLAYER_UUID, SQLInventoryCopy.class)
                .setParameter(SCOPE, this.scope)
                .setParameter(PLAYER, player.toString())
                .uniqueResultOptional();
    }

    private static boolean isStored(Session session, UUID request) {
        return session.createNamedQuery(SQLInventoryEdit.HQL_COUNT_BY_REQUEST, Long.class)
                        .setParameter("request", request.toString())
                        .getSingleResult()
                > 0;
    }

    private List<SQLInventoryEdit> findPending(Session session, UUID player) {
        return session.createNamedQuery(SQLInventoryEdit.HQL_GET_BY_PLAYER_AND_STATE, SQLInventoryEdit.class)
                .setParameter(SCOPE, this.scope)
                .setParameter(PLAYER, player.toString())
                .setParameter(STATE, EditState.PENDING)
                .getResultList();
    }

    private SQLInventoryEdit toRow(InventoryEdit edit, EditState state) {
        SQLInventoryEdit row = new SQLInventoryEdit();
        row.setScope(this.scope);
        row.setPlayerUuid(edit.player().toString());
        row.setEditor(edit.editor());
        row.setContainer(edit.container());
        row.setGroupName(edit.group());
        row.setSlot(edit.slot());
        row.setItemBefore(edit.before());
        row.setItemAfter(edit.after());
        row.setState(state);
        return row;
    }

    private static StoredEdit toStored(SQLInventoryEdit row) {
        InventoryEdit edit = new InventoryEdit(
                UUID.fromString(row.getPlayerUuid()),
                row.getEditor(),
                row.getContainer(),
                row.getGroupName(),
                row.getSlot(),
                row.getItemBefore(),
                row.getItemAfter());
        return new StoredEdit(row.getId(), edit, row.getState(), row.getCreated());
    }
}
