# Whitelist für alle Server

Eine eigene Whitelist in der gemeinsamen Datenbank. Sie gilt für alle Server, die diese Datenbank nutzen. `/whitelist` von Minecraft
bleibt, wie es ist.

## Einschalten

1. Jedem Server in `plugins/CyberEnte-Core/config.json` einen eigenen Namen geben (`network.server`), auch ohne Netzwerk.
2. `/core features enable whitelist` (Permission `cyberente.features`) auf jedem Server, dann neu starten. Noch darf jeder herein.
3. `/cyberente whitelist on` auf einem Server. Die anderen folgen von selbst.
4. `/whitelist off` auf jedem Server. Sonst gelten beide Listen, und neue Spieler müssen auf beiden stehen. Neue Server ab Minecraft
   26.3 haben die von Minecraft an.

```json
"whitelist": { "enabled": false, "shared": true }
```

| Schlüssel | Standard | Wirkung |
|---|---|---|
| `enabled` | `false` | Die Funktion. Aus heißt: kein Befehl, keine Prüfung, keine Tabellen |
| `shared` | `true` | Eine Liste für alle Server. `false` = dieser Server hat seine eigene |

## Befehle

Alle brauchen `cyberente.whitelist` (OP) und gehen auch in der Konsole.

| Befehl | Wirkung |
|---|---|
| `/cyberente whitelist list [seite]` | Wer darauf steht, seit wann und von wem |
| `/cyberente whitelist add <spieler>` | Fügt jemanden hinzu, auch wenn er noch nie da war |
| `/cyberente whitelist remove <spieler>` | Entfernt ihn |
| `/cyberente whitelist on`, `off` | Schaltet die Liste an und aus, eine gemeinsame für alle Server |

- **Java:** Der Name wird bei Mojang nachgeschlagen.
- **Bedrock:** Der Name beginnt mit dem Zeichen von Floodgate, meist einem Punkt: `.Name`. Der Server braucht dafür Floodgate, sonst findet
  er nur Spieler, die schon einmal da waren. Wer sein Konto mit Java verknüpft hat, steht mit dem Java-Namen darauf.

## Gut zu wissen

- Es zählt die UUID. Ein neuer Name ändert nichts und wird beim nächsten Beitritt übernommen.
- OPs kommen immer herein.
- Antwortet die Datenbank nicht, kommen nur OPs herein, auch wenn die Liste gerade aus ist. Wer schon spielt, bleibt.
- Stoppt Core, während der Server weiterläuft, zum Beispiel nach einem Fehler beim Start, schaltet es die Whitelist von Minecraft an.
  Danach `/whitelist off`.
- Ist `config.json` kaputt, gelten die Standardwerte, und die Whitelist ist aus.
- Wer entfernt wird, muss innerhalb von etwa fünf Sekunden gehen, auf allen Servern. Wer beim Einschalten spielt und nie darauf stand, darf
  bleiben, bis er geht.
- **Übernahme:** Ist die Liste zum ersten Mal an, fügt jeder Server seine Whitelist von Minecraft einmal hinzu. Danach nie wieder, und wer
  entfernt wurde, kommt dadurch nicht zurück.

## Tabellen

Für andere Programme, zum Beispiel eine Webseite. Änderungen wirken beim nächsten Beitritt, bei Spielern auf dem Server nach etwa fünf
Sekunden. Zeiten sind UTC aus der Uhr der Datenbank, UUIDs klein geschrieben mit Bindestrichen, bei Bedrock die von Floodgate.
Nichts löschen: Entfernte Zeilen bleiben mit `active = FALSE`, sonst könnte eine Übernahme den Spieler zurückholen.

**`whitelist_lists`**: eine Zeile je Liste, sobald sie einmal geschaltet wurde.

| Spalte | Inhalt |
|---|---|
| `name` | `*` = alle Server, sonst der Name des Servers |
| `enabled` | an oder aus |
| `changed`, `changedByUuid`, `changedByName` | wann und von wem geschaltet; ohne UUID die Konsole |

**`whitelist_entries`**: eine Zeile je Liste und Spieler.

| Spalte | Inhalt |
|---|---|
| `listName`, `playerUuid` | zusammen eindeutig |
| `name` | der letzte bekannte Name, nur zum Anzeigen |
| `active` | ob er darauf steht |
| `source` | `COMMAND`, `MINECRAFT` (Übernahme) oder ein eigenes Wort bis 16 Zeichen, zum Beispiel `WEBSITE` |
| `added`, `addedByUuid`, `addedByName` | wann und von wem hinzugefügt; bei einer Übernahme der Name des Servers |
| `removed`, `removedByUuid`, `removedByName` | wann und von wem entfernt, sonst leer |

**`whitelist_imports`**: welcher Server (`server`) seine Whitelist von Minecraft wann (`imported`) zu welcher Liste (`listName`) gebracht hat. Nur
Core schreibt hier.

Hinzufügen und entfernen:

```sql
INSERT INTO whitelist_entries (listName, playerUuid, name, active, source, added, addedByUuid, addedByName)
VALUES ('*', :uuid, :name, TRUE, 'WEBSITE', UTC_TIMESTAMP(3), :byUuid, :byName)
ON DUPLICATE KEY UPDATE name = VALUES(name), active = TRUE, source = VALUES(source), added = VALUES(added),
  addedByUuid = VALUES(addedByUuid), addedByName = VALUES(addedByName),
  removed = NULL, removedByUuid = NULL, removedByName = NULL;

UPDATE whitelist_entries SET active = FALSE, removed = UTC_TIMESTAMP(3), removedByUuid = :byUuid, removedByName = :byName
WHERE listName = '*' AND playerUuid = :uuid AND active = TRUE;
```
