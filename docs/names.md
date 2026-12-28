# Namen der Spieler

In `/settings` wählt jeder, wie sein Name aussieht. Zu sehen im Chat, in der Spielerliste, in Meldungen zu Beitritt, Verlassen
und Tod und in Listen wie `/party list`. Gespeichert wird beim Spieler auf diesem Server, wie die Art der Menüs.

- **Fertige Stile:** Farben, Verläufe, Regenbogen, jeweils mit dem eigenen Namen als Vorschau. „Standard“ setzt zurück.
- **Eigener Stil:** nur Tags, z. B. `<gradient:#00e5ff:#69f0ae><bold>`, höchstens 120 Zeichen. Den Namen setzt das Plugin dahinter.
  Erlaubt sind Farben, `gradient`, `rainbow`, `transition`, `bold`, `italic` und `underlined`. Sehr dunkle Farben gehen nicht.
- **Über dem Kopf** kennt Minecraft nur 16 Farben, dort steht die nächste. Wer schon in einem Team ist (AFK, `/team`), behält
  dessen Aussehen. Auf Folia gibt es keine Teams.
- **Party:** Wer in einer Party ist, hat ein Zeichen neben dem Namen. Im Chat zeigt es beim Darüberfahren Leiter und Mitglieder,
  ein Klick öffnet die eigene Party. Jeder kann es bei sich abschalten.

`"names": {"enabled": false}` in `plugins/CyberEnte-Core/config.json` schaltet alles ab, dann sind alle Namen schlicht.

## Für andere Plugins

`core.getPlayerNames()`, aus jedem Thread, auch wenn die Funktion aus ist:

```java
messages.text(JOINED, names.of(player));               // Listen und Meldungen
messages.text(CHAT, names.withParty(player), text);    // Chat: mit dem Zeichen der Party
names.of(uuid, name);                                  // schlicht, wenn der Spieler nicht hier ist
```

Ein Name ohne Stil hat keine Farbe und nimmt die des Textes darum. In den Meldungen von Minecraft stehen die Namen schon ab
`EventPriority.LOW` richtig, die Spielerliste macht der Core selbst.
