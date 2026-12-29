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

import lombok.Getter;
import lombok.Setter;

/** {@code plugins/CyberEnte-Core/config.json}. Gson keeps the defaults for missing keys. */
@Getter
@Setter
public class CoreObject {
    // Version of the file layout (CoreConfig#CONFIG_VERSION). Not to be changed by hand
    private int configVersion = 0;
    // /cyberente restart
    private Restart restart = new Restart();

    // Connection between servers of the same MariaDB
    private Network network = new Network();

    // One currency for all servers of the shared database; with the bank each server has its own money
    private Money money = new Money();

    // Playing together, /party; needs the database
    private Switch party = new Switch();

    // Friends on all servers, /friend; needs the database
    private Switch friends = new Switch();

    // Own style of the name and the mark for a party, both in /settings; false = all names are plain
    private Switch names = new Switch();

    // Blind for a moment when travelling; each player can switch it off in /settings
    private Switch blindness = Switch.on();

    // /npc and NPCs that run commands; NPCs that stand already work either way
    private Switch npc = new Switch();

    // Money as an item, /money withdraw; items that exist can be paid in either way
    private Switch coins = new Switch();
    // Own whitelist in the shared database, /cyberente whitelist; without the database only OPs get in
    private Whitelist whitelist = new Whitelist();

    /** {@code "party"}, {@code "friends"}, {@code "names"}, {@code "blindness"}, {@code "npc"} and {@code "coins"}: what an admin switches on with {@code /cyberente enable}. */
    @Getter
    @Setter
    public static class Switch {
        private boolean enabled = false;

        /** One that is on until an admin switches it off. */
        static Switch on() {
            Switch on = new Switch();
            on.setEnabled(true);
            return on;
        }
    }

    /** {@code "whitelist"}. */
    @Getter
    @Setter
    public static class Whitelist extends Switch {
        // One list for all servers of the shared database; false = this server has its own
        private boolean shared = true;
    }

    /** {@code "money"}. An amount of 0 switches that way of earning off. */
    @Getter
    @Setter
    public static class Money {
        // /money, /pay and Vault; needs the database
        private boolean enabled = true;
        private String currency = CoreConfig.DEFAULT_CURRENCY;
        // Once per player
        private int startingBalance = 100;
        // Once per day and player
        private int dailyReward = 10;
        // Each time a player was active (not AFK) for playtimeMinutes
        private int playtimeReward = 5;
        private int playtimeMinutes = 30;
        // true: each server has its own money, /bank moves it between them. The money from before is on the bank
        private boolean bank = false;
        // Players in /money top
        private int topLimit = 10;
    }

    /** {@code "network"}. */
    @Getter
    @Setter
    public static class Network {
        // false: this server is on its own, no chat, no list, no /server
        private boolean enabled = false;
        // Database all servers share, e.g. "cyberente_network"; it has to exist. Empty = the own one of mysql.json
        private String database = "";
        // Name of this server in the list and for /server; each server needs its own
        private String server = "server";
        // Address Java players use from outside, for the switch to this server. Empty = nobody can switch here
        private String host = "";
        private int port = 25565;
        // The same for Bedrock players (Geyser). Empty = the same host; port 0 = no Bedrock players
        private String bedrockHost = "";
        private int bedrockPort = 19132;
        // Chat from and to the other servers
        private boolean chat = true;
        // Names of the players in the server list; false = only their number
        private boolean playerList = true;
        // Joins and leaves from and to the other servers
        private boolean joinMessages = true;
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
