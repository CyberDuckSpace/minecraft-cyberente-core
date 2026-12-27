# Geld

Eine Währung für alle Server, die dieselbe Datenbank benutzen, auf Wunsch mit eigenem Geld je Server und einer
gemeinsamen [Bank](#bank). Es gibt nur ganze Beträge, niemand kommt unter 0. Jede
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
| `startingBalance` | einmal pro Spieler, beim nächsten Beitritt auch für alle, die es noch nicht bekommen haben |
| `dailyReward` | einmal pro Tag (deutsche Zeit), von selbst beim Beitritt oder nach Mitternacht |
| `playtimeReward` | jedes Mal, wenn ein Spieler `playtimeMinutes` Minuten aktiv war. AFK zählt nicht |
| `bank` | `true`: jeder Server hat eigenes Geld, die [Bank](#bank) verbindet sie |
| `topLimit` | so viele Spieler zeigt `/money top` (1–50) |

Die drei Beträge gehen bis 1.000.000, `0` schaltet sie einzeln aus. Startgeld und Belohnung gibt es nur einmal, auch bei
mehreren Servern (mit Bank: einmal je Server). Die gezählten Minuten bleiben bei Neustart und Serverwechsel erhalten.

**Mehrere Server:** auf jedem dieselbe gemeinsame Datenbank (`network.database`), dieselben Beträge und ein eigener Name
(`network.server`) eintragen. Die Datenbank muss es schon geben.

## Bank

Mit `"bank": true` hat jeder Spieler auf jedem Server eigenes Geld. Die Bank ist für alle Server gemeinsam: auf dem einen
einzahlen, auf dem anderen abheben.

- **Zugang:** `/bank` oder ein Klick auf einen Bank-NPC öffnet das Menü. NPCs stellt man mit `/bank npc create` auf.
- **Einschalten:** auf allen Servern zusammen, jeder mit eigenem Namen (`network.server`). Das bisherige Geld liegt danach
  auf der Bank, Startgeld und tägliche Belohnung zahlt jeder Server noch einmal selbst.
- **Namen nicht ändern:** Das Geld eines Servers hängt an seinem Namen. Mit einem neuen Namen fängt jeder dort bei 0 an, mit
  dem alten ist es wieder da.
- **Ausschalten:** Es zählt wieder nur, was auf der Bank liegt. Das Geld der einzelnen Server bleibt gespeichert.
- `/money`, `/pay`, Belohnungen und Vault benutzen immer das Geld des Servers, auf dem man ist. `/money top` zählt alles
  zusammen.

## Befehle

| Befehl | Alias | Beschreibung | Permission | Standard |
|---|---|---|---|---|
| `/money` | `/geld`, `/coins` | Dein Geld | `cyberente.money` | alle |
| `/money <spieler>`, `/money top` | | Geld eines anderen, die zehn reichsten Spieler | `cyberente.money.others` | OP |
| `/money give\|take\|set <spieler> <betrag>` | | Geld geben, abziehen, festlegen. Steht mit Namen des Admins im Protokoll | `cyberente.money.manage` | OP |
| `/pay <spieler> <betrag>` | `/bezahlen`, `/zahlen` | Gibt einem Spieler von deinem Geld, auch wenn er offline ist | `cyberente.pay` | alle |
| `/bank` | | Öffnet die Bank (nur mit `bank`) | `cyberente.bank` | alle |
| `/bank deposit\|withdraw <betrag\|all>` | | Zahlt ein oder hebt ab | `cyberente.bank` | alle |
| `/bank npc create\|remove` | | Stellt an deinem Platz eine Bank auf, entfernt die nächste (bis 8 Blöcke) | `cyberente.bank.npc` | OP |

Ohne Datenbank kommt nur ein Hinweis, gebucht wird nichts.

## Vault

Ist [Vault](https://github.com/MilkBowl/Vault) oder [VaultUnlocked](https://modrinth.com/plugin/vaultunlocked)
installiert, benutzen auch andere Plugins (Shops, Jobs) dieses Geld. Auf Folia geht nur VaultUnlocked.

- **Nur ganze Beträge:** Eine Buchung über 2,50 wird abgelehnt, nicht gerundet. Preise in Shops also ohne Komma.
- **Warten auf die Datenbank:** Buchungen anderer Plugins halten den Server kurz an, normal wenige Millisekunden, höchstens
  zwei Sekunden. Danach werden sie 10 Sekunden lang sofort abgelehnt. Abgelehnt heißt: nichts gebucht.
- **Anzeige:** Bucht ein anderer Server, kann der Kontostand bis zu eine Minute alt sein. Ausgeben lässt sich trotzdem nur,
  was da ist.
- Keine Banken bei Vault, kein eigenes Geld pro Welt. Nur ein Plugin sollte Geld bei Vault anmelden.

## Protokoll

Tabelle `money_log` in der gemeinsamen Datenbank: `payer` zahlt, `receiver` bekommt, `reason` ist der Grund (`start`,
`daily`, `playtime`, `pay`, `vault`, `give by …`, `bank deposit`, `bank withdraw`). Fehlt `payer`, ist das Geld neu; fehlt `receiver`, ist es weg.
Bei der Bank ist der Spieler beides, `server` sagt, um wessen Geld es geht. Tabellen: `money_wallets` (Geld je Server),
`money_accounts` (Bank, ohne Bank das ganze Geld).

## Für CyberEnte-Plugins

`CyberEnteCore#getMoney()` gibt den `MoneyService`, leer wenn das Geld aus ist. Eine Buchung mit eigenem Schlüssel passiert
nur einmal, auch wenn sie wiederholt wird. Wer AFK ist, sagt CyberEnte über `CyberEnteCore#getAfkState()`; ohne CyberEnte
gilt ein Spieler nach fünf Minuten ohne Aktion als AFK.
