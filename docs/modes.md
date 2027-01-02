# Spielmodi

Ein Spielmodus ist ein Teil des Servers mit eigenen Inventaren und eigener Endertruhe, zum Beispiel ein Minigame. Alles andere
(Coins, Bank, Freunde, Party, Einstellungen, Spielzeit …) ist in allen Modi gleich. Ohne eingetragenen Modus ist alles wie bisher, der ganze Server ist das **Hauptspiel**.

## Einrichten

Meist trägt ein Plugin seinen Modus selbst ein. Von Hand in `plugins/CyberEnte-Core/worlds.json`, gilt nach einem Neustart:

```json
"worldGroups": {
  "lucky_block": ["lucky_islands"]
},
"modes": {
  "lucky_block": ["lucky_block"]
}
```

`modes` ist aufgebaut wie `sync` bei den [Servern](network.md#daten-teilen): links die ID des Modus, rechts seine Welt-Gruppen.

- **ID:** `a-z`, `0-9`, `_`, bis 24 Zeichen, nicht `main`. Nie ändern: Die Endertruhe hängt an ihr, nicht an der Welt. Eine neu erstellte Welt mit demselben
  Namen behält also alles.
- **Welten** gehören über ihre Gruppe zum Modus. Eine Gruppe hat ein Inventar und ist nur in einem Modus; steht sie in zweien, gilt der erste. Mehrere
  Gruppen in einem Modus teilen die Endertruhe, aber nicht das Inventar. Welten ohne Gruppe gehören immer zum Hauptspiel. Fehler stehen im Log.

Die **Endertruhe** von vor den Modi ist die des Hauptspiels. Sie wechselt immer zusammen mit dem Inventar und ist genauso gesichert: Ist die Datenbank
weg, wartet beides, und bis dahin ist beides gesperrt. Wer sie beim Wechsel offen hat, dem geht sie zu.

Lager, Handel und Portale eigener Plugins trennt Core nicht, darum muss sich das Plugin des Modus kümmern.

## Geld

Die Coins sind in allen Modi dieselben, die [Bank](money.md#bank) verbindet nur die Server. Der Modus steht bei jeder Buchung im Protokoll, `/coins history`
nennt ihn.

- **Ein Spieler ist in dem Modus,** dessen Items er gerade trägt, auf Folia bis zu eine Sekunde nach der Welt.
- **Items mit Geld** lassen sich überall einzahlen. Wer den Modus wechselt, bevor ein abgehobenes Item da ist, hat das Geld wieder in der Tasche: In manchen
  Modi wird das Inventar nach einer Runde geleert.

### Taschen von früher

Bis Core 7.2 hatte jeder Modus eine eigene Tasche. Beim ersten Start danach zählt Core sie **einmal je Spieler** zusammen, auch für alle, die nie wiederkommen:

- **Nichts wird gelöscht:** Die alten Zeilen in `money_wallets` (`<schlüssel>/<modus>`) behalten ihren Betrag und bekommen in der Spalte `counted` die Zeit. Im
  Protokoll steht dazu eine Buchung `pocket merge`.
- **Nur einmal:** Markierung, Protokoll und Geld sind eine Transaktion. Bricht sie ab, ist nichts passiert und Core versucht es wieder. Starten zwei Server
  zugleich, zählt nur einer.
- **Wer vorher beitritt,** dessen Taschen kommen sofort dran. Ist die Datenbank beim Start weg, geht es weiter, sobald sie da ist.
- **Nicht zurück auf 7.2 oder älter:** Dort wären die alten Taschen wieder da, das Geld also doppelt. Davor einen Dump machen. Alle Server mit derselben Gruppe
  für `wallet` zusammen aktualisieren.

## Speicherung

`money_log` und `money_coins` haben eine Spalte `playMode`, leer heißt Hauptspiel. Inventare liegen wie bisher unter ihrer Welt-Gruppe.

Die Endertruhe, die ein Spieler gerade hat, liegt in seiner Spielerdatei, `cyberente:ender_chest_mode` darin sagt, zu welchem Modus sie gehört (fehlt es:
Hauptspiel). Die anderen liegen wie Welt-Gruppen in `group_inventories`, mit dem Namen `?ender_chest/<modus>`.

Alle Server mit derselben Datenbank sollten diese Version von Core haben: Ältere tauschen die Endertruhe nicht.

## Für CyberEnte-Plugins

```java
// In onEnable, bei jedem Start: legt Welt-Gruppe und Modus an, falls sie fehlen
PlayMode lucky = core.getPlayModes().register("lucky_block", "Lucky Block", List.of("lucky_islands"));

core.getPlayModes().nameMain("Space");   // so heißt das Hauptspiel auf diesem Server für Spieler, sonst „Hauptspiel“

core.getPlayModes().of(player);   // auch mit World; UUID und Spieler aus jedem Thread
@EventHandler void on(PlayModeChangeEvent event) {}   // im Thread des Spielers, seine neuen Items sind schon da

MoneyService money = core.getMoney().orElseThrow();   // überall dasselbe Geld
money.in(lucky).deposit(player, 50, "lucky block");   // im Verlauf steht „Lucky Block“ dabei
money.of(player).withdraw(...);                       // im Verlauf steht, wo er gerade ist
```

`player.getEnderChest()` ist immer die des Modus, in dem der Spieler ist. Die anderen zeigt und ändert `InventoryAccess#readEnderChest`, auch wenn er
offline ist.

Ein Schlüssel einer Buchung gilt für alle Modi: Derselbe in einem anderen Modus bucht nichts und gibt `ALREADY_BOOKED`.
