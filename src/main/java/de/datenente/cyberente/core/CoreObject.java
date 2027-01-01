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
package de.datenente.cyberente.core;

import de.datenente.cyberente.money.MoneySettings;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.Setter;
import org.jspecify.annotations.Nullable;

/**
 * {@code plugins/CyberEnte-Core/config.json}. Gson keeps the defaults for missing keys. A feature without values is a
 * plain switch, one with values a section with {@code enabled}.
 */
@Getter
@Setter
public class CoreObject {
    // Version of the file layout (CoreConfig#CONFIG_VERSION). Not to be changed by hand
    private int configVersion = 0;

    // Playing together, /party; needs the database
    private boolean party = false;
    // Own style of the name and the mark for a party, both in /settings; false = all names are plain
    private boolean names = false;
    // /npc and NPCs that run commands; NPCs that stand already work either way
    private boolean npc = false;
    // Money as an item, /coins withdraw; items that exist can be paid in either way
    private boolean coins = false;
    // Own look of forms for Bedrock players; needs Geyser on this server and the pack that comes with the resource pack
    private boolean bedrockForms = false;

    // Switches that moved to CyberEnte with their features. Never used here, kept until CyberEnte has taken them
    private @Nullable Switch friends;
    private @Nullable Switch blindness;

    // /cyberente restart
    private Restart restart = new Restart();

    // This server, the others and what they share (ADR-074)
    private Network network = new Network();

    // One currency for all servers of the shared database; with the bank each server has its own money
    private Money money = new Money();

    // Own whitelist in the shared database, /whitelist; without the database only OPs get in. Shared with the servers
    // that have "whitelist" in the same group of network.server.sync
    private Switch whitelist = new Switch();

    /** A section that is only switched on or off; also the old layout of the moved switches. */
    @Getter
    @Setter
    public static class Switch {
        private boolean enabled = false;
    }

    /** {@code "money"}. An amount of 0 switches that way of earning off. */
    @Getter
    @Setter
    public static class Money {
        // /coins, /pay and Vault; needs the database
        private boolean enabled = true;
        private String currency = MoneySettings.SPACE_COINS;
        // true: players see a coin instead of the name, false: never. Not in the file: only for Space Coins
        private @Nullable Boolean symbol;
        // Once per player
        private int startingBalance = 100;
        // Once per day and player
        private int dailyReward = 10;
        // Each time a player was active (not AFK) for playtimeMinutes
        private int playtimeReward = 5;
        private int playtimeMinutes = 30;
        // true: each server has its own money, /bank moves it between them. The money from before is on the bank
        private boolean bank = false;
        // Players in /coins top
        private int topLimit = 10;
    }

    /** {@code "network"}. */
    @Getter
    @Setter
    public static class Network {
        // false: this server is on its own, no chat, no list, no /server
        private boolean enabled = false;
        // Database all servers share, e.g. "cyberente_network"; it has to exist. Empty = the own one of database.json
        private String database = "";
        // This server
        private Server server = new Server();
        // The other servers, as they told the network; only to look up, each server decides for itself
        private List<OtherServer> servers = new ArrayList<>();
    }

    /** {@code network.server}: everything about this server. */
    @Getter
    @Setter
    public static class Server {
        // Name in the list and for /server; each server needs its own
        private String name = "server";
        // Made at the first start, never to be changed: the data of this server is saved under it
        private String id = "";
        // Address Java players use from outside, for the switch to this server. Empty = nobody can switch here
        private JavaAddress java = new JavaAddress();
        // The same for Bedrock players (Geyser). Empty = the same host; port 0 = no Bedrock players
        private BedrockAddress bedrock = new BedrockAddress();
        private Features features = new Features();
        // Group → kinds of data saved in that group; what is in no group belongs to this server alone
        private Map<String, List<String>> sync = new LinkedHashMap<>(Map.of(
                CoreConfigUpgrade.BANK, List.of(CoreConfigUpgrade.BANK),
                CoreConfigUpgrade.WHITELIST, List.of(CoreConfigUpgrade.WHITELIST)));
    }

    /** {@code network.servers}: another server. */
    @Getter
    @Setter
    public static class OtherServer {
        private String name = "";
        private String id = "";
        private Map<String, List<String>> sync = new LinkedHashMap<>();
    }

    /** {@code host} and {@code port}. */
    @Getter
    @Setter
    public static class Address {
        private String host = "";
        private int port;
    }

    /** {@code network.server.java}. */
    public static class JavaAddress extends Address {
        public JavaAddress() {
            setPort(25565);
        }
    }

    /** {@code network.server.bedrock}. */
    public static class BedrockAddress extends Address {
        public BedrockAddress() {
            setPort(19132);
        }
    }

    /** {@code network.server.features}. */
    @Getter
    @Setter
    public static class Features {
        // Chat from and to the other servers
        private boolean sharedChat = true;
        // Names of the players in the server list; false = only their number
        private boolean sharedPlayers = true;
        // Joins and leaves from and to the other servers
        private boolean sharedJoins = true;
        // /server tp <name>, menu and NPCs
        private boolean switching = true;
        // Light and sound before a player leaves
        private boolean switchEffect = true;
    }

    /** {@code "restart"}. */
    @Getter
    @Setter
    public static class Restart {
        // stop (default; the host panel restarts the server) | auto (restart script from spigot.yml if it exists,
        // else stop) | restart
        private String mode = "stop";
        // Countdown of /cyberente restart without a number
        private int countdownSeconds = 30;
    }
}
