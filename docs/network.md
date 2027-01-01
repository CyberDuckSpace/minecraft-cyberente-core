# Server verbinden

Mehrere Server teilen sich Chat, Serverliste und Serverwechsel. Sie sprechen nur über eine gemeinsame Datenbank
miteinander, ein Proxy ist nicht nötig. Jeder Server behält seine eigenen Welten, Inventare und Homes.

## Einrichten

Beispiel mit zwei Servern, `survival` und `kreativ`, auf einer MariaDB.

1. **Gemeinsame Datenbank anlegen** (einmal). `cyberente` ist hier der Benutzer aus `database.json`:

   ```sql
   CREATE DATABASE cyberente_network CHARACTER SET utf8mb4;
   GRANT ALL PRIVILEGES ON cyberente_network.* TO 'cyberente'@'%';
   ```

   In `plugins/CyberEnte-Core/database.json` (bis Core 6.1 `mysql.json`, wird beim Start umbenannt) tragen beide Server dieselbe MariaDB ein (`host`, `port`), aber je eine **eigene** `database`.
2. **`plugins/CyberEnte-Core/config.json`** auf jedem Server anpassen. Erster Server:

   ```json
   "network": {
     "enabled": true,
     "database": "cyberente_network",
     "server": {
       "name": "survival",
       "java": { "host": "play.example.org", "port": 25565 },
       "bedrock": { "host": "", "port": 19132 }
     }
   }
   ```

   Zweiter Server: gleich, aber `"name": "kreativ"` und seine eigenen Ports, zum Beispiel `25566` und `19133`. Die `id` trägt Core beim ersten
   Start selbst ein.
3. **`server.properties`** auf jedem Server: `accepts-transfers=true`.
4. Beide Server neu starten. Im Log steht `Connected to the network as survival.`, `/server list` zeigt beide.

## Einstellungen

| Schlüssel | Standard | Bedeutung |
|---|---|---|
| `enabled` | `false` | Verbindung an oder aus |
| `database` | leer | Name der gemeinsamen Datenbank |
| `server.name` | `server` | Name dieses Servers, jeder braucht einen eigenen: `a-z`, `0-9`, `_`, `-` |
| `server.id` | beim ersten Start erzeugt | Unter dieser ID speichert der Server seine eigenen Daten. Nie ändern, beim Kopieren eines Servers löschen. Gab es `CyberEnte-Space/storage-server.txt`, übernimmt Core deren ID |
| `server.java` | leer, `25565` | `host` und `port` für Java-Spieler, wie sie von außen erreichbar sind. Ohne `host` kann niemand hierher wechseln |
| `server.bedrock` | leer, `19132` | Dasselbe für Bedrock-Spieler. Leer = wie bei Java, Port `0` = kein Wechsel mit Bedrock |
| `server.features.sharedChat` | `true` | Chat senden und anzeigen |
| `server.features.sharedPlayers` | `true` | Namen der Spieler an die anderen melden, sonst nur die Anzahl |
| `server.features.sharedJoins` | `true` | Kommen und Gehen senden und anzeigen |
| `server.features.switching` | `true` | `/server tp <name>`, Menü und NPCs auf diesem Server |
| `server.features.switchEffect` | `true` | Funken und Ton vor dem Wechsel |
| `server.sync` | Bank und Whitelist | Welche Daten dieser Server mit anderen teilt, siehe unten |
| `servers` | von Core gefüllt | Die anderen Server mit Name, ID und `sync`, wie sie sich im Netzwerk melden. Nur zum Nachschauen, Änderungen schreibt Core wieder über |

## Daten teilen

`server.sync` ordnet Gruppen ihre Datenarten zu. Was in keiner Gruppe steht, speichert der Server unter seiner eigenen ID, es gehört nur ihm.
Haben zwei Server dieselbe Datenart in einer Gruppe mit demselben Namen, teilen sie diese Daten.

```json
"sync": {
  "bank": ["bank"],
  "whitelist": ["whitelist"],
  "vanilla": ["inventories", "homes"]
}
```

Datenarten: `inventories`, `homes`, `friends`, `party`, `settings`, `stats`, `wallet`, `bank` (mit Auktion, Rennen und Auszahlungen von Space),
`missions`, `space` (Flaggen, Lager, Truhen, Fracht, Fahrzeuge) und `whitelist`. Gruppennamen: `A-Z`, `a-z`, `0-9`, `_`, `-`. Steht eine Datenart in zwei
Gruppen, gilt die erste, Unbekanntes wird übersprungen; beides steht im Log. Wer eine Gruppe umbenennt, sieht die Daten der alten nicht mehr.
Hat ein anderer Server dieselbe Gruppe mit anderen Datenarten oder dieselbe ID (kopierter Server), warnt Core im Log.
Welche Daten die Plugins schon so speichern, steht in [ADR-074](https://github.com/CyberDuckSpace/minecraft-cyberente/blob/master/docs/decisions.md).

Änderungen gelten nach einem Neustart. Auf einem einzelnen Server trennt man Inventare und Geld mit [Spielmodi](modes.md).

## Befehle

| Befehl | Permission | Wirkung |
|---|---|---|
| `/server` | `cyberente.server` (OP) | Menü mit allen Servern |
| `/server list` | `cyberente.server` | Menü mit allen Servern und wer dort spielt, ein Klick wechselt; in der Konsole Text |
| `/server tp <name>` | `cyberente.server` | zu diesem Server wechseln |

Vor dem Wechsel wirbeln knapp zwei Sekunden lang Funken um den Spieler. Das sehen auch die anderen, bei unsichtbaren
Spielern nur sie selbst.

Wechselt der Leiter einer [Party](party.md), kommen ihre Mitglieder mit, auch ohne `cyberente.server`.

Auch ein [NPC](npc.md) kann zu einem Server führen: `/npc create server <name>`. Klicken darf ihn jeder. Er trägt die Farbe seines
Servers, über ihm stehen Name und Spielerzahl, und er begrüßt Spieler in der Nähe, jeden höchstens alle fünf Minuten. Ist der Wechsel
aus oder gibt es den Server nicht mehr, sagt er das beim Klick.

## Ankommen

Man steht dort, wo man auf diesem Server zuletzt war. Mit CyberEnte-Space und einer Lobby-Welt kommt man in der Lobby an und
kann von dort zurück an die letzte Position. Bei Bedrock-Spielern erkennt der Server den Wechsel nur, wenn die Server ihre
Spieler melden (`sharedPlayers`).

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
