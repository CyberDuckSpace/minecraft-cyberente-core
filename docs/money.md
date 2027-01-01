# Geld

Eine Währung für alle Server, die dieselbe Datenbank benutzen, auf Wunsch mit eigenem Geld je Server und einer
gemeinsamen [Bank](#bank). In jedem [Spielmodus](modes.md) hat man eine eigene Tasche, die Bank ist für alle
Modi dieselbe. Es gibt nur ganze Beträge, niemand kommt unter 0. Jede
Buchung steht im Protokoll.

## Einstellungen

In `plugins/CyberEnte-Core/config.json`, gilt nach einem Neustart:

```json
"money": {
  "enabled": true,
  "currency": "Space Coins",
  "startingBalance": 100,
  "dailyReward": 10,
  "playtimeReward": 5,
  "playtimeMinutes": 30,
  "bank": false,
  "topLimit": 10
}
```

| Schlüssel | Bedeutung |
|---|---|
| `enabled` | `false`: keine Befehle, keine Tabellen, nichts bei Vault. Vorhandenes Geld bleibt gespeichert |
| `currency` | Name der Währung, bis 32 Zeichen |
| `symbol` | steht anfangs nicht in der Datei. `true`: [Münze](#münze-statt-name) statt Name hinter Beträgen, `false`: immer der Name. Ohne den Schlüssel gibt es die Münze nur, wenn die Währung „Space Coins“ heißt |
| `startingBalance` | einmal pro Spieler, beim nächsten Beitritt auch für alle, die es noch nicht bekommen haben |
| `dailyReward` | einmal pro Tag (deutsche Zeit), von selbst beim Beitritt oder nach Mitternacht |
| `playtimeReward` | jedes Mal, wenn ein Spieler `playtimeMinutes` Minuten aktiv war. AFK zählt nicht |
| `bank` | `true`: jeder Server hat eigenes Geld, die [Bank](#bank) verbindet sie |
| `topLimit` | so viele Spieler zeigt `/coins top` (1–50) |

Die drei Beträge gehen bis 1.000.000, `0` schaltet sie einzeln aus. Startgeld und Belohnung gibt es nur einmal, auch bei
mehreren Servern (mit Bank: einmal je Server) und für alle [Spielmodi](modes.md) zusammen. Die gezählten Minuten bleiben bei Neustart und Serverwechsel erhalten.

**Mehrere Server:** auf jedem dieselbe gemeinsame Datenbank (`network.database`), dieselben Beträge und ein eigener Name
(`network.server.name`) eintragen. Die Datenbank muss es schon geben.

## Münze statt Name

Hinter Beträgen sehen Spieler die Münze aus dem Resource Pack (ab 7.1.0): `100 🪙` statt `100 Space Coins`. Wer kein Pack hat, liest den
Namen. Abschalten oder für eine andere Währung einschalten: `symbol` in den [Einstellungen](#einstellungen).

| Wo | Java mit Pack | Bedrock mit Pack |
|---|---|---|
| Chat, Menüs (auch das Fenster der Mod), Buchungen, Seitenleiste | Münze | Münze |
| Name von [Geld als Item](#geld-als-item) | Münze | Name: Das Item wechselt den Besitzer, sein Text ist für alle gleich |
| Name der Währung ohne Betrag, etwa über dem Verlauf | Name | Name |
| Konsole, Logs, Vault und andere Plugins | Name | Name |

- **Java:** Core schickt immer beides, der Client zeigt die Münze nur, wenn sein Pack sie kennt. Deshalb gibt es nie leere Kästchen.
- **Bedrock:** Geyser übersetzt auf dem Server und kennt Texte aus Packs nicht, es nimmt den Namen. Nur wem Geyser auf diesem Server
  unser Pack ab 7.1.0 gegeben hat, bekommt das Zeichen selbst. Läuft Geyser auf einem Proxy, bleibt es beim Namen. Steht in Geyser
  `force-resource-packs: false`, kann ein Spieler das Pack ablehnen, ohne dass Core es erfährt, und sieht ein leeres Zeichen.

## Bank

Mit `"bank": true` hat jeder Spieler auf jedem Server eigenes Geld. Die Bank teilen alle Server, die `bank` in derselben
Gruppe von `network.server.sync` haben (Standard: alle): auf dem einen einzahlen, auf dem anderen abheben. Das Geld auf dem
Server (Datenart `wallet`) gehört dem Server, mit `wallet` in einer Gruppe allen Servern der Gruppe (ADR-074). Genauso verbindet die Bank
die [Spielmodi](modes.md) eines Servers: in einem einzahlen, im anderen abheben.

- **Zugang:** `/bank` oder ein Klick auf einen Bank-NPC öffnet das Menü. Aufstellen: [`/npc create bank`](npc.md).
- **Einschalten:** auf allen Servern zusammen. Das bisherige Geld liegt danach auf der Bank, Startgeld und tägliche Belohnung
  zahlt jeder Server noch einmal selbst.
- **ID nicht ändern:** Das Geld eines Servers hängt an `network.server.id`, nicht am Namen. Mit einer neuen ID fängt jeder dort
  bei 0 an, mit der alten ist es wieder da.
- **Umstieg auf ADR-074:** Die Tabellen von vorher bleiben als `old_money_accounts` und `old_money_wallets`. Der erste Server,
  der mit der neuen Version startet, übernimmt die Konten (Bank) unter den Schlüssel seiner Gruppe `bank`; das Geld auf den
  Servern fängt neu an.
- **Ausschalten:** Es zählt wieder nur, was auf der Bank liegt. Das Geld der einzelnen Server bleibt gespeichert. Die Taschen in den
  Spielmodi ändern sich beim Ein- und Ausschalten nicht.
- `/coins`, `/pay`, Belohnungen und Vault benutzen immer das Geld des Servers, auf dem man ist.
- **`/coins top`** zählt je Spieler die Bank und die Tasche auf diesem Server in dem [Spielmodus](modes.md), in dem man ist.
  Taschen auf anderen Servern und in anderen Modi zählen nicht. Haben mehrere Server `wallet` in derselben Gruppe, ist es ein gemeinsames Geld und zählt.

## Geld als Item

Anfangs aus. Einschalten mit `/core features enable coins` (Permission `cyberente.features`) oder `"coins": true` in
`config.json`, gilt nach einem Neustart.

- **Abheben:** `/coins withdraw` öffnet eine Auswahl, `/coins withdraw 250` geht direkt. Man bekommt ein Item über „250 Space
  Coins“. Mit einer Bank kommt das Geld vom Server, auf dem man ist; der Knopf steht auch im Menü der Bank. `/bank withdraw` ist
  etwas anderes: Es bringt Geld von der Bank auf den Server.
- **Einzahlen:** Rechtsklick, in der Haupthand oder der Nebenhand. Auf einer Truhe öffnet sich die Truhe. Das darf jeder, der das
  Item hat, auch auf einem anderen Server mit derselben Datenbank. Mit einer Bank zählt das Geld dann zu diesem Server.
- **Betrag:** 1 bis 1.000.000 je Item, nur ganze Beträge.
- **Kopien sind wertlos:** Jedes Item hat eine eigene Nummer in der Datenbank und zahlt genau einmal. Was auf dem Item steht,
  zählt nicht. Deshalb lässt es sich nicht stapeln und im Amboss nicht umbenennen.
- **Nichts geht verloren,** wenn das Inventar voll ist, der Spieler weg ist oder der Server dazwischen abstürzt: Das Geld ist dann
  auf dem Konto, nach einem Absturz ab dem nächsten Beitritt auf diesem Server. Ohne Datenbank bleibt das Item beim Spieler.
- Wer das Item verliert, verbrennt oder liegen lässt, bis es verschwindet, verliert das Geld. In `/coins top` zählt es nicht mit.
- **Keine Zutat:** nicht in der Werkbank, nicht im Crafter; Mobs heben es nicht auf.
- **Ausschalten:** Es gibt keine neuen Items mehr. Vorhandene lassen sich weiter einzahlen, solange `money.enabled` an ist.
- **Aussehen:** eine Münze mit dem Resource Pack, sonst ein Goldklumpen.

## Befehle

| Befehl | Alias | Beschreibung | Permission | Standard |
|---|---|---|---|---|
| `/coins` | | Dein Geld | `cyberente.money` | alle |
| `/coins top` | | Die zehn reichsten Spieler | `cyberente.money.top` | alle |
| `/coins see <spieler>` | | Geld eines anderen | `cyberente.money.others` | OP |
| `/coins history [seite]` | | Deine [Buchungen](#verlauf), die neuesten zuerst | `cyberente.money` | alle |
| `/coins history <spieler> [seite]` | | Buchungen eines anderen | `cyberente.money.others` | OP |
| `/coins admin add\|set\|remove <spieler> <betrag>` | | Geld geben, abziehen, festlegen. Steht mit Namen des Admins im Protokoll | `cyberente.money.manage` | OP |
| `/coins withdraw [betrag]` | | Hebt Geld [als Item](#geld-als-item) ab (nur mit `coins`) | `cyberente.money.withdraw` | alle |
| `/give <spieler> cyberente:space_coin <wert> [anzahl]` | | Gibt ein Item mit neuem Geld (nur mit `coins`). Steht mit Namen des Admins im Protokoll | `cyberente.give` | OP |
| `/coins pay <spieler> <betrag>` | `/pay` | Gibt einem Spieler von deinem Geld, auch wenn er offline ist | `cyberente.pay` | alle |
| `/bank` | | Öffnet die Bank (nur mit `bank`) | `cyberente.bank` | alle |
| `/bank deposit\|withdraw <betrag\|all>` | | Zahlt ein oder hebt ab | `cyberente.bank` | alle |

Ohne Datenbank kommt nur ein Hinweis, gebucht wird nichts.

**Kurze Zahlen:** ab 1.000 mit `k`, `M` (Million), `B` (Milliarde), `T` (Billion), höchstens eine Nachkommastelle: 100.000 ist `100k`,
1.500 ist `1,5k`. Preise und Buchungen stehen nur gekürzt da, wenn nichts wegfällt, sonst voll (`1.234`). Kontostände sind abgerundet
(`1,2k`); wer danach fragt oder zu wenig hat, sieht dahinter den genauen Betrag: `1,2k Space Coins (1.234)`. In Befehlen gibt man ganze Zahlen ein.

## Verlauf

`/coins history` ist ein Menü, das Neueste zuerst: wie viel dazukam (grün) oder wegging (rot), wofür, mit wem, wie viel danach da war
und wann. Uhrzeit, Server und genauer Kontostand stehen im Hover und nach einem Klick auf die Buchung. Der Weg dorthin ist auch der Knopf
unter `/coins` und im Menü der Bank.

- **Seiten:** Das Menü blättert in den neuesten 200 Buchungen, „Ältere Buchungen“ am Ende holt die nächsten 200. `/coins history 3` beginnt
  auf Seite 3, wie viel auf eine passt, hängt von der Art des Menüs ab. Was es nicht gibt, wird die nächstgelegene Seite. Eine Zahl allein ist immer
  eine Seite; heißt ein Spieler wie eine Zahl, die Seite dazuschreiben: `/coins history 123 1`.
- **Konsole:** `/coins history <spieler> [seite]` schreibt acht Buchungen je Seite als Text.
- **Mit Bank** hat jeder Server eigenes Geld: Der Stand danach gilt für den Server, der dabeisteht. Gezeigt werden die Buchungen aller Server.
- **Gründe** aus dem [Protokoll](#protokoll) stehen auf Deutsch da (`money.history.…` in `messages.json`), unbekannte wie gespeichert. Ein
  Item mit neuem Geld erscheint erst, wenn es jemand einzahlt.

## Vault

Ist [Vault](https://github.com/MilkBowl/Vault) oder [VaultUnlocked](https://modrinth.com/plugin/vaultunlocked)
installiert, benutzen auch andere Plugins (Shops, Jobs) dieses Geld. Auf Folia geht nur VaultUnlocked.

- **Nur ganze Beträge:** Eine Buchung über 2,50 wird abgelehnt, nicht gerundet. Preise in Shops also ohne Komma.
- **Warten auf die Datenbank:** Buchungen anderer Plugins halten den Server kurz an, normal wenige Millisekunden, höchstens
  zwei Sekunden. Danach werden sie 10 Sekunden lang sofort abgelehnt. Abgelehnt heißt: nichts gebucht.
- **Anzeige:** Bucht ein anderer Server, kann der Kontostand bis zu eine Minute alt sein. Ausgeben lässt sich trotzdem nur,
  was da ist.
- Keine Banken bei Vault. Eine Welt hat das Geld ihres [Spielmodus](modes.md). Nur ein Plugin sollte Geld bei Vault anmelden.

## Protokoll

Tabelle `money_log` in der gemeinsamen Datenbank: `payer` zahlt, `receiver` bekommt, `reason` ist der Grund (`start`,
`daily`, `playtime`, `pay`, `vault`, `add by …`, `remove by …`, `set by …`, `bank deposit`, `bank withdraw`, `coin withdraw`, `coin redeem`, `coin return`,
`coin give by …`). Fehlt `payer`, ist das Geld neu oder kommt aus einem Item; fehlt `receiver`, ist es weg oder steckt in einem
Item. Fehlen beide, hat der Server ein Item mit neuem Geld ausgegeben.
Rückbuchungen beginnen mit `undo:`. Bei der Bank ist der Spieler beides, `server` und `playMode` ([Spielmodus](modes.md)) sagen, um wessen Geld es geht. Tabellen: `money_wallets` (Geld je Server und in den Spielmodi),
`money_accounts` (Bank, ohne Bank das ganze Geld), `money_coins` (jedes Item mit Geld: Nummer, Betrag, Grund, für wen, wann und von
wem eingezahlt).

## Für CyberEnte-Plugins

`CyberEnteCore#getMoney()` gibt den `MoneyService`, leer wenn das Geld aus ist. Eine Buchung mit eigenem Schlüssel passiert
nur einmal, auch wenn sie wiederholt wird. Wer AFK ist, sagt CyberEnte über `CyberEnteCore#getAfkState()`; ohne CyberEnte
gilt ein Spieler nach fünf Minuten ohne Aktion als AFK.

`CyberEnteCore#getCoins()` macht [Items mit Geld](#geld-als-item), die der Server bezahlt; leer, wenn sie oder das Geld aus sind.
Jedes Item neu machen, nie kopieren.

**Beträge zeigen:** Spielern immer `text`, `textShort` und `textBoth` als Component, mit der [Münze](#münze-statt-name). `format`, `formatShort` und `formatBoth`
geben einen String mit dem Namen, für Konsole, Logs und andere Plugins. `Messages#send` und alle Menüs setzen für Bedrock das Zeichen ein; wer
einen Text anders verschickt (`sendMessage`, Seitenleiste), nimmt `messages.shownTo(player, text)`.

```java
// Beute: das Item kommt im Thread der Datenbank an, in die Kiste gehört es im Thread der Kiste
coins.issue(250, "loot moon_base").thenAccept(item -> scheduler.runAt(place, () -> chest.addItem(item)));
// Belohnung, mit Schlüssel nur einmal: ins Inventar, ohne Platz aufs Konto (Outcome.ACCOUNT)
coins.give(player, 100, "mission moon_crystal", "space:mission:moon_crystal:3:" + player.getUniqueId());
```
