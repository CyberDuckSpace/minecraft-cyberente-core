# Namen der Spieler

In `/settings` wählt jeder, wie sein Name aussieht. Zu sehen im Chat, in der Spielerliste, in Meldungen zu Beitritt, Verlassen
und Tod und in Listen wie `/party list`. Die Wahl gilt auf diesem Server, wie die Art der Menüs; mit `settings` in einer Gruppe von `network.server.sync` auf allen Servern der Gruppe.

- **Fertige Stile:** Farben, Verläufe, Regenbogen, jeweils mit dem eigenen Namen als Vorschau. „Standard“ setzt zurück.
- **Eigener Stil:** nur Tags, z. B. `<gradient:#00e5ff:#69f0ae><bold>`, höchstens 120 Zeichen. Den Namen setzt das Plugin dahinter.
  Erlaubt sind Farben, `gradient`, `rainbow`, `transition`, `bold`, `italic` und `underlined`. Sehr dunkle Farben gehen nicht.
- **Über dem Kopf** zeigt das Java-Addon ab 2.3.0 den Namen wie in der Spielerliste. Ohne das Addon und auf Bedrock kennt Minecraft dort nur einfache Farben:
  Man wählt sie mit „Farbe über deinem Kopf“, sonst ist es die, die dem Anfang des Stils am nächsten kommt. Wer schon in einem Team ist (AFK, `/team`), behält
  dessen Aussehen. Auf Folia gibt es keine Teams.
- **Party:** Wer in einer Party ist, hat ein Zeichen neben dem Namen. Im Chat zeigt es beim Darüberfahren Leiter und Mitglieder,
  ein Klick öffnet die eigene Party. Jeder kann es bei sich abschalten.

Anfangs aus, dann sind alle Namen schlicht. Einschalten mit `/core features enable names` (Permission `cyberente.features`) oder
`"names": true` in `plugins/CyberEnte-Core/config.json`, dann neu starten.

## Für andere Plugins

`core.getPlayerNames()`, aus jedem Thread, auch wenn die Funktion aus ist:

```java
messages.text(JOINED, names.of(player));               // Listen und Meldungen
messages.text(CHAT, names.withParty(player), text);    // Chat: mit dem Zeichen der Party
names.of(uuid, name);                                  // schlicht, wenn der Spieler nicht hier ist
```

Ein Name ohne Stil hat keine Farbe und nimmt die des Textes darum. In den Meldungen von Minecraft stehen die Namen schon ab
`EventPriority.LOW` richtig, die Spielerliste macht der Core selbst.
