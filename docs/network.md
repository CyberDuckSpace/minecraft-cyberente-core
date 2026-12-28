# Server verbinden

Mehrere Server teilen sich Chat, Serverliste und Serverwechsel. Sie sprechen nur über eine gemeinsame Datenbank
miteinander, ein Proxy ist nicht nötig. Jeder Server behält seine eigenen Welten, Inventare und Homes.

## Einrichten

Beispiel mit zwei Servern, `survival` und `kreativ`, auf einer MariaDB.

1. **Gemeinsame Datenbank anlegen** (einmal). `cyberente` ist hier der Benutzer aus `mysql.json`:

   ```sql
   CREATE DATABASE cyberente_network CHARACTER SET utf8mb4;
   GRANT ALL PRIVILEGES ON cyberente_network.* TO 'cyberente'@'%';
   ```

   In `mysql.json` tragen beide Server dieselbe MariaDB ein (`host`, `port`), aber je eine **eigene** `database`.
2. **`plugins/CyberEnte-Core/config.json`** auf jedem Server anpassen. Erster Server:

   ```json
   "network": {
     "enabled": true,
     "database": "cyberente_network",
     "server": "survival",
     "host": "play.example.org",
     "port": 25565,
     "bedrockHost": "",
     "bedrockPort": 19132
   }
   ```

   Zweiter Server: gleich, aber `"server": "kreativ"` und seine eigenen Ports, zum Beispiel `25566` und `19133`.
3. **`server.properties`** auf jedem Server: `accepts-transfers=true`.
4. Beide Server neu starten. Im Log steht `Connected to the network as survival.`, `/server list` zeigt beide.

## Einstellungen

| Schlüssel | Standard | Bedeutung |
|---|---|---|
| `enabled` | `false` | Verbindung an oder aus |
| `database` | leer | Name der gemeinsamen Datenbank |
| `server` | `server` | Name dieses Servers, jeder braucht einen eigenen: `a-z`, `0-9`, `_`, `-` |
| `host`, `port` | leer, `25565` | Adresse für Java-Spieler, wie sie von außen erreichbar ist. Ohne `host` kann niemand hierher wechseln |
| `bedrockHost`, `bedrockPort` | leer, `19132` | Adresse für Bedrock-Spieler. Leer = wie `host`, Port `0` = kein Wechsel mit Bedrock |
| `chat` | `true` | Chat senden und anzeigen |
| `playerList` | `true` | Namen der Spieler an die anderen melden, sonst nur die Anzahl |
| `joinMessages` | `true` | Kommen und Gehen senden und anzeigen |
| `switching` | `true` | `/server tp <name>`, Menü und NPCs auf diesem Server |
| `switchEffect` | `true` | Funken und Ton vor dem Wechsel |

Änderungen gelten nach einem Neustart.

## Befehle

| Befehl | Permission | Wirkung |
|---|---|---|
| `/server` | `cyberente.server` (OP) | Menü mit allen Servern |
| `/server list` | `cyberente.server` | Server mit Status und Spielern, auch in der Konsole |
| `/server tp <name>` | `cyberente.server` | zu diesem Server wechseln |
| `/server npc create <name>` | `cyberente.server.npc` (OP) | stellt an deinem Platz einen NPC auf, ein Klick wechselt den Server. Klicken darf jeder |
| `/server npc remove <name>` | `cyberente.server.npc` | entfernt den nächsten NPC dieses Servers (bis 8 Blöcke) |

Vor dem Wechsel wirbeln knapp zwei Sekunden lang Funken um den Spieler. Das sehen auch die anderen, bei unsichtbaren
Spielern nur sie selbst.

Wechselt der Leiter einer [Party](party.md), kommen ihre Mitglieder mit, auch ohne `cyberente.server`.

Der NPC trägt die Farbe seines Servers, über ihm stehen Name und Spielerzahl. Er sieht Spieler in der Nähe an und begrüßt
sie, jeden höchstens alle fünf Minuten.

NPCs bleiben nach einem Neustart stehen, sind unverwundbar und gehen an ihren Platz zurück, wenn ein Kolben sie schiebt.
Ist der Wechsel aus oder gibt es den Server nicht mehr, sagen sie das beim Klick. Ist das Netzwerk aus, entfernt sie
`/kill @e[type=mannequin,distance=..3]`.

## Ankommen

Man steht dort, wo man auf diesem Server zuletzt war. Mit CyberEnte-Space und einer Lobby-Welt kommt man in der Lobby an und
kann von dort zurück an die letzte Position. Bei Bedrock-Spielern erkennt der Server den Wechsel nur, wenn die Server ihre
Spieler melden (`playerList`).

## Gut zu wissen

- **Abgestürzter Server:** gilt nach 15 Sekunden als offline, seine Spieler verschwinden dann aus der Liste. Bis dahin
  kann ein Wechsel dorthin noch ins Leere gehen.
- **Doppelter Name:** Der zweite Server bleibt außen vor und warnt im Log. Direkt nach einem Absturz wartet er bis zu
  15 Sekunden, bis der Name wieder frei ist.
- **Alte Server:** Wer sich 30 Tage nicht meldet, verschwindet aus der Liste.
- **Chat:** Von anderen Servern kommen nur Text, Farben und Stile, Links sind dort nicht anklickbar. Abgebrochene
  Nachrichten und solche, die nicht alle Spieler sehen, bleiben auf ihrem Server.
- **Viel Chat:** Ein Server sendet bis zu 100 Zeilen pro Sekunde, bei mehr fallen Zeilen weg (Warnung im Log). Zeilen, die
  älter als 60 Sekunden sind, zum Beispiel nach einem Ausfall der Datenbank, werden nicht mehr gezeigt.
- **Bedrock:** Der Wechsel braucht Geyser als Plugin auf dem Server, den der Spieler verlässt. Mit Geyser an anderer
  Stelle geht er nicht.
- **Bedrock-Fehler „Door“ beim Wechsel:** In Geysers `config.yml` des Zielservers steht unter `advertise-addresses` eine falsche Adresse. Dort muss
  der eigene Bedrock-Port hin, danach `/geyser reload`.
- **Java:** Der Client braucht Minecraft 1.20.5 oder neuer.
- **Datenbank weg:** Die Server laufen einzeln weiter und verbinden sich von selbst wieder.
