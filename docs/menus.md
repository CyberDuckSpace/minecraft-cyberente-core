# Menüs für Entwickler

Ein Menü wird einmal beschrieben und jedem Spieler so gezeigt, wie er es in `/settings` gewählt hat: als Formular, Inventar oder im Chat.
CyberEnte, Core, Space und andere Plugins benutzen nur diese API und bauen keine eigenen Fenster. Alles liegt in `menu/`.

```java
menus.show(player, Menu.list(messages.text(TITLE))
        .text(messages.text(PRICES))
        .button(MenuEntry.of(messages.text(BUY), Material.EMERALD, this::buy))
        .exit(menus.back(this::openMainMenu))
        .build());
```

| Klasse | Aufgabe |
|---|---|
| `Menus` | Zeigt ein Menü, liefert „Zurück“ und „Schließen“. Eigene Texte: `new Menus(scheduler, messages)` |
| `Menu` | Was drin ist: `list` (Knöpfe), `page` (Text oder Eingabe mit einem Knopf), `question` (Ja und Nein) |
| `MenuEntry` | Ein Knopf: Text, Symbol, Hinweis (`withHint`) und was der Klick tut |
| `MenuInput`, `MenuAnswers` | Eingaben (Text, Auswahl, Zahl) und was der Spieler eingetragen hat |

- **Eingaben:** Menüs damit sind immer ein Formular. Auf Bedrock sind sie mit mehreren Knöpfen unhandlich, dafür gibt es `page`. Schließen gilt dort als Klick,
  leere Eingaben also abfangen.
- **Schalter:** Mit `staysOpen` bleibt das Fenster beim Klick stehen, bis das nächste kommt.
- **Klicks** laufen im Thread des Spielers und gelten einmal, 10 Minuten lang. Im Chat stehen die anderen Knöpfe danach noch da: Rechte beim Klick prüfen.

`MenuDialogs` beschreibt Menüs mit den Teilen eines Formulars von Paper. Es bleibt für Menüs, die noch nicht umgestellt sind; beim Anfassen umstellen.
