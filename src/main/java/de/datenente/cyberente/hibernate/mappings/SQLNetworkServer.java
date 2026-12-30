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
package de.datenente.cyberente.hibernate.mappings;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * A server of the network. Only describes the table, {@code NetworkDatabase} writes it with SQL: the times have to be
 * those of the database, the clocks of the servers may differ.
 */
@Entity
@Table(name = "network_servers")
public class SQLNetworkServer {

    @Id
    @Column(length = 32)
    String name;

    /** {@code network.server.id}; empty for servers before ADR-074. */
    @Column(nullable = false, columnDefinition = "varchar(36) not null default ''")
    String serverId;

    /** {@code network.server.sync} as JSON. */
    @Column(nullable = false, columnDefinition = "varchar(2000) not null default '{}'")
    String sync;

    /** Changes with every start; tells two servers with the same name apart. */
    @Column(nullable = false, length = 36)
    String instance;

    @Column(nullable = false)
    String host;

    @Column(nullable = false)
    int port;

    @Column(nullable = false)
    String bedrockHost;

    /** 0 = no Bedrock players. */
    @Column(nullable = false)
    int bedrockPort;

    @Column(nullable = false)
    boolean acceptsTransfers;

    @Column(nullable = false)
    int onlinePlayers;

    @Column(nullable = false)
    int maxPlayers;

    /** JSON: name by UUID. Part of the row, so the players of a crashed server vanish with it. */
    @Column(nullable = false, columnDefinition = "mediumtext character set utf8mb4")
    String players;

    /** false after a clean stop. */
    @Column(nullable = false)
    boolean running;

    @Column(nullable = false, columnDefinition = "datetime(3)")
    LocalDateTime lastSeen;
}
