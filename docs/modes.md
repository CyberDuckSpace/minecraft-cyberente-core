# Spielmodi

Ein Spielmodus ist ein Teil des Servers mit eigenen Inventaren, eigener Endertruhe und eigenen Coins in der Tasche, zum Beispiel ein Minigame. Alles andere
(Bank, Freunde, Party, Einstellungen, Spielzeit …) ist in allen Modi gleich. Ohne eingetragenen Modus ist alles wie bisher, der ganze Server ist das **Hauptspiel**.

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

- **ID:** `a-z`, `0-9`, `_`, bis 24 Zeichen, nicht `main`. Nie ändern: Das Geld hängt an ihr, nicht an der Welt. Eine neu erstellte Welt mit demselben
  Namen behält also alles.
- **Welten** gehören über ihre Gruppe zum Modus. Eine Gruppe hat ein Inventar und ist nur in einem Modus; steht sie in zweien, gilt der erste. Mehrere
  Gruppen in einem Modus teilen Tasche und Endertruhe, aber nicht das Inventar. Welten ohne Gruppe gehören immer zum Hauptspiel. Fehler stehen im Log.

Die **Endertruhe** von vor den Modi ist die des Hauptspiels. Sie wechselt immer zusammen mit dem Inventar und ist genauso gesichert: Ist die Datenbank
weg, wartet beides, und bis dahin ist beides gesperrt. Wer sie beim Wechsel offen hat, dem geht sie zu.

Lager, Handel und Portale eigener Plugins trennt Core nicht, darum muss sich das Plugin des Modus kümmern.

## Wem welches Geld gehört

In jedem Modus hat man eine eigene **Tasche**, die [Bank](money.md#bank) ist für alle dieselbe: Wer Coins in einem anderen Modus braucht, zahlt sie
ein und hebt sie dort ab. Ein Spieler ist in dem Modus, dessen Items er gerade trägt: Inventar und Tasche wechseln immer zusammen, auf Folia bis
zu eine Sekunde nach der Welt. Ohne Bank (`"bank": false`) kommen Coins nicht in einen anderen Modus,
und nur die des Hauptspiels gelten auf allen Servern.

| Was | Modus |
|---|---|
| `/coins`, `/coins withdraw` | die Tasche des Modus, in dem man ist |
| `/bank`, Bank-NPC | zwischen dieser Tasche und der Bank. Ein offenes Menü bleibt bei seinem Modus und nennt ihn |
| `/coins top` | die Tasche im Modus, in dem man ist, und die Bank |
| `/pay` | der Modus des Zahlers. Der Empfänger findet das Geld dort, auch wenn er woanders oder offline ist; beide bekommen dann einen Hinweis |
| `/coins see`, `/coins admin` | die Tasche im Modus dessen, der fragt; die Antwort nennt ihn. Konsole: Hauptspiel |
| `/coins history` | alle Buchungen, bei anderen Modi steht der Name dabei |
| Item mit Geld | der Modus, in dem es entstand. In einem anderen lässt es sich nicht einzahlen und behält seinen Wert |
| `/give … cyberente:space_coin` | der Modus des Empfängers |
| Startgeld, tägliche Belohnung, Spielzeit | einmal für alle Modi zusammen, in die Tasche des Modus, in dem man gerade ist. Was es vor den Modi gab, zählt mit |
| Vault | mit Welt der Modus der Welt, sonst der des Spielers; offline das Hauptspiel |
| Andere CyberEnte-Plugins | das Hauptspiel, wenn sie keinen Modus nennen |

Wer während einer Buchung den Modus wechselt, beendet sie im alten und bekommt gesagt, wo das Geld ist: Ein abgehobenes Item kommt dann nicht mehr
an, das Geld bleibt in der alten Tasche.

**Vault-Shops** in einem Modus nur mit Plugins, die die Welt mitgeben. Sonst bekommt ein Verkäufer, der offline oder woanders ist, das Geld im falschen Modus.

## Speicherung

Die Taschen stehen in `money_wallets`, der Schlüssel ist der von `wallet` (Server oder Gruppe), dahinter `/` und die ID des Modus:
`<server-id>/lucky_block`. Das Hauptspiel hat den Schlüssel ohne Zusatz, also alles von vor den Modi; ohne Bank liegt sein Geld wie bisher in
`money_accounts`. Dort steht je Spieler genau eine Zeile für alle Modi: Bank, Name und gezählte Spielzeit. `money_log` und `money_coins` haben eine Spalte `playMode`, leer heißt Hauptspiel. Inventare liegen wie bisher unter ihrer Welt-Gruppe.

Die Endertruhe, die ein Spieler gerade hat, liegt in seiner Spielerdatei, `cyberente:ender_chest_mode` darin sagt, zu welchem Modus sie gehört (fehlt es:
Hauptspiel). Die anderen liegen wie Welt-Gruppen in `group_inventories`, mit dem Namen `?ender_chest/<modus>`.

Alle Server mit derselben Datenbank sollten diese Version von Core haben: Ältere zählen das Geld der Modi in `/coins top` mit, lösen ihre Items ein und tauschen die Endertruhe nicht.

## Für CyberEnte-Plugins

```java
// In onEnable, bei jedem Start: legt Welt-Gruppe und Modus an, falls sie fehlen
PlayMode lucky = core.getPlayModes().register("lucky_block", "Lucky Block", List.of("lucky_islands"));

core.getPlayModes().nameMain("Space");   // so heißt das Hauptspiel auf diesem Server für Spieler, sonst „Hauptspiel“

core.getPlayModes().of(player);   // auch mit World; UUID und Spieler aus jedem Thread
@EventHandler void on(PlayModeChangeEvent event) {}   // im Thread des Spielers, seine neuen Items sind schon da

MoneyService money = core.getMoney().orElseThrow();   // Tasche im Hauptspiel, egal wo der Spieler ist
money.in(lucky).deposit(player, 50, "lucky block");
money.of(player).withdraw(...);                       // der Modus, in dem er jetzt ist: einmal holen, bis zum Ende benutzen
money.in(lucky).fromBank(player, 50);                 // die Bank ist dieselbe wie in money, die Tasche die von Lucky Block
core.getCoins().orElseThrow().in(lucky).issue(50, "lucky block");
```

`player.getEnderChest()` ist immer die des Modus, in dem der Spieler ist. Die anderen zeigt und ändert `InventoryAccess#readEnderChest`, auch wenn er
offline ist.

Ein Schlüssel einer Buchung gilt für alle Modi. Derselbe in einem anderen Modus bucht nichts und gibt `ALREADY_BOOKED`: Das Geld ist schon bewegt,
nur in der anderen Tasche. Wer wirklich je Modus buchen will, schreibt die ID des Modus in den Schlüssel.
